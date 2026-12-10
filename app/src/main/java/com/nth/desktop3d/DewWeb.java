package com.nth.desktop3d;

import java.util.ArrayList;
import java.util.Random;

/** A web in short-screen-side units. Silk, attached dew and walking routes share the same nodes. */
final class DewWeb {
    private static final int SPOKES = 32, RINGS = 17, STEPS = 5;
    // Actual silk tie-offs on the two projecting elm twigs, bark and lower fork (Y up).
    private static final float[][] ANCHORS = {
        {.961f,.55f},{.811f,.775f},{.186f,.827f},{.038f,.52f},
        {.145f,.277f},{.516f,.050f},{.849f,.265f}
    };
    static final class Point {
        final float x,y;
        Point(float x,float y){this.x=x;this.y=y;}
    }
    static final class Drop {
        final Point seat;
        final float radius;
        float age=-1, drift;
        float moisture=1, releasedFraction=1;

        float beadFraction(){
            // A thin film gathers before a distinct bead is visible.
            return Math.max(0,(moisture-.12f)/.88f);
        }
        Drop(Point seat,float radius){this.seat=seat;this.radius=radius;}
    }

    final float width,height;
    final ArrayList<Point> silk=new ArrayList<>();
    final ArrayList<Drop> drops=new ArrayList<>();
    final Point[][] nodes=new Point[RINGS+1][SPOKES];
    private final Point[] exits=new Point[2];
    private final int[] gates={SPOKES/2,0}; // Left trunk and right trunk.
    private final Random random=new Random(70123);
    private final ArrayList<Point> route=new ArrayList<>();
    private int next,side,trip;
    private boolean outside;
    float x,y,heading,walkPhase,walking,pause=2;
    final OrbWeaver gait;
    private final Random locomotion=new Random(46531);
    private float runRemaining=.14f,speed,turnSpeed;
    int probeFoot;
    boolean probeReady=true;
    private float shimmerTime,impactX,impactY,impactAge=100;

    DewWeb(int w,int h){
        int shortSide=Math.min(w,h);
        width=(float)w/shortSide; height=(float)h/shortSide;
        Point hub=uv(.447f,.53f);
        Point[] anchors=new Point[ANCHORS.length];
        for(int j=0;j<anchors.length;j++)anchors[j]=uv(ANCHORS[j][0],ANCHORS[j][1]);
        // A taut perimeter is fastened to wood. The capture spiral ends inside it;
        // the freely spaced radial threads continue all the way out to the perimeter.
        for(int j=0;j<anchors.length;j++)
            strand(anchors[j],anchors[(j+1)%anchors.length],0,.035f,.0029f);
        for(int i=0;i<SPOKES;i++){
            double angle=(i+(i%16==0?0:(random.nextFloat()-.5f)*.38f))*2*Math.PI/SPOKES;
            float dx=(float)Math.cos(angle)*width,dy=(float)Math.sin(angle)*height*.82f;
            float limit=Float.MAX_VALUE;
            for(int j=0;j<anchors.length;j++){
                Point a=anchors[j],b=anchors[(j+1)%anchors.length];
                float ex=b.x-a.x,ey=b.y-a.y,det=dx*ey-dy*ex;
                if(Math.abs(det)<.000001f)continue;
                float ax=a.x-hub.x,ay=a.y-hub.y;
                float ray=(ax*ey-ay*ex)/det,along=(ax*dy-ay*dx)/det;
                if(ray>0 && along>=0 && along<=1)limit=Math.min(limit,ray);
            }
            Point tie=new Point(hub.x+dx*limit,hub.y+dy*limit);
            nodes[0][i]=hub;
            float outer=Math.min(limit*.91f,.44f+.023f*(float)Math.sin(angle*3+.6));
            for(int ring=1;ring<RINGS;ring++){
                float u=(ring+(random.nextFloat()-.5f)*.35f)/(RINGS-1);
                float r=(float)Math.pow(u,1.12)*outer;
                nodes[ring][i]=new Point(hub.x+dx*r,hub.y+dy*r);
            }
            nodes[RINGS][i]=tie;
        }
        for(int i=0;i<SPOKES;i++){
            strand(hub,nodes[RINGS][i],0,.024f,.0027f);
            for(int k=1;k<RINGS;k++){
                float wet=(float)k/RINGS;
                Point a=nodes[k][i],b=nodes[k][(i+1)%SPOKES];
                strand(a,b,sag(k),k<4?.059f:.010f+.010f*(1-wet),.0017f+.0035f*wet);
            }
        }
        for(int s=0;s<2;s++){
            Point gate=nodes[RINGS][gates[s]];
            float exitX=s==0?-.20f:width+.20f;
            exits[s]=new Point(exitX,gate.y+(exitX-gate.x)*(gate.y-hub.y)/(gate.x-hub.x));
            strand(gate,exits[s],0,.045f,.0023f);
        }
        x=hub.x;y=hub.y;
        planOutward();
        gait=new OrbWeaver(this);
    }

