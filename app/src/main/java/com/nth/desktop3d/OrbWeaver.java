package com.nth.desktop3d;

import java.nio.FloatBuffer;

/** Feet are planted in web coordinates. The photographed legs flex between their roots and toes. */
final class OrbWeaver {
    private static final float UNIT=.139f/384, BODY_WIDTH=.66f, BODY_LENGTH=.89f;
    // Root, two joints and toe for each left leg on the dorsal texture (x, y, sampling half-width).
    private static final int[][] LEGS={
            {165,165,9, 131,124,13, 106,74,11, 74,5,3},
            {159,171,9, 119,157,13, 81,124,10, 31,101,3},
            {154,188,8, 111,197,12, 76,222,10, 37,280,3},
            {155,198,8, 117,228,12, 93,278,11, 86,378,3}
    };
    // Body outline (y, half-width), including the two short palps ahead of the head.
    private static final int[][] BODY={
            {97,39},{117,37},{145,36},{174,36},{184,43},
            {201,50},{231,66},{262,72},{290,61},{321,37},{345,8}
    };
    static final int VERTICES=(8*3+BODY.length-1)*6;
    static final class Foot {
        float x,y,fromX,fromY,toX,toY,progress=1,cooldown;
    }
    final Foot[] feet=new Foot[8];
    private int nextFoot;
    private float c,s;
    private final float[] px=new float[4],py=new float[4],nx=new float[4],ny=new float[4];
    private final float[] prev=new float[8],curr=new float[8];

    OrbWeaver(DewWeb web){
        c=(float)Math.cos(web.heading);s=(float)Math.sin(web.heading);
        for(int i=0;i<feet.length;i++){
            Foot f=new Foot();feet[i]=f;
            chooseGrip(web,i,0);
            f.x=f.toX;f.y=f.toY;f.cooldown=.035f*(i%4);
        }
    }
    private static float side(int i){return i<4?1:-1;}
    private void chooseGrip(DewWeb web,int i,float lead){
        Foot f=feet[i];int[] leg=LEGS[i%4];
        float lx=(leg[9]-192)*UNIT*.93f*side(i);
        float ly=(190-leg[10])*UNIT+lead;
        float targetX=web.x+c*lx-s*ly,targetY=web.y+s*lx+c*ly;
        f.toX=targetX;f.toY=targetY;
        // A reaching leg grips nearby silk when there is a strand within its span.
        float reach=.024f,best=reach*reach;
        for(int j=0;j<web.silk.size();j+=2){
            DewWeb.Point a=web.silk.get(j),b=web.silk.get(j+1);
            if(targetX<Math.min(a.x,b.x)-reach || targetX>Math.max(a.x,b.x)+reach
                    || targetY<Math.min(a.y,b.y)-reach || targetY>Math.max(a.y,b.y)+reach)continue;
            float dx=b.x-a.x,dy=b.y-a.y;
            float u=Math.max(0,Math.min(1,((targetX-a.x)*dx+(targetY-a.y)*dy)/(dx*dx+dy*dy+1e-10f)));
            float gx=a.x+u*dx,gy=a.y+u*dy;
            float score=(targetX-gx)*(targetX-gx)+(targetY-gy)*(targetY-gy);
            if(score<best){best=score;f.toX=gx;f.toY=gy;}
        }
    }
    void step(DewWeb web,float dt){
        if(dt<=0)return;
        c=(float)Math.cos(web.heading);s=(float)Math.sin(web.heading);
        int airborne=0;
        for(int i=0;i<feet.length;i++){
            Foot f=feet[i];f.cooldown=Math.max(0,f.cooldown-dt);
            if(f.progress>=1)continue;
            f.progress=Math.min(1,f.progress+dt/(.135f+.025f*(i%4)));
            float u=f.progress*f.progress*(3-2*f.progress);
            f.x=f.fromX+(f.toX-f.fromX)*u;
            f.y=f.fromY+(f.toY-f.fromY)*u;
            if(f.progress<1)airborne++;
        }
        // Opposite sides and different leg pairs take turns. At least five toes stay planted.
        for(int j=0;j<8 && airborne<3;j++){
            int i=(nextFoot+j*3)%8;Foot f=feet[i];int pair=i%4;
            if(f.progress<1 || f.cooldown>0)continue;
            int[] leg=LEGS[pair];
            float lx=(leg[9]-192)*UNIT*.93f*side(i),ly=(190-leg[10])*UNIT;
            float dx=web.x+c*lx-s*ly-f.x,dy=web.y+s*lx+c*ly-f.y;
            float limit=.023f+.002f*((i+pair)%3);
            boolean feel=pair==0 && web.pause>0 && web.probeFoot==i && web.probeReady;
            if(!feel && dx*dx+dy*dy<limit*limit)continue;
            chooseGrip(web,i,feel?.016f:.014f*web.walking);
            if(feel)web.probeReady=false;
            if(Math.abs(f.toX-f.x)+Math.abs(f.toY-f.y)<.002f){f.cooldown=.09f;continue;}
            f.fromX=f.x;f.fromY=f.y;f.progress=0;f.cooldown=.22f+.02f*pair;
            nextFoot=(i+3)%8;
            break;
        }
    }

