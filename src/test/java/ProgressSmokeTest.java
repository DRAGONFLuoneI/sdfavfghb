import com.apex.core.*;
import java.util.HashSet;
import java.util.Set;

public class ProgressSmokeTest {
    static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }

    public static void main(String[] args) {
        Set<String> names = new HashSet<String>();
        for (int l = 2; l <= 100; l++) {
            LevelTask t = LevelTask.forLevel(l);
            check(t != null && t.level == l, "missing task " + l);
            check(names.add(t.name), "duplicate name " + t.name);
            if (t.type == LevelTask.Type.BOSS_KILL || t.type == LevelTask.Type.BOSS_NO_ARMOR)
                check(t.bossId != null && t.bossId.startsWith("minecraft:"), "boss id " + l);
        }
        System.out.println("99 unique tasks OK; total xp to 50 = " + XpCurve.totalXpForLevel(50)
            + ", to 100 = " + XpCurve.totalXpForLevel(100));

        // diminishing returns + fractional accumulation
        PlayerProgress p = new PlayerProgress();
        long first = p.addXp(Attribute.SWIFTNESS, "sprint", 10), last = 0;
        for (int i = 0; i < 200; i++) last = p.addXp(Attribute.SWIFTNESS, "sprint", 10);
        check(last < first, "diminishing returns");
        PlayerProgress f = new PlayerProgress();
        long sum = 0;
        for (int i = 0; i < 100; i++) sum += f.addXp(Attribute.WILL, "tiny" + i, 0.5);
        check(sum >= 49, "fractions must accumulate, got " + sum);

        // task gating, strictly in order
        PlayerProgress r = new PlayerProgress();
        r.debugSetLevel(1);
        long need = XpCurve.totalXpForLevel(5);
        for (Attribute a : Attribute.values())
            for (int i = 0; r.rawXp(a) < need; i++) r.addXp(a, "src" + i, 5000);
        check(r.overallLevel() == 1, "must be gated by task");
        check(!r.completeTask(3), "out of order accepted");
        for (int lvl = 2; lvl <= 5; lvl++) check(r.completeTask(lvl), "complete " + lvl);
        check(r.overallLevel() == 5, "expected 5");

        // progress kinds
        check(!r.reportProgress(LevelTask.Type.SPRINT_DISTANCE, 999), "wrong type counted");
        check(!r.reportProgress(LevelTask.Type.MINE_DEEP, 60), "early completion");
        r.resetStreak(LevelTask.Type.MINE_DEEP);
        check(r.taskProgress() == 60.0, "MINE_DEEP is cumulative, not a streak");
        check(r.reportProgress(LevelTask.Type.MINE_DEEP, 40), "should complete");
        check(r.passedUpTo() == 6, "passedUpTo 6");

        // streak + absolute + flow trial
        PlayerProgress s = new PlayerProgress();
        s.debugSetLevel(10);          // next task: level 11 PARKOUR x10
        s.reportProgress(LevelTask.Type.PARKOUR, 4);
        s.resetStreak(LevelTask.Type.PARKOUR);
        check(s.taskProgress() == 0.0, "streak reset");
        s.debugSetLevel(21);          // next: 22 EXPLORE_BIOMES x8
        check(!s.reportAbsolute(LevelTask.Type.EXPLORE_BIOMES, 5), "abs early");
        check(s.reportAbsolute(LevelTask.Type.EXPLORE_BIOMES, 8), "abs complete");
        PlayerProgress t = new PlayerProgress();
        t.debugSetLevel(49);          // next: 50 FLOW_TRIAL
        t.addFlowDark(400);
        for (int i = 0; i < 4; i++) check(!t.addFlowKill(), "flow trial early");
        check(t.addFlowKill(), "flow trial complete");
        check(t.hasFlow() == true || t.passedUpTo() == 50, "flow trial passes level 50");

        // persistence + visuals
        PlayerProgress copy = new PlayerProgress();
        copy.load(r.xpSnapshot(), r.passedUpTo(), r.fatigue(), r.taskProgress(), r.flowDark(), r.flowKills());
        check(copy.passedUpTo() == 6, "persist passedUpTo");
        VisualConfig v = new VisualConfig();
        v.eyeR = 999; v.auraStyle = 99; v.clamp();
        check(v.eyeR == 255 && v.auraStyle == VisualConfig.STYLES.length - 1, "clamp");
        VisualConfig w = new VisualConfig(); w.fromArray(v.toArray());
        check(w.eyeR == 255, "array roundtrip");

        // death penalty keeps the level
        PlayerProgress d = new PlayerProgress();
        d.debugSetLevel(30);
        int before = d.attributeLevel(Attribute.MIGHT);
        d.applyDeathPenalty(0.5);
        check(d.attributeLevel(Attribute.MIGHT) == before, "death must not drop a level");
        System.out.println("OK");
    }
}
