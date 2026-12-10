package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class DewWebTest {
    @Test public void spiderReturnsOnItsExitThreadInBothOrientations(){
        for(int width:new int[]{480,1080}){
            DewWeb web=new DewWeb(width,width==480?1080:480);
            int exit=0,returns=0;
            boolean sawLeft=false,sawRight=false;
            float crossingY=0;
            for(int frame=0;frame<60*60*12;frame++){
                float lastX=web.x,lastY=web.y;
                web.step(1f/60,0);
                assertTrue(Math.hypot(web.x-lastX,web.y-lastY)<.002f);
                assertTrue(web.y>0 && web.y<web.height);
                int side=web.x<0?-1:web.x>web.width?1:0;
                if(side!=0 && exit==0){exit=side;crossingY=web.y;}
                if(exit!=0 && side==0){
                    assertEquals(exit,web.x<web.width*.5f?-1:1);
                    assertEquals(crossingY,web.y,.002f);
                    sawLeft|=exit<0;sawRight|=exit>0;exit=0;returns++;
                }
            }
            assertTrue(returns>=4 && sawLeft && sawRight);
        }
    }

    @Test public void toesHoldTheirGripWhileTheBodyAdvances(){
        DewWeb web=new DewWeb(1080,2424);
        float[] beforeX=new float[8],beforeY=new float[8];
        boolean[] used=new boolean[8];
        int advancing=0;
        for(int frame=0;frame<60*45;frame++){
            for(int i=0;i<8;i++){
                beforeX[i]=web.gait.feet[i].x;beforeY[i]=web.gait.feet[i].y;
            }
            float oldX=web.x,oldY=web.y;
            web.step(1f/60,1f/60);
            if(web.x==oldX && web.y==oldY)continue;
            advancing++;
            int moving=0;
            for(int i=0;i<8;i++){
                OrbWeaver.Foot f=web.gait.feet[i];
                if(f.x!=beforeX[i] || f.y!=beforeY[i]){moving++;used[i]=true;}
            }
            assertTrue("Too few feet stayed planted",moving<=3);
        }
        assertTrue(advancing>600);
        for(boolean moved:used)assertTrue("A leg never stepped",moved);
    }

    @Test public void mistRewetsBareSilkGraduallyAndPartialBeadsCanFall(){
        DewWeb web=new DewWeb(480,1080);
        DewWeb.Drop bead=web.drops.get(web.drops.size()/2);
        float u=bead.seat.x/web.width,v=bead.seat.y/web.height;
        web.shake(u,v,0,0);
        assertEquals(1,bead.releasedFraction,0f);
        for(int i=0;i<180;i++)web.step(0,1f/60);
        assertTrue(bead.age<0);
        assertEquals(0,bead.beadFraction(),0f);
        for(int i=0;i<480;i++)web.step(1f/60,1f/60);
        float partial=bead.beadFraction();
        assertTrue(partial>.12f && partial<1);
        web.shake(u,v,0,0);
        assertEquals(partial,bead.releasedFraction,0f);
        assertEquals(0,bead.beadFraction(),0f);
        for(int i=0;i<3600;i++)web.step(1f/60,1f/60);
        assertEquals(1,bead.beadFraction(),.00001f);
    }

    @Test public void tapsReleaseLocalBeadsWithoutRestartingEarlierFalls(){
        DewWeb web=new DewWeb(480,1080);
        float u=.49f,v=.44f;
        web.shake(u,v,0,0);
        int moved=0;
        for(DewWeb.Drop d:web.drops)if(d.age==0){
            assertTrue(Math.hypot(d.seat.x-u*web.width,d.seat.y-v*web.height)<.15f);
            moved++;
        }
        assertTrue(moved>=2 && moved<web.drops.size()/4);
        web.step(0,.25f);web.shake(.8f,.7f,0,0);
        int earlier=0;for(DewWeb.Drop d:web.drops)if(d.age==.25f)earlier++;
        assertEquals(moved,earlier);
        web.step(0,3.3f);
        for(DewWeb.Drop d:web.drops)assertTrue(d.age<0);
        assertEquals(web.nodes[0][0].x,web.x,0f);
    }
}
