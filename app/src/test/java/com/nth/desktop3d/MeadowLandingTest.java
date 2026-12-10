package com.nth.desktop3d;

import static org.junit.Assert.*;
import org.junit.Test;

public class MeadowLandingTest {
    @Test public void sparseVisitsReachAndLeaveGlassAtBothAspectRatios() {
        MeadowLanding landing=new MeadowLanding();
        for(int[] dims:new int[][]{{1080,2424},{2424,1080}}) {
            boolean[] seen=new boolean[3];
            for(int cycle=0;cycle<6;cycle++) {
                float start=MeadowLanding.start(cycle);
                assertFalse(landing.sample(start-1,dims[0],dims[1]));
                assertTrue(landing.sample(start,dims[0],dims[1]));
                assertTrue(landing.x+landing.size/2<0 || landing.x-landing.size/2>dims[0]);
                assertTrue(landing.sample(start+4.5f,dims[0],dims[1]));
                seen[landing.species]=true;
                assertEquals(1,landing.folded,0);
                assertEquals(0,landing.elevation,0);
                assertTrue(landing.x>0 && landing.x<dims[0] && landing.y>0 && landing.y<dims[1]);
                assertTrue(landing.sample(start+11.99f,dims[0],dims[1]));
                assertTrue(landing.x+landing.size/2<0 || landing.x-landing.size/2>dims[0]);
                assertFalse(landing.sample(start+13,dims[0],dims[1]));
                assertTrue(MeadowLanding.start(cycle+1)-start-MeadowLanding.DURATION>150);
            }
            assertTrue(seen[0] && seen[1] && seen[2]);
        }
    }
}
