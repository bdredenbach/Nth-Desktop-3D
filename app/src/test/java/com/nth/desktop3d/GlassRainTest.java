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
        rain.pane.resize(1,2);
        java.util.Arrays.fill(rain.pane.beads,(byte)0);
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

    @Test public void beadIsPickedUpOnceAddsItsVolumeAndLaterReforms() {
        GlassRain rain=new GlassRain();
        RainPane pane=rain.pane;
        rain.step(0,0,0,1,2);
        int col=18,row=30,index=4*(row*pane.columns+col);
        float x=(col-RainPane.BORDER+(pane.beads[index]&255)/255f)/RainPane.CELLS;
        float y=(row-RainPane.BORDER+(pane.beads[index+1]&255)/255f)/RainPane.CELLS;
        float beadRadius=(pane.beads[index+2]&255)/(255f*RainPane.CELLS);
        float r=.011f;
        for (int i=3;i<rain.drops.length;i+=3) rain.drops[i]=.85f;
        rain.drops[0]=x; rain.drops[1]=y/2; rain.drops[2]=r;
        rain.step(1f/60,0,0,1,2);
        assertEquals(0,pane.beads[index+2]);
        assertTrue(rain.drops[2]>r);
        // Other beads can only increase the volume further.
        assertTrue(Math.pow(rain.drops[2],3)+1e-12 >= r*r*r+Math.pow(beadRadius,3));
        assertEquals(0,pane.collect(x,y,x+.0002f,y,.0001f),0);
        for(int i=0;i<90;i++)pane.advance(.1f);
        assertTrue((pane.beads[index+2]&255)>0);
        assertTrue((pane.beads[index+2]&255)/(255f*RainPane.CELLS)<beadRadius);
        for(int i=0;i<410;i++)pane.advance(.1f);
        assertEquals(beadRadius,(pane.beads[index+2]&255)/(255f*RainPane.CELLS),0);
    }

    @Test public void trailFollowsTwoLegsOfATurnAndEvaporates() {
        RainPane pane=new RainPane();pane.resize(1,2);
        pane.streak(.2f,.8f,.2f,.6f,.018f);
        pane.streak(.2f,.6f,.4f,.6f,.018f);
        assertTrue(wet(pane,.2f,.7f)>100);
        assertTrue(wet(pane,.3f,.6f)>100);
        assertEquals(0,wet(pane,.3f,.7f)); // No straight shortcut across the bend.
        for(int i=0;i<60;i++)pane.advance(.1f);
        assertEquals(0,wet(pane,.2f,.7f));
    }

    private static int wet(RainPane pane,float x,float y) {
        return pane.film[(int)(y*RainPane.FILM_RESOLUTION)*pane.filmWidth+(int)(x*RainPane.FILM_RESOLUTION)]&255;
    }
}
