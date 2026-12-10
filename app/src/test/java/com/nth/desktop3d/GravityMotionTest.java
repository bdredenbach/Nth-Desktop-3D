package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class GravityMotionTest {
    @Test public void saverCoalescesRefreshesAndPreservesElapsedTime(){
        for(int hz:new int[]{30,60,90,120}){
            GravityMotion motion=new GravityMotion();int frames=0;float seconds=0;
            for(int i=0;i<hz*3;i++){
                float dt=motion.advance(1f/hz,true);
                if(dt>0)frames++;
                seconds+=dt;
            }
            assertTrue(frames<=60 && frames>=44);
            assertEquals(3f,seconds+motion.advance(0,false),.0001f);
        }
    }
    @Test public void pausingDropsPendingTime(){
        GravityMotion motion=new GravityMotion();
        assertEquals(0,motion.advance(.04f,true),0);
        motion.pause();
        assertEquals(.016f,motion.advance(.016f,false),.0001f);
    }
    @Test public void freeObjectsCanDriftAwayFromEveryWall(){
        float phase=GravityMotion.phaseFor("Social");
        GravityMotion motion=new GravityMotion();
        for(int i=0;i<400;i++){
            motion.advance(.05f,false);
            for(float direction:new float[]{motion.driftX(phase),motion.driftY(phase)}){
                assertTrue(direction+GravityMotion.edgeDrift(0,260)>0);
                assertTrue(direction+GravityMotion.edgeDrift(260,260)<0);
            }
        }
        assertEquals(0,GravityMotion.edgeDrift(130,260),.001f);
    }
}
