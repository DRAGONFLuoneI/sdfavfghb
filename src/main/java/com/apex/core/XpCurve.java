package com.apex.core;

/** Exponential XP curve. Java 8 compatible (1.16.5 runs on Java 8). */
public final class XpCurve {
    public static final int MAX_ATTRIBUTE_LEVEL = 100;
    public static final int FLOW_LEVEL = 50;   // Flows + eye effect unlock
    public static final int AURA_LEVEL = 100;  // Aura unlocks

    private static final double BASE = 100.0;
    private static final double GROWTH = 1.06;

    private XpCurve() {}

    /** XP needed to go from `level` to `level + 1`. */
    public static long xpToNext(int level) {
        return Math.round(BASE * Math.pow(GROWTH, Math.max(0, level - 1)));
    }

    /** Level reached with this much total XP (1..MAX). */
    public static int levelForXp(long totalXp) {
        int level = 1;
        long remaining = totalXp;
        while (level < MAX_ATTRIBUTE_LEVEL) {
            long need = xpToNext(level);
            if (remaining < need) break;
            remaining -= need;
            level++;
        }
        return level;
    }

    /** Total XP required to reach `level`. */
    public static long totalXpForLevel(int level) {
        long sum = 0;
        for (int l = 1; l < level; l++) sum += xpToNext(l);
        return sum;
    }
}
