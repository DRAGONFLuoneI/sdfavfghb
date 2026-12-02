package com.apex.core;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Pure-logic progress model (no Minecraft classes). Server-authoritative.
 * Overall level = min(average attribute level, highest level whose task is done).
 */
public class PlayerProgress {
    public static final double FATIGUE_MAX = 1000.0;

    private static final EnumSet<LevelTask.Type> STREAK_TYPES = EnumSet.of(
        LevelTask.Type.KILL_NO_DAMAGE, LevelTask.Type.PARKOUR, LevelTask.Type.ARROW_HITS,
        LevelTask.Type.PARRY_CHAIN, LevelTask.Type.COMBO, LevelTask.Type.SURVIVE_LOW_HP);

    private final long[] xp = new long[Attribute.COUNT];
    private final double[] frac = new double[Attribute.COUNT];
    private final int[] idleMinutes = new int[Attribute.COUNT];
    private final Map<String, Double> repetition = new HashMap<String, Double>();
    private final Set<String> biomes = new HashSet<String>();
    public final VisualConfig visual = new VisualConfig();

    /** Highest level whose task is done; all tasks 2..passedUpTo are complete (1 = none). */
    private int passedUpTo = 1;
    private double fatigue = 0.0;
    private double taskProgress = 0.0;
    private double flowDark = 0.0;
    private int flowKills = 0;

    // ------------------------------------------------------------------ levels

    public int attributeLevel(Attribute a) { return XpCurve.levelForXp(xp[a.ordinal()]); }

    public int overallLevel() {
        int sum = 0;
        for (Attribute a : Attribute.values()) sum += attributeLevel(a);
        int avg = Math.max(1, sum / Attribute.COUNT);
        return Math.min(Math.min(avg, passedUpTo), XpCurve.MAX_ATTRIBUTE_LEVEL);
    }

    public int averageAttributeLevel() {
        int sum = 0;
        for (Attribute a : Attribute.values()) sum += attributeLevel(a);
        return Math.max(1, sum / Attribute.COUNT);
    }

    public int attributeSum() {
        int sum = 0;
        for (Attribute a : Attribute.values()) sum += attributeLevel(a);
        return sum;
    }

    public boolean hasFlow() { return overallLevel() >= XpCurve.FLOW_LEVEL; }
    public boolean hasAura() { return overallLevel() >= XpCurve.AURA_LEVEL; }

    // ------------------------------------------------------------------ tasks

    public LevelTask currentTask() {
        return passedUpTo >= XpCurve.MAX_ATTRIBUTE_LEVEL ? null : LevelTask.forLevel(passedUpTo + 1);
    }

    public boolean completeTask(int level) {
        if (level != passedUpTo + 1) return false;
        passedUpTo = level;
        taskProgress = 0.0;
        flowDark = 0.0;
        flowKills = 0;
        return true;
    }

    /** Cumulative progress for the current task. @return true if the task was completed. */
    public boolean reportProgress(LevelTask.Type type, double amount) {
        LevelTask t = currentTask();
        if (t == null || t.type != type) return false;
        taskProgress += amount;
        if (taskProgress >= t.target) return completeTask(t.level);
        return false;
    }

    /** Progress that is a running maximum (biome count, fall height). */
    public boolean reportAbsolute(LevelTask.Type type, double value) {
        LevelTask t = currentTask();
        if (t == null || t.type != type) return false;
        if (value > taskProgress) taskProgress = value;
        if (taskProgress >= t.target) return completeTask(t.level);
        return false;
    }

    /** For "in a row" tasks: a mistake resets the streak. */
    public void resetStreak(LevelTask.Type type) {
        LevelTask t = currentTask();
        if (t != null && t.type == type && STREAK_TYPES.contains(type)) taskProgress = 0.0;
    }

    public void resetAllStreaks() {
        LevelTask t = currentTask();
        if (t != null && STREAK_TYPES.contains(t.type)) taskProgress = 0.0;
    }

    /** Level 50 trial: 300 dark blocks AND 5 dark kills. */
    public boolean addFlowDark(double blocks) {
        LevelTask t = currentTask();
        if (t == null || t.type != LevelTask.Type.FLOW_TRIAL) return false;
        flowDark += blocks;
        return refreshFlowTrial(t);
    }

