package com.nth.desktop3d;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class DesktopGridTest {
    private DesktopGrid.Cell icon(String id,int x,int y){return new DesktopGrid.Cell(id,false,x,y,1,1);}
    private DesktopGrid.Cell widget(String id,int x,int y,int w,int h){return new DesktopGrid.Cell(id,true,x,y,w,h);}
    private void valid(List<DesktopGrid.Cell> cells,int columns,int rows){
        assertNotNull(cells);
        for(int i=0;i<cells.size();i++){
            assertTrue(DesktopGrid.fits(cells.get(i),columns,rows));
            for(int j=i+1;j<cells.size();j++)assertFalse(cells.get(i).id+" overlaps "+cells.get(j).id,cells.get(i).overlaps(cells.get(j)));
        }
    }
    @Test public void halfStepsSnapOnEitherAxisAndKeepFullFootprints(){
        DesktopGrid.Cell folder=icon("folder",0,0).snap(1.51f,2.49f,true);
        assertEquals(1.5f,folder.left(),0);assertEquals(2.5f,folder.top(),0);
        DesktopGrid.Cell widget=widget("weather",0,0,2,2).snap(2.5f,1,true);
        assertFalse(folder.overlaps(widget));
        assertTrue(widget.overlaps(icon("app",2,1)));
        assertFalse(DesktopGrid.fits(widget,4,6));assertTrue(DesktopGrid.fits(widget,5,6));
        DesktopGrid.Cell whole=folder.snap(1.51f,2.49f,false);
        assertEquals(2f,whole.left(),0);assertEquals(2f,whole.top(),0);
    }
    @Test public void halfCellVacancySurvivesPreviewDropAndRestore(){
        DesktopGrid.Cell left=widget("left",0,0,1,1).snap(.5f,0,true);
        DesktopGrid.Cell right=widget("right",0,0,1,1).snap(2.5f,0,true);
        List<DesktopGrid.Cell> occupied=Arrays.asList(left,right);
        DesktopGrid.Cell target=DesktopGrid.nearest(icon("app",2,0),occupied,4,1,true);
        assertNotNull(target);assertEquals(1.5f,target.left(),0);
        assertNull(DesktopGrid.nearest(icon("app",2,0),occupied,4,1,false));
        List<DesktopGrid.Cell> plan=DesktopGrid.move(occupied,target,4,1,true);
        assertNotNull(plan);List<DesktopGrid.Cell> restored=DesktopGrid.restore(plan,4,1,true);
        assertNotNull(restored);assertEquals(1.5f,DesktopGrid.find(restored,"app").left(),0);
        assertNull(DesktopGrid.move(plan,left.snap(2,0,true),4,1,true));
    }
    @Test public void legacyWidgetAppAndFolderOverlapIsRepaired(){
        List<DesktopGrid.Cell> cells=DesktopGrid.restore(Arrays.asList(icon("app",0,0),icon("folder",0,0),widget("weather",0,0,2,2)),4,5);
        valid(cells,4,5);assertEquals(3,cells.size());assertEquals(0,DesktopGrid.find(cells,"weather").x);
    }
    @Test public void widgetDragRelocatesAppsAndFoldersWithoutChangingOtherWidgets(){
        List<DesktopGrid.Cell> before=Arrays.asList(widget("clock",0,0,2,2),widget("weather",2,0,2,2),icon("app",0,2),icon("folder",1,2));
        List<DesktopGrid.Cell> after=DesktopGrid.move(before,widget("clock",0,2,2,2),4,5);
        valid(after,4,5);assertEquals(2,DesktopGrid.find(after,"weather").x);assertEquals(0,DesktopGrid.find(after,"weather").y);
        assertEquals(0,before.get(0).y);assertEquals(2,before.get(2).y);
    }
    @Test public void widgetOnWidgetAndOffGridDropsAreRejectedWithoutMutation(){
        List<DesktopGrid.Cell> before=Arrays.asList(widget("one",0,0,2,2),widget("two",2,0,2,2));
        assertNull(DesktopGrid.move(before,widget("one",2,0,2,2),4,5));
        assertNull(DesktopGrid.move(before,widget("one",-1,0,2,2),4,5));
        assertNull(DesktopGrid.move(before,widget("one",3,4,2,2),4,5));
        valid(before,4,5);
    }
    @Test public void fullGridRejectsAnAdditionAndKeepsAllExistingItems(){
        List<DesktopGrid.Cell> full=new ArrayList<>();for(int y=0;y<2;y++)for(int x=0;x<3;x++)full.add(icon(x+":"+y,x,y));
        assertNull(DesktopGrid.move(full,widget("new",0,0,2,2),3,2));assertEquals(6,full.size());valid(full,3,2);
    }
    @Test public void resizeReservesTheEntireRectangleAndMovesDisplacedFolder(){
        List<DesktopGrid.Cell> before=Arrays.asList(widget("weather",0,0,2,2),icon("folder",2,0),icon("app",2,1));
        List<DesktopGrid.Cell> after=DesktopGrid.move(before,widget("weather",0,0,3,2),4,4);
        valid(after,4,4);assertEquals(3,DesktopGrid.find(after,"weather").w);assertEquals(3,after.size());
    }
    @Test public void resizeMakesRoomForDisplacedShortcutsOnAFullDesktop(){
        List<DesktopGrid.Cell> full=new ArrayList<>();
        full.add(widget("weather",0,0,2,2));full.add(widget("fixed",2,2,2,2));
        for(int y=0;y<4;y++)for(int x=0;x<4;x++){
            DesktopGrid.Cell app=icon(x+":"+y,x,y);
            if(!app.overlaps(full.get(0))&&!app.overlaps(full.get(1)))full.add(app);
        }
        DesktopGrid.Cell resized=widget("weather",0,0,3,2).snap(.5f,0,true);
        assertNull(DesktopGrid.move(full,resized,4,4,true));
        List<DesktopGrid.Cell> plan=DesktopGrid.move(full,resized,4,4,true,120);
        valid(plan,4,5);assertEquals(full.size(),plan.size());
        assertEquals(.5f,DesktopGrid.find(plan,"weather").left(),0);
        assertTrue(plan.stream().anyMatch(cell->cell.y==4));valid(full,4,4);
        assertNull(DesktopGrid.move(full,resized.at(1,1),4,4,true,120));
        assertNull(DesktopGrid.move(full,resized.at(0,4),4,4,true,120));
    }
    @Test public void allGridSizesBringOldPositionsIntoThePage(){
        for(int columns=3;columns<=12;columns++)for(int rows=1;rows<=12;rows++){
            for(boolean subgrid:new boolean[]{false,true}){
                DesktopGrid.Cell last=icon("offscreen",0,119);
                DesktopGrid.Cell folder=icon("folder",0,rows-1);
                DesktopGrid.Cell app=icon("app",1,0);
                List<DesktopGrid.Cell> fitted=DesktopGrid.fitPage(Arrays.asList(last,folder,app),columns,rows,subgrid);
                valid(fitted,columns,rows);
                assertEquals(3,fitted.size());assertEquals(rows,DesktopGrid.occupiedRows(fitted,rows));
                assertEquals(0,DesktopGrid.find(fitted,"folder").x);assertEquals(rows-1,DesktopGrid.find(fitted,"folder").y);
            }
        }
    }
    @Test public void crowdedPageKeepsWidgetSpansAndHalfSteps(){
        DesktopGrid.Cell clock=widget("clock",0,0,2,2).snap(.5f,.5f,true);
        List<DesktopGrid.Cell> crowded=new ArrayList<>();crowded.add(clock);
        for(int i=0;i<21;i++)crowded.add(icon("app"+i,i%3,i/3));
        List<DesktopGrid.Cell> plan=DesktopGrid.fitPage(crowded,3,1,true);
        int rows=DesktopGrid.occupiedRows(plan,1);valid(plan,3,rows);
        assertEquals(crowded.size(),plan.size());assertEquals(2,DesktopGrid.find(plan,"clock").h);
        assertEquals(.5f,DesktopGrid.find(plan,"clock").top(),0);assertTrue(rows<13);
    }
    @Test public void geometryChangesAndRepeatedRestoreAreStable(){
        List<DesktopGrid.Cell> legacy=Arrays.asList(widget("wide",6,5,4,3),icon("a",6,5),icon("folder",6,5));
        List<DesktopGrid.Cell> first=DesktopGrid.restore(legacy,3,8),second=DesktopGrid.restore(first,3,8);
        valid(first,3,8);valid(second,3,8);
        for(DesktopGrid.Cell cell:first){DesktopGrid.Cell copy=DesktopGrid.find(second,cell.id);assertEquals(cell.x,copy.x);assertEquals(cell.y,copy.y);}
    }
    @Test public void allLegalWidgetTargetsPreserveOccupancyAcrossGridSizes(){
        int checked=0;
        for(int columns=3;columns<=8;columns++)for(int rows=3;rows<=9;rows++){
            List<DesktopGrid.Cell> desired=new ArrayList<>();desired.add(widget("moving",0,0,2,2));
            desired.add(widget("fixed",columns-1,rows-1,1,1));
            for(int i=0;i<Math.min(12,columns*rows-5);i++)desired.add(icon("shortcut"+i,i%columns,i/columns));
            List<DesktopGrid.Cell> current=DesktopGrid.restore(desired,columns,rows);valid(current,columns,rows);
            for(int h=1;h<=Math.min(3,rows);h++)for(int w=1;w<=Math.min(3,columns);w++)for(int y=0;y+h<=rows;y++)for(int x=0;x+w<=columns;x++){
                List<DesktopGrid.Cell> planned=DesktopGrid.move(current,widget("moving",x,y,w,h),columns,rows);
                if(planned!=null){valid(planned,columns,rows);assertEquals(current.size(),planned.size());}
                valid(current,columns,rows);checked++;
            }
        }
        assertTrue(checked>5000);
    }
}
