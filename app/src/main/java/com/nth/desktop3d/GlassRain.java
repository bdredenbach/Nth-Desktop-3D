package com.nth.desktop3d;

import java.util.Random;

/** Fixed population of mobile drops. Positions are UV, radii are in short-screen-side units. */
final class GlassRain {
    static final int COUNT = 10;
    final float[] drops = new float[COUNT * 3];
    private final Random random = new Random(7419);

    GlassRain() {
        for (int i = 0; i < drops.length; i += 3) spawn(i, random.nextFloat());
    }

    private void spawn(int i, float y) {
        drops[i] = random.nextFloat();
        drops[i + 1] = y;
        drops[i + 2] = .009f + .019f * random.nextFloat();
    }

    void step(float dt, float tiltX, float tiltY, float aspectX, float aspectY) {
        if (dt <= 0) return;
        for (int i = 0; i < drops.length; i += 3) {
            float travel = dt * drops[i + 2] * drops[i + 2] * 250f;
            drops[i] += travel * tiltX / aspectX;
            drops[i + 1] -= travel * (.78f - .95f * tiltY) / aspectY;
            if (drops[i] < -.05f || drops[i] > 1.05f || drops[i + 1] < -.05f || drops[i + 1] > 1.06f) {
                spawn(i, .78f - .95f * tiltY >= 0 ? 1.04f : -.04f);
            }
        }
        for (int a = 0; a < drops.length; a += 3) {
            for (int b = a + 3; b < drops.length; b += 3) {
                float dx = (drops[a] - drops[b]) * aspectX;
                float dy = (drops[a + 1] - drops[b + 1]) * aspectY;
                float r = drops[a + 2], s = drops[b + 2];
                if (dx * dx + dy * dy >= (r + s) * (r + s)) continue;
                float volume = r*r*r + s*s*s;
                float fraction = s*s*s / volume;
                drops[a] += fraction * (drops[b] - drops[a]);
                drops[a + 1] += fraction * (drops[b + 1] - drops[a + 1]);
                drops[a + 2] = (float)Math.cbrt(volume);
                spawn(b, .78f - .95f * tiltY >= 0 ? 1.04f : -.04f);
            }
        }
    }
}
