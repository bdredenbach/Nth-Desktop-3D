package com.nth.desktop3d;

import java.util.ArrayList;
import java.util.List;

/** Pure cell occupancy policy shared by widgets, apps and folders. Plans never mutate input. */
public final class DesktopGrid {
    private DesktopGrid() {}
    public static final class Cell {
        public final String id;
        public final boolean widget;
        public final int x,y,w,h;
        public final int halfX,halfY;
        public Cell(String id,boolean widget,int x,int y,int w,int h){this(id,widget,x,y,w,h,0,0);}
        public Cell(String id,boolean widget,int x,int y,int w,int h,int halfX,int halfY){
            this.id=id;this.widget=widget;this.x=x;this.y=y;this.w=w;this.h=h;this.halfX=halfX;this.halfY=halfY;
        }
        public float left(){return x + halfX * .5f;}
        public float top(){return y + halfY * .5f;}
        public Cell at(int x,int y){return new Cell(id,widget,x,y,w,h);}
        Cell snap(float left,float top,boolean subgrid){
            if (!subgrid) return at(Math.round(left),Math.round(top));
            return atHalf(Math.round(left*2),Math.round(top*2));
        }
        private Cell atHalf(int x2,int y2){
            return new Cell(id,widget,Math.floorDiv(x2,2),Math.floorDiv(y2,2),w,h,x2&1,y2&1);
        }
        public boolean overlaps(Cell other){return left()<other.left()+other.w&&left()+w>other.left()&&top()<other.top()+other.h&&top()+h>other.top();}
    }
    public static Cell find(List<Cell> cells,String id){for(Cell c:cells)if(c.id.equals(id))return c;return null;}
    public static boolean fits(Cell cell,int columns,int rows){return cell.w>0&&cell.h>0&&cell.x>=0&&cell.y>=0&&cell.left()+cell.w<=columns&&cell.top()+cell.h<=rows;}
    static boolean free(Cell candidate,List<Cell> placed,int columns,int rows){
        if(!fits(candidate,columns,rows))return false;
        for(Cell other:placed)if(candidate.overlaps(other))return false;
        return true;
    }
    public static Cell nearest(Cell desired,List<Cell> placed,int columns,int rows){
        return nearest(desired,placed,columns,rows,false);
    }
    static Cell nearest(Cell desired,List<Cell> placed,int columns,int rows,boolean subgrid){
        if(free(desired,placed,columns,rows))return desired;
        Cell best=null;
        long distance=Long.MAX_VALUE;
        int step=subgrid?1:2, wantedX=2*desired.x+desired.halfX, wantedY=2*desired.y+desired.halfY;
        for(int y=0;y<=2*(rows-desired.h);y+=step)for(int x=0;x<=2*(columns-desired.w);x+=step){
            long dx=(long)x-wantedX,dy=(long)y-wantedY,d=dx*dx+dy*dy;
            if(d>=distance)continue;
            Cell candidate=desired.atHalf(x,y);
            if(free(candidate,placed,columns,rows)){best=candidate;distance=d;}
        }
        return best;
    }
    /** Repairs legacy overlap and geometry changes, reserving complete widget rectangles first. */
    public static List<Cell> restore(List<Cell> desired,int columns,int rows){
        return restore(desired,columns,rows,false);
    }
    static List<Cell> restore(List<Cell> desired,int columns,int rows,boolean subgrid){
        List<Cell> result=new ArrayList<>();
        for(int pass=0;pass<2;pass++)for(Cell cell:desired){
            if(cell.widget!=(pass==0))continue;
            Cell bounded=new Cell(cell.id,cell.widget,cell.x,cell.y,Math.min(columns,Math.max(1,cell.w)),Math.min(rows,Math.max(1,cell.h)),cell.halfX,cell.halfY);
            Cell position=nearest(bounded,result,columns,rows,subgrid);
            if(position==null)return null;
            result.add(position);
        }
        return result;
    }
    /** Reflow stale coordinates into the requested page before allocating denser rows. */
    static List<Cell> fitPage(List<Cell> desired,int columns,int requestedRows,boolean subgrid){
        int rows=requestedRows,area=0;
        for(Cell cell:desired){
            rows=Math.max(rows,cell.h);
            area+=Math.min(columns,cell.w)*cell.h;
        }
        rows=Math.max(rows,(area+columns-1)/columns);
        while(rows<=120){
            // Reserve in-bounds positions first so an old off-screen item cannot take a neighbor's slot.
            List<Cell> ordered=new ArrayList<>(desired.size());
            for(Cell cell:desired)if(fits(cell,columns,rows))ordered.add(cell);
            for(Cell cell:desired)if(!fits(cell,columns,rows))ordered.add(cell);
            List<Cell> fitted=restore(ordered,columns,rows,subgrid);
            if(fitted!=null)return fitted;
            rows++;
        }
        throw new IllegalStateException("Desktop layout exceeds safe capacity");
    }

    static int occupiedRows(List<Cell> plan,int minimum){
        int rows=minimum;
        for(Cell cell:plan)rows=Math.max(rows,(int)Math.ceil(cell.top()+cell.h));
        return rows;
    }

    /** Keeps other widgets fixed; displaced apps/folders move to the nearest vacant cells. */
    public static List<Cell> move(List<Cell> current,Cell target,int columns,int rows){
        return move(current,target,columns,rows,false);
    }
    static List<Cell> move(List<Cell> current,Cell target,int columns,int rows,boolean subgrid){
        return move(current,target,columns,rows,subgrid,rows);
    }
    /** Keep the target in bounds. Only displaced shortcuts may use additional rows on the same page. */
    static List<Cell> move(List<Cell> current,Cell target,int columns,int rows,boolean subgrid,int maxRows){
        if(!fits(target,columns,rows))return null;
        List<Cell> result=new ArrayList<>(),displaced=new ArrayList<>();
        for(Cell cell:current)if(!cell.id.equals(target.id)&&cell.widget){
            if(target.overlaps(cell))return null;
            result.add(cell);
        }
        result.add(target);
        for(Cell cell:current)if(!cell.widget&&!cell.id.equals(target.id)){
            if(free(cell,result,columns,rows))result.add(cell);else displaced.add(cell);
        }
        for(Cell cell:displaced){
            Cell position=nearest(cell,result,columns,rows,subgrid);
            while(position==null && rows<maxRows)
                position=nearest(cell,result,columns,++rows,subgrid);
            if(position==null)return null;
            result.add(position);
        }
        return result;
    }
}