    private static void emit(FloatBuffer out,float[] v,int off,float edge){
        out.put(v[off]).put(v[off+1]).put(v[off+2]).put(v[off+3]).put(edge);
    }
    private void strip(FloatBuffer out,int row){
        if(row>0){
            emit(out,prev,0,-1);emit(out,prev,4,1);emit(out,curr,0,-1);
            emit(out,curr,0,-1);emit(out,prev,4,1);emit(out,curr,4,1);
        }
        System.arraycopy(curr,0,prev,0,8);
    }
    private void point(DewWeb web,int off,float lx,float ly,float u,float v){
        curr[off]=web.x+c*lx-s*ly;curr[off+1]=web.y+s*lx+c*ly;
        curr[off+2]=u/384f;curr[off+3]=v/384f;
    }
    void mesh(DewWeb web,FloatBuffer out){
        out.clear();
        for(int i=0;i<8;i++){
            int[] leg=LEGS[i%4];Foot foot=feet[i];
            float sign=side(i),dx=foot.x-web.x,dy=foot.y-web.y;
            float toeX=c*dx+s*dy,toeY=-s*dx+c*dy;
            float bend=(float)Math.sin(Math.PI*foot.progress);
            for(int j=0;j<4;j++){
                float u=j/3f,w=u*u*(3-2*u);
                px[j]=(leg[3*j]-192)*UNIT*sign*(BODY_WIDTH+(.93f-BODY_WIDTH)*u)
                        +w*(toeX-(leg[9]-192)*UNIT*sign*.93f);
                py[j]=(190-leg[3*j+1])*UNIT*(BODY_LENGTH+(1-BODY_LENGTH)*u)
                        +w*(toeY-(190-leg[10])*UNIT);
                // Flex at the knees and lift the tarsus during the swing phase.
                px[j]-=sign*bend*(j==1?.0058f:j==2?.0041f:0);
                py[j]+=bend*(j==1?.0025f:j==2?.0058f:.0012f*u);
            }
            for(int j=0;j<4;j++){
                int a=Math.max(0,j-1),b=Math.min(3,j+1);
                float vx=px[b]-px[a],vy=py[b]-py[a];
                float len=Math.max(.0001f,(float)Math.hypot(vx,vy));
                nx[j]=vy/len;ny[j]=-vx/len;
                float du=(leg[3*b]-leg[3*a])*sign,dv=leg[3*b+1]-leg[3*a+1];
                float srcLen=(float)Math.hypot(du,dv);
                float u=192+(leg[3*j]-192)*sign,v=leg[3*j+1];
                float radius=leg[3*j+2],width=radius*UNIT*.64f;
                for(int k=0;k<2;k++){
                    float side=2*k-1;
                    point(web,4*k,px[j]+side*nx[j]*width,py[j]+side*ny[j]*width,
                            u-side*dv/srcLen*radius,v+side*du/srcLen*radius);
                }
                strip(out,j);
            }
        }
        for(int j=0;j<BODY.length;j++){
            int v=BODY[j][0],half=BODY[j][1];
            for(int k=0;k<2;k++){
                float side=2*k-1;
                point(web,k*4,side*half*UNIT*BODY_WIDTH,(190-v)*UNIT*BODY_LENGTH,192+side*half,v);
            }
            strip(out,j);
        }
    }
}
