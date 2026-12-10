package com.nth.desktop3d;

import java.util.Random;

/** Clinging and running drops on the pane. Positions are UV, radii are in short-screen-side units. */
final class GlassRain {
    static final int COUNT = 10;
    private static final int RUNNERS = 6;
    final float[] drops = new float[COUNT * 3];
    final RainPane pane = new RainPane();
    private final Random random = new Random(7419);
    // A positive radius is the contact line's release threshold. Zero indicates a sliding drop.
    private final float[] releaseRadius = new float[COUNT];
    private final float[] slideFraction = new float[COUNT];

    GlassRain() {
        for (int slot = 0; slot < COUNT; slot++) {
            spawn(slot, random.nextFloat(), true);
        }
    }

    private void spawn(int slot, float entryY, boolean initial) {
        int i = 3 * slot;
        drops[i] = random.nextFloat();
        if (slot < RUNNERS) {
            drops[i + 1] = entryY;
            drops[i + 2] = .009f + .019f * random.nextFloat();
            slideFraction[slot] = 1;
            return;
        }
        // New condensation starts as a pinprick. The initial pane is already partly wet.
        drops[i + 1] = .18f + .77f * random.nextFloat();
        releaseRadius[slot] = .013f + .008f * random.nextFloat();
        drops[i + 2] = initial ? releaseRadius[slot] * (.45f + .4f * random.nextFloat()) : .0012f;
        slideFraction[slot] = 0;
    }

    void step(float dt, float tiltX, float tiltY, float aspectX, float aspectY) {
        pane.resize(aspectX,aspectY);
        if (dt <= 0) return;
        pane.advance(dt);
        for (int i = 0; i < drops.length; i += 3) {
            float radius=drops[i+2], x=drops[i]*aspectX, y=drops[i+1]*aspectY;
            int slot = i / 3;
            if (releaseRadius[slot] > 0) {
                float mist = Drizzle.moistureRate(x, y, pane.elapsed(), radius);
                radius += dt * .032f * mist;
                drops[i+2] = radius;
                if (radius < releaseRadius[slot]) continue;
                releaseRadius[slot] = 0;
            }
            slideFraction[slot] = Math.min(1, slideFraction[slot] + 2.2f * dt);
            float travel=dt*radius*radius*250f*slideFraction[slot];
            float downhill=.78f-.95f*tiltY;
            // Small variations in adhesion make the track bend gently as the drop runs.
            float wander=.095f*(float)Math.sin(y*31f+i)*downhill;
            float nx=x+travel*(tiltX+wander), ny=y-travel*downhill;
            float pickedUp=pane.collect(x,y,nx,ny,radius);
            if (pickedUp>0) drops[i+2]=(float)Math.cbrt(radius*radius*radius+pickedUp);
            pane.streak(x,y,nx,ny,radius);
            drops[i]=nx/aspectX;
            drops[i+1]=ny/aspectY;
            if (drops[i] < -.05f || drops[i] > 1.05f || drops[i + 1] < -.05f || drops[i + 1] > 1.06f) {
                spawn(slot, .78f - .95f * tiltY >= 0 ? 1.04f : -.04f, false);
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
                // A passing runner carries a pinned bead with it. Two pinned beads can
                // coalesce and reach the release threshold through their combined volume.
                if (releaseRadius[b/3] == 0 || drops[a+2] >= releaseRadius[a/3]) {
                    releaseRadius[a/3] = 0;
                    slideFraction[a/3] = Math.max(slideFraction[a/3], slideFraction[b/3]);
                }
                spawn(b/3, .78f - .95f * tiltY >= 0 ? 1.04f : -.04f, false);
            }
        }
    }
}