    private Point uv(float x,float y){return new Point(x*width,y*height);}
    private static float distance(Point a,Point b){return (float)Math.hypot(b.x-a.x,b.y-a.y);}
    private static Point curve(Point a,Point b,float u,float sag){
        return new Point(a.x+(b.x-a.x)*u,a.y+(b.y-a.y)*u-4*u*(1-u)*sag*distance(a,b));
    }
    private static float sag(int ring){return .035f+.067f*ring/RINGS;}
    private void strand(Point a,Point b,float sag,float spacing,float size){
        Point previous=a;
        for(int j=1;j<=STEPS;j++){
            Point p=curve(a,b,j/(float)STEPS,sag);
            silk.add(previous);silk.add(p);previous=p;
        }
        float length=distance(a,b);
        for(float d=spacing*(.25f+.6f*random.nextFloat());d<length-spacing*.12f;){
            float pick=random.nextFloat();
            drops.add(new Drop(curve(a,b,d/length,sag),size*(.46f+1.13f*pick*pick)));
            d+=spacing*(.55f+.9f*random.nextFloat());
        }
    }

    private void alongRing(int ring,int from,int delta){
        int direction=Integer.signum(delta);
        for(int j=0;j<Math.abs(delta);j++){
            int a=(from+direction*j+SPOKES*2)%SPOKES, b=(a+direction+SPOKES)%SPOKES;
            for(int s=1;s<=STEPS;s++)route.add(curve(nodes[ring][a],nodes[ring][b],s/(float)STEPS,sag(ring)));
        }
    }
    private void planOutward(){
        route.clear();next=0;outside=false;
        side=trip++==0?1:random.nextInt(2);
        int gate=gates[side],delta=(random.nextBoolean()?1:-1)*(2+random.nextInt(6));
        int start=(gate-delta+SPOKES)%SPOKES,ring=4+random.nextInt(9);
        route.add(nodes[ring][start]);alongRing(ring,start,delta);
        route.add(nodes[RINGS][gate]);route.add(exits[side]);
    }
    private void planReturn(){
        route.clear();next=0;outside=true;
        int gate=gates[side],ring=3+random.nextInt(10),delta=(random.nextBoolean()?1:-1)*(2+random.nextInt(6));
        route.add(nodes[RINGS][gate]);route.add(nodes[ring][gate]);
        alongRing(ring,gate,delta);route.add(nodes[0][0]);
    }