    public boolean addFlowKill() {
        LevelTask t = currentTask();
        if (t == null || t.type != LevelTask.Type.FLOW_TRIAL) return false;
        flowKills++;
        return refreshFlowTrial(t);
    }

    private boolean refreshFlowTrial(LevelTask t) {
        taskProgress = Math.min(flowDark, 300.0);
        if (flowDark >= 300.0 && flowKills >= 5) return completeTask(t.level);
        return false;
    }

    public int flowKills() { return flowKills; }

    // ------------------------------------------------------------------ xp

    public long addXp(Attribute a, String sourceId, double base) {
        int i = a.ordinal();
        double rep = repetition.containsKey(sourceId) ? repetition.get(sourceId) : 0.0;
        double repMult = Math.max(0.15, 1.0 - rep * 0.02);
        double fatigueMult = 1.0 - Math.min(0.9, fatigue / FATIGUE_MAX);
        double total = base * repMult * fatigueMult + frac[i];
        long gained = (long) Math.floor(total);
        frac[i] = total - gained;

        xp[i] += gained;
        idleMinutes[i] = 0;
        repetition.put(sourceId, rep + base * 0.05);
        fatigue = Math.min(FATIGUE_MAX, fatigue + base * 0.1);
        return gained;
    }

    /** Call once per minute. Rest lowers fatigue, variety lowers repetition, idle attributes decay. */
    public void tickRecovery(boolean sleeping) {
        fatigue = Math.max(0.0, fatigue - (sleeping ? 100.0 : 8.0));
        for (Map.Entry<String, Double> e : repetition.entrySet()) {
            e.setValue(Math.max(0.0, e.getValue() - 2.0));
        }
        for (Attribute a : Attribute.values()) {
            int i = a.ordinal();
            idleMinutes[i]++;
            if (idleMinutes[i] >= 240) {
                applyDecay(a, Math.max(1, XpCurve.xpToNext(attributeLevel(a)) / 200));
            }
        }
    }

    /** Slow decay; never below 70% of the level already locked in by completed tasks. */
    public void applyDecay(Attribute a, long amount) {
        int floorLevel = Math.max(1, (int) (passedUpTo * 0.7));
        long floorXp = XpCurve.totalXpForLevel(floorLevel);
        long cur = xp[a.ordinal()];
        if (cur <= floorXp) return;
        xp[a.ordinal()] = Math.max(floorXp, cur - amount);
    }

    /** Death penalty: lose part of the progress inside the current level of each attribute. */
    public void applyDeathPenalty(double fraction) {
        for (Attribute a : Attribute.values()) {
            int lvl = attributeLevel(a);
            long levelStart = XpCurve.totalXpForLevel(lvl);
            long into = xp[a.ordinal()] - levelStart;
            xp[a.ordinal()] = levelStart + Math.round(into * (1.0 - fraction));
        }
    }

    // ------------------------------------------------------------------ biomes

    public boolean addBiome(String id) { return biomes.add(id); }
    public int biomeCount() { return biomes.size(); }
    public Set<String> biomes() { return biomes; }

    // ------------------------------------------------------------------ admin / persistence

    /** Testing helper: jump straight to a level. */
    public void debugSetLevel(int level) {
        int lvl = Math.max(1, Math.min(level, XpCurve.MAX_ATTRIBUTE_LEVEL));
        for (Attribute a : Attribute.values()) xp[a.ordinal()] = XpCurve.totalXpForLevel(lvl);
        passedUpTo = lvl;
        taskProgress = 0.0;
        flowDark = 0.0;
        flowKills = 0;
    }

    public int passedUpTo() { return passedUpTo; }
    public double fatigue() { return fatigue; }
    public double taskProgress() { return taskProgress; }
    public double flowDark() { return flowDark; }
    public long rawXp(Attribute a) { return xp[a.ordinal()]; }
    public long[] xpSnapshot() { return xp.clone(); }

    public void load(long[] xpIn, int passed, double fatigueIn, double taskProgressIn,
                     double flowDarkIn, int flowKillsIn) {
        for (int i = 0; i < xp.length && i < xpIn.length; i++) xp[i] = xpIn[i];
        this.passedUpTo = Math.max(1, Math.min(passed, XpCurve.MAX_ATTRIBUTE_LEVEL));
        this.fatigue = fatigueIn;
        this.taskProgress = taskProgressIn;
        this.flowDark = flowDarkIn;
        this.flowKills = flowKillsIn;
    }
}
