package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class GlassRainTest {
    @Test public void aCollisionCombinesVolumeAndReplenishesTheSheet() {
        GlassRain rain = new GlassRain();
        float[] drops = rain.drops;
        for (int i = 0; i < drops.length; i += 3) {
            drops[i] = .04f + i*.033f;
            drops[i+1] = .4f;
            drops[i+2] = .012f;
        }
        drops[3] = drops[0] + .004f;
        rain.step(.01f, 0, 0, 1, 2);
        assertEquals(.012*Math.cbrt(2), drops[2], .00001);
        assertTrue(drops[4] > 1);
    }

    @Test public void tiltSteersDropsAndAPausedClockFreezesThem() {
        GlassRain right = new GlassRain(), left = new GlassRain();
        left.step(.016f, -.8f, 0, 1, 2);
        right.step(.016f, .8f, 0, 1, 2);
        assertTrue(right.drops[0] > left.drops[0]);
        float[] before = right.drops.clone();
        right.step(0, -.9f, .2f, 1, 2);
        assertArrayEquals(before, right.drops, 0);
    }
}
