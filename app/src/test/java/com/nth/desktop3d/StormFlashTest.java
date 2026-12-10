package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class StormFlashTest {
    @Test public void eventsRestBetweenFlashesAndKeepOnePathThroughTheReturnStroke() {
        int previousGap=-1;
        boolean varied=false;
        float previous=0;
        for(int slot=0;slot<64;slot++){
            float start=slot*StormFlash.WINDOW;
            int key=StormFlash.key(start);
            float onset=start+StormFlash.onset(key);
            assertEquals(key,StormFlash.key(onset+.45f));
            assertEquals(0,StormFlash.glow(StormFlash.age(start,key),key),0);
            assertEquals(0,StormFlash.channel(-.01f,key),0);
            assertTrue(StormFlash.glow(StormFlash.age(onset+.10f,key),key)>.8f);
            assertEquals(0,StormFlash.glow(1.5f,key),0);
            if(slot>0){
                float gap=onset-previous;
                assertTrue(gap>=4.49f && gap<=17.51f);
                if(slot>1 && previousGap!=Math.round(gap*10))varied=true;
                previousGap=Math.round(gap*10);
            }
            previous=onset;
        }
        assertTrue(varied);
    }
    @Test public void glassEdgesFaceTheBoltAndDistanceAttenuatesTheReflection() {
        float[] route={.18f,.72f,.18f,.15f}, near=new float[3], far=new float[3];
        StormFlash.reflection(route,1,.24f,.10f,1,2,near);
        StormFlash.reflection(route,1,.88f,.10f,1,2,far);
        assertTrue(near[0]<0 && near[1]<0);
        assertTrue(near[2]>3*far[2]);
        StormFlash.reflection(route,1,.08f,.10f,1,2,far);
        assertTrue(far[0]>0 && far[1]<0);
        StormFlash.reflection(route,0,.24f,.10f,1,2,far);
        assertTrue(far[2]<near[2]);
    }

    @Test public void cloudLightBuildsBeforeTheBoltAndLingersAfterIt() {
        for (int key : new int[]{0,3}) {
            assertEquals(0,StormFlash.glow(-1f,key),0);
            assertTrue(StormFlash.glow(-.10f,key)>.25f);
            assertEquals(0,StormFlash.channel(-.10f,key),0);
            assertTrue(StormFlash.glow(.10f,key)>.95f);
            assertTrue(StormFlash.glow(.4f,key)>StormFlash.channel(.4f,key)+.08f);
        }
    }

    @Test public void sheetFlashHasNoChannelAndRestrikeUsesTheOriginalLeader() {
        assertEquals(0,StormFlash.channel(.109f,3),0);
        assertTrue(StormFlash.glow(.109f,3)>.8f);
        assertTrue(StormFlash.channel(.109f,16)>.9f);
        assertTrue(StormFlash.channel(.265f,16)>StormFlash.channel(.265f,0)+.4f);
        assertTrue(StormFlash.leader(.04f)<StormFlash.leader(.09f));
        assertEquals(1f,StormFlash.leader(.265f),0);
    }
}
