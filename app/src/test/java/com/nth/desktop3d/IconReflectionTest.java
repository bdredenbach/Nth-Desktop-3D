package com.nth.desktop3d;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class IconReflectionTest {
    private IconReflection sample(int mode,float x,float y,float aspect,float seconds,int[] map){
        IconReflection result=new IconReflection();
        result.sample(mode,x,y,aspect,seconds,0,0,.75f,map);
        return result;
    }
    @Test public void everySceneHasBoundedFiniteLightInBothOrientations(){
        int[] map=new int[128*128];Arrays.fill(map,0xFFDBBE65);
        for(int mode=0;mode<LauncherStore.MODES.length;mode++)
            for(float aspect:new float[]{.45f,1f,2.2f})
                for(float time:new float[]{0,14,160,300})
                    for(float x:new float[]{0,.28f,.79f,1}){
                        IconReflection r=sample(mode,x,1-x,aspect,time,map);
                        assertTrue("Invalid intensity for "+mode,r.energy>0&&r.energy<=1);
                        assertTrue(Float.isFinite(r.dx)&&Float.isFinite(r.dy));
                        assertEquals(255,r.color>>>24);
                    }
    }
    @Test public void lavaLightsTheNearestEdgeAndDarkBasaltReceivesLess(){
        int[] map=new int[128*128];
        for(int y=0;y<128;y++)Arrays.fill(map,y*128+64,(y+1)*128,0xFFFF991A);
        IconReflection boundary=sample(9,.47f,.4f,.5f,0,map);
        assertTrue(boundary.dx>.6f);
        assertTrue(sample(9,.8f,.4f,.5f,0,map).energy>sample(9,.1f,.4f,.5f,0,map).energy+.5f);
    }
    @Test public void canopyTreeBlocksShaftsOnAppsAndFoldersBehindItsSilhouette(){
        int[] tree=new int[128*128];float brightest=0;
        for(int i=0;i<=100;i++)brightest=Math.max(brightest,sample(SceneCatalog.CANOPY,i/100f,.46f,.48f,5,tree).energy);
        Arrays.fill(tree,0xFFFFFFFF);
        assertTrue(brightest>.87f);
        assertEquals(.11f,sample(SceneCatalog.CANOPY,.68f,.46f,.48f,5,tree).energy,.001f);
    }
    @Test public void wildflowerReflectionsFollowTheSunbreakAndTheBeamFootprint(){
        float strongest=0,weakest=1;
        for(int i=0;i<=100;i++){
            float x=i/100f;
            float lit=sample(19,x,.42f,.48f,12,null).energy;
            strongest=Math.max(strongest,lit);weakest=Math.min(weakest,lit);
            assertEquals(.34f,sample(19,x,.42f,.48f,40,null).energy,.001f);
        }
        assertTrue(strongest>weakest+.28f);
    }
    @Test public void blueHourAndWaterLightControlsAffectTheGlass(){
        IconReflection day=sample(17,.5f,.5f,.5f,0,null),dusk=sample(17,.5f,.5f,.5f,300,null);
        assertNotEquals(day.color,dusk.color);assertTrue(dusk.energy<day.energy);
        IconReflection water=new IconReflection();water.sample(3,.5f,.5f,.5f,0,0,0,0,null);
        assertEquals(.13f,water.energy,0);
    }
}
