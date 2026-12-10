package com.nth.desktop3d;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

/** Packed vertices consumed by both the launcher and the offscreen GLES scene check. */
final class DewWebGeometry {
    static final int STRIDE=5;
    final DewWeb web;
    final FloatBuffer threads,beads,body=buffer(4),mist,distantMist;
    private static FloatBuffer buffer(int vertices){
        return ByteBuffer.allocateDirect(vertices*STRIDE*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }
    private static void vertex(FloatBuffer b,float x,float y,float a,float c,float e){
        b.put(x).put(y).put(a).put(c).put(e);
    }
    DewWebGeometry(int w,int h){
        web=new DewWeb(w,h);
        threads=buffer(web.silk.size()*3);
        for(int i=0;i<web.silk.size();i+=2){
            DewWeb.Point a=web.silk.get(i),b=web.silk.get(i+1);
            float dx=b.x-a.x,dy=b.y-a.y,len=(float)Math.hypot(dx,dy);
            float nx=-dy/len,ny=dx/len;
            vertex(threads,a.x,a.y,nx,ny,1);vertex(threads,a.x,a.y,-nx,-ny,-1);vertex(threads,b.x,b.y,nx,ny,1);
            vertex(threads,b.x,b.y,nx,ny,1);vertex(threads,a.x,a.y,-nx,-ny,-1);vertex(threads,b.x,b.y,-nx,-ny,-1);
        }
        beads=buffer(web.drops.size());
        // A fine curtain beyond the fork and a sparser plane close to the lens.
        Random seeds=new Random(9317);
        distantMist=rainSeeds(Math.round(180*web.width*web.height),seeds);
        mist=rainSeeds(Math.round(56*web.width*web.height),seeds);
    }
    private static FloatBuffer rainSeeds(int count,Random seeds){
        FloatBuffer data=buffer(count);
        for(int i=0;i<count;i++)vertex(data,seeds.nextFloat(),seeds.nextFloat(),
                seeds.nextFloat(),seeds.nextFloat(),1);
        return data;
    }
    void update(){
        beads.clear();
        for(DewWeb.Drop drop:web.drops){
            float age=drop.age,x=drop.seat.x,y=drop.seat.y,elongation=1;
            float fraction=age>=0?drop.releasedFraction:drop.beadFraction();
            float r=drop.radius*fraction;
            if(age>=0){
                x+=drop.drift*age;y-=1.18f*age*age;
                elongation+=Math.min(.64f,age*1.7f);
            }
            if(r>.0001f && y>-.08f)vertex(beads,x,y-r*.45f,r,elongation,Math.min(1,fraction*4));
        }

        body.clear();
        vertex(body,web.x,web.y,0,0,1);vertex(body,web.x,web.y,0,1,1);
        vertex(body,web.x,web.y,1,0,1);vertex(body,web.x,web.y,1,1,1);
    }
}
