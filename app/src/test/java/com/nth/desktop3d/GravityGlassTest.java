package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class GravityGlassTest {
    @Test public void damageNeedsThreeDifferentHardThrows() {
        GravityGlass.Shell s=new GravityGlass.Shell();
        assertFalse(s.impact(1100,GravityGlass.LEFT,0));
        assertFalse(s.impact(310,GravityGlass.TOP,1));
        assertFalse(s.impact(-900,GravityGlass.RIGHT,1));
        assertTrue(s.impact(760,GravityGlass.LEFT,1));
        assertFalse(s.impact(800,GravityGlass.BOTTOM,1));
        assertTrue(s.impact(520,GravityGlass.TOP,2));
        assertFalse(s.impact(900,GravityGlass.RIGHT,1));
        assertEquals(GravityGlass.LEFT,s.firstSide);
        assertEquals(GravityGlass.TOP,s.secondSide);
        assertTrue(s.impact(380,GravityGlass.RIGHT,3));
        assertFalse(s.impact(2000,GravityGlass.TOP,4));
        assertEquals(3,s.hits);
    }

    @Test public void piecesComeFromTheirPaneAndKeepMovingOnTheirOwnPage() {
        GravityGlass world=new GravityGlass();
        world.shatter(2,120,70,60,90,800,0,GravityGlass.RIGHT);
        assertEquals(8,world.pieces.size());
        for (GravityGlass.Piece p:world.pieces) {
            assertEquals(120-(GravityGlass.CY[p.tile]-.5f)*60,p.x,.001f);
            assertEquals(70+(GravityGlass.CX[p.tile]-.5f)*60,p.y,.001f);
            assertEquals(1,p.faceWidth(),.0001f);
        }
        GravityGlass.Piece first=world.pieces.get(0);
        float initial=first.x;
        world.step(1,.1f,360,640,0,0);
        assertEquals(initial,first.x,0);
        for(int i=0;i<7200;i++)world.step(2,1f/60,360,640,.7f,-.3f);
        assertEquals(8,world.pieces.size());
        for(GravityGlass.Piece p:world.pieces){
            assertTrue(p.x>=0 && p.x<=360 && p.y>=0 && p.y<=640);
            assertTrue(p.age>119);
        }
        float before=first.y;
        for(int i=0;i<180;i++)world.step(2,1f/60,360,640,-.8f,.8f);
        assertNotEquals(before,first.y,.1f);
    }

    @Test public void fragmentCountStaysBoundedAcrossPages() {
        GravityGlass world=new GravityGlass();
        for(int page=0;page<24;page++)for(int tile=0;tile<18;tile++)
            world.shatter(page,100,100,60,0,500,-100,GravityGlass.TOP);
        assertEquals(GravityGlass.MAX_PIECES,world.pieces.size());
        assertEquals(23,world.pieces.get(world.pieces.size()-1).page);
    }
}
