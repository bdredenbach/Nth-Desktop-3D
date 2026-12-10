package com.nth.desktop3d;

/** The cloud renderer and reflected light use the same event even on different frame clocks. */
final class StormFlash {
    private static final int SESSION_SEED = new java.util.Random().nextInt();
    static final float WINDOW = 11f;

    static int key(float seconds) {
        int bits = (int)(seconds / WINDOW) + SESSION_SEED;
        bits = (bits ^ (bits >>> 16)) * 0x7feb352d;
        bits = (bits ^ (bits >>> 15)) * 0x846ca68b;
        return bits ^ (bits >>> 16);
    }

    static float onset(int key) {
        return 2f + 6.5f * ((key >>> 12) & 1023) / 1023f;
    }

    static float age(float seconds, int key) {
        return seconds % WINDOW - onset(key);
    }

    static float leader(float age) {
        return Math.max(0, Math.min(1, age / .105f));
    }

    private static float pulse(float age, float decay) {
        if (age < 0 || age > 1.4f) return 0;
        return Math.min(1, age / .025f) * (float)Math.exp(-decay * Math.max(0, age - .025f));
    }

    private static float echoAge(float age, int key) {
        return age - .24f - ((key >>> 26) & 7) * .018f;
    }

    static float channel(float age, int key) {
        if (age < 0 || age > 1.4f || (key & 3) == 3) return 0;
        float first = .34f * leader(age) * (1 - leader(age)) + pulse(age - .083f, 10f);
        float echo = (key & 16) == 0 ? 0 : .52f * pulse(echoAge(age,key), 13f);
        return Math.min(1, first + echo);
    }

    static float glow(float age, int key) {
        if (age < 0 || age > 1.4f) return 0;
        float light = .10f * pulse(age, 4f) + .86f * pulse(age - .072f, 4.6f);
        if ((key & 16) != 0) light += .25f * pulse(echoAge(age,key), 5f);
        return Math.min(1, light);
    }

    private StormFlash() {}
}