    void step(float ambientDt,float touchDt){
        shimmerTime+=ambientDt;impactAge+=touchDt;
        for(Drop drop:drops){
            if(drop.age>=0){
                drop.age+=touchDt;
                if(drop.age>=2.15f)drop.age=-1;
            }
            if(drop.moisture<1 && ambientDt>0){
                // Match the drifting mist bank in nature.frag in web-space coordinates.
                float bank=.5f+.5f*(float)Math.sin(4.1f*drop.seat.x+5.0f*drop.seat.y
                        -.42f*shimmerTime+.65f*Math.sin(drop.seat.y*4));
                float rate=(.035f+.058f*bank)/(1+95*drop.radius);
                drop.moisture=Math.min(1,drop.moisture+ambientDt*rate);
            }
        }
        if(ambientDt>0){
            walk(ambientDt);
            gait.step(this,ambientDt);
        }
    }
    private void rest(float seconds){
        pause=seconds;
        speed=0;walking=0;
        probeFoot=locomotion.nextBoolean()?0:4;
        probeReady=true;
    }
    private void walk(float dt){
        Point goal=route.get(next);
        float dx=goal.x-x,dy=goal.y-y,length=(float)Math.hypot(dx,dy);
        float desired=(float)Math.atan2(-dx,dy);
        float angle=(float)Math.atan2(Math.sin(desired-heading),Math.cos(desired-heading));
        if(pause>0)pause=Math.max(0,pause-dt);
        // Set the feet and turn the forebody before pulling onto the next strand.
        float targetTurn=pause>.32f?0:Math.max(-3.8f,Math.min(3.8f,angle*7.5f));
        turnSpeed+=(targetTurn-turnSpeed)*Math.min(1,dt*11);
        heading+=turnSpeed*dt;
        if(pause>0)return;
        float pull=.065f+.016f*(float)Math.cos(walkPhase)+.007f*(float)Math.sin(shimmerTime*1.41f);
        float alignment=Math.max(0,(float)Math.cos(angle));
        float target=pull*alignment*Math.min(1,.23f+runRemaining/.035f);
        speed+=(target-speed)*Math.min(1,dt*(target>speed?6:13));
        float advance=Math.min(speed*dt,length);
        if(length>.00001f){
            x+=dx/length*advance;y+=dy/length*advance;
            walkPhase+=advance*192;walking=Math.min(1,speed/.055f);runRemaining-=advance;
        }
        if(length<=speed*dt+.000001f){
            if(++next==route.size()){
                if(outside){planOutward();rest(1.2f+locomotion.nextFloat()*2.4f);}
                else {planReturn();rest(2+locomotion.nextFloat()*4);}
                runRemaining=.10f+locomotion.nextFloat()*.17f;
                return;
            }
            if(next==1 || next==route.size()-2)runRemaining=0;
        }
        if(runRemaining<=0){
            rest(.18f+locomotion.nextFloat()*.7f);
            runRemaining=.11f+locomotion.nextFloat()*.22f;
        }
    }

    float shiftX(float px,float py,float tilt){
        return tilt*.032f+.0035f*(float)Math.sin(shimmerTime*.73f+py*4)*flex(px,py);
    }
    float shiftY(float px,float py,float tilt){
        float wave=0;
        if(impactAge<1.4f){
            float dist=(float)Math.hypot(px-impactX,py-impactY);
            wave=.009f*(float)(Math.sin(impactAge*29-dist*32)*Math.exp(-impactAge*4-dist*5));
        }
        return tilt*.032f+flex(px,py)*wave;
    }
    private float flex(float px,float py){
        return Math.max(0,1-2*Math.abs(px/width-.5f))*Math.max(0,1-2*Math.abs(py/height-.5f));
    }
    void shake(float u,float v,float tiltX,float tiltY){
        float tapX=u*width,tapY=v*height;
        // Find a real bead even in a gap, then shake loose a cluster on the adjacent strands.
        Drop closest=null;float best=Float.MAX_VALUE;
        for(Drop d:drops){
            float dx=d.seat.x+shiftX(d.seat.x,d.seat.y,tiltX)-tapX;
            float dy=d.seat.y+shiftY(d.seat.x,d.seat.y,tiltY)-tapY;
            float score=dx*dx+dy*dy;
            if(score<best){best=score;closest=d;}
        }
        if(closest==null)return;
        impactX=closest.seat.x;impactY=closest.seat.y;impactAge=0;
        for(Drop d:drops)if(d.age<0 && d.beadFraction()>.12f && distance(closest.seat,d.seat)<.081f){
            d.releasedFraction=d.beadFraction();d.moisture=0;
            d.age=0;d.drift=(random.nextFloat()-.5f)*.05f;
        }
    }
    float time(){return shimmerTime;}
    float impactX(){return impactX;}
    float impactY(){return impactY;}
    float impactAge(){return impactAge;}
}
