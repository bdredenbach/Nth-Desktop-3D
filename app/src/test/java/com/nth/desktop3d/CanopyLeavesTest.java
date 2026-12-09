package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class CanopyLeavesTest {
    private void advance(CanopyLeaves leaves,int frames,int w,int h) {
        for(int f=0;f<frames;f++)leaves.frame(1f/60,w,h,.4f,-.2f);
    }

    @Test public void aTapLiftsOnlyTheSelectedLeafThenItFallsAgain() {
        for(int[] size:new int[][]{{480,960},{960,480}}) {
            int w=size[0],h=size[1], index=2, offset=index*4;
            CanopyLeaves tapped=new CanopyLeaves(), untouched=new CanopyLeaves();
            advance(tapped,60,w,h);advance(untouched,60,w,h);
            float start=tapped.pose[offset+1];
            assertFalse(tapped.lift(.015f,.015f));
            assertTrue(tapped.lift(tapped.pose[offset],start));
            advance(tapped,60,w,h);advance(untouched,60,w,h);
            float apex=tapped.pose[offset+1];
            assertTrue(apex>start+.05f);
            for(int i=0;i<CanopyLeaves.COUNT;i++)if(i!=index)assertEquals(untouched.pose[i*4+1],tapped.pose[i*4+1],0);
            advance(tapped,300,w,h);
            assertTrue(tapped.pose[offset+1]<apex-.022f);
            assertTrue(tapped.lift(tapped.pose[offset],tapped.pose[offset+1]));
            float again=tapped.pose[offset+1];
            advance(tapped,30,w,h);
            assertTrue(tapped.pose[offset+1]>again);
        }
    }

    @Test public void pausedLeavesRemainSteadyAndAllSixSpecimensCycleThrough() {
        CanopyLeaves leaves=new CanopyLeaves();
        advance(leaves,20,800,1200);
        float[] paused=leaves.pose.clone();
        leaves.frame(0,800,1200,.4f,-.2f);
        assertArrayEquals(paused,leaves.pose,0);
        boolean[] seen=new boolean[6];
        for(int n=0;n<2400;n++){
            leaves.frame(.05f,800,1200,0,0);
            for(int i=0;i<CanopyLeaves.COUNT;i++)seen[(int)leaves.surface[2*i+1]]=true;
        }
        for(boolean value:seen)assertTrue(value);
    }
}
