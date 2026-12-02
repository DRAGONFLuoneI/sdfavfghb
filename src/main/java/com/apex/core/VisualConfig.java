package com.apex.core;

/** Player-configurable look of the eye effect, light trails and the Aura. Plain ints so it syncs easily. */
public final class VisualConfig {
    public static final int SIZE = 21;
    public static final String[] STYLES = {"Пламя", "Молния", "Спираль", "Дымка", "Корона"};
    public static final String[] MODES = {"Всегда", "При спринте", "В бою", "По клавише"};

    // Eyes + trails
    public int eyesOn = 1, eyesAlways = 0, trailsOn = 1;
    public int eyeR = 80, eyeG = 200, eyeB = 255;
    public int eyeX = 0, eyeY = 0;      // tenths of a pixel: X = eye spacing, Y = vertical shift
    public int eyeSize = 100;           // percent
    // Aura
    public int auraOn = 1, auraStyle = 0, auraMode = 0;
    public int aR = 40, aG = 120, aB = 255;      // base colour
    public int bR = 180, bG = 230, bB = 255;     // tip colour
    public int auraIntensity = 100, auraSize = 100, auraShowOthers = 1;

    public int[] toArray() {
        return new int[] {
            eyesOn, eyesAlways, trailsOn, eyeR, eyeG, eyeB, eyeX, eyeY, eyeSize,
            auraOn, auraStyle, auraMode, aR, aG, aB, bR, bG, bB,
            auraIntensity, auraSize, auraShowOthers
        };
    }

    public void fromArray(int[] a) {
        if (a == null || a.length < SIZE) return;
        int i = 0;
        eyesOn = a[i++]; eyesAlways = a[i++]; trailsOn = a[i++];
        eyeR = a[i++]; eyeG = a[i++]; eyeB = a[i++]; eyeX = a[i++]; eyeY = a[i++]; eyeSize = a[i++];
        auraOn = a[i++]; auraStyle = a[i++]; auraMode = a[i++];
        aR = a[i++]; aG = a[i++]; aB = a[i++]; bR = a[i++]; bG = a[i++]; bB = a[i++];
        auraIntensity = a[i++]; auraSize = a[i++]; auraShowOthers = a[i++];
        clamp();
    }

    public void copyFrom(VisualConfig o) { fromArray(o.toArray()); }

    public void clamp() {
        eyesOn = c(eyesOn, 0, 1); eyesAlways = c(eyesAlways, 0, 1); trailsOn = c(trailsOn, 0, 1);
        eyeR = c(eyeR, 0, 255); eyeG = c(eyeG, 0, 255); eyeB = c(eyeB, 0, 255);
        eyeX = c(eyeX, -30, 30); eyeY = c(eyeY, -30, 30); eyeSize = c(eyeSize, 40, 200);
        auraOn = c(auraOn, 0, 1); auraStyle = c(auraStyle, 0, STYLES.length - 1); auraMode = c(auraMode, 0, MODES.length - 1);
        aR = c(aR, 0, 255); aG = c(aG, 0, 255); aB = c(aB, 0, 255);
        bR = c(bR, 0, 255); bG = c(bG, 0, 255); bB = c(bB, 0, 255);
        auraIntensity = c(auraIntensity, 20, 200); auraSize = c(auraSize, 50, 200); auraShowOthers = c(auraShowOthers, 0, 1);
    }

    private static int c(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
