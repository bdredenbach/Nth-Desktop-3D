package com.nth.desktop3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Glass damage belongs to the shortcut. Only an impact from a released throw can advance it. */
final class GravityGlass {
    static final float HARD_HIT = 380f; // Incoming normal speed, dp per second.
    static final int MAX_PIECES = 144;
    static final int LEFT=0, TOP=1, RIGHT=2, BOTTOM=3;
    // Centers of mass of the eight matching cutouts in gravity_shards.webp, in pane coordinates.
    static final float[] CX={.1556f,.5436f,.8599f,.2594f,.7007f,.2027f,.5977f,.9249f};
    static final float[] CY={.1682f,.1559f,.2523f,.5207f,.5778f,.8669f,.8707f,.7906f};

    static final class Shell {
        int hits, firstSide, secondSide;
        private long lastThrow;

        boolean impact(float speed, int side, long throwId) {
            if (throwId<=lastThrow || hits>=3 || speed<HARD_HIT) return false;
            lastThrow=throwId;
            if (hits==0) firstSide=side;
            if (hits==1) secondSide=side;
            hits++;
            return true;
        }
    }

    static final class Piece {
        final int tile, page;
        final float size, tumble;
        float x,y,vx,vy,angle,spin,age;

        Piece(int tile,int page,float size,float tumble) {
            this.tile=tile;this.page=page;this.size=size;this.tumble=tumble;
        }

        float faceWidth() { return .20f+.80f*Math.abs((float)Math.cos(age*tumble)); }
    }

    final List<Piece> pieces=new ArrayList<>();
    private final Random random=new Random(37109);

    void shatter(int page,float x,float y,float size,float angle,float vx,float vy,int side) {
        while (pieces.size()+CX.length>MAX_PIECES) pieces.remove(0);
        double rad=Math.toRadians(angle);
        float cos=(float)Math.cos(rad),sin=(float)Math.sin(rad);
        float awayX=side==LEFT?1:side==RIGHT?-1:0;
        float awayY=side==TOP?1:side==BOTTOM?-1:0;
        for (int i=0;i<CX.length;i++) {
            float lx=CX[i]-.5f,ly=CY[i]-.5f;
            float dx=lx*cos-ly*sin,dy=lx*sin+ly*cos;
            Piece p=new Piece(i,page,size,.65f+random.nextFloat()*1.35f);
            p.x=x+dx*size;p.y=y+dy*size;p.angle=angle;
            float burst=210+random.nextFloat()*130;
            p.vx=dx*burst+awayX*80+SceneMath.clamp(vx,-600,600)*.10f;
            p.vy=dy*burst+awayY*80+SceneMath.clamp(vy,-600,600)*.10f;
            p.spin=(random.nextBoolean()?1:-1)*(55+random.nextFloat()*125);
            pieces.add(p);
        }
    }

    void step(int page,float dt,float width,float height,float tiltX,float tiltY) {
        if(dt<=0 || width<1 || height<1) return;
        float drag=(float)Math.exp(-1.35f*dt);
        for(Piece p:pieces) {
            if(p.page!=page)continue;
            p.age+=dt;
            float driftX=tiltX*25+11*(float)Math.sin(p.age*.43f+p.tile*1.7f);
            float driftY=tiltY*22+9*(float)Math.cos(p.age*.31f+p.tile);
            p.vx=driftX+(p.vx-driftX)*drag;p.vy=driftY+(p.vy-driftY)*drag;
            p.x+=p.vx*dt;p.y+=p.vy*dt;
            float margin=Math.min(p.size*.12f,Math.min(width,height)*.25f);
            if(p.x<margin || p.x>width-margin) {p.x=SceneMath.clamp(p.x,margin,width-margin);p.vx=(p.x==margin?1:-1)*Math.abs(p.vx)*.68f;}
            if(p.y<margin || p.y>height-margin) {p.y=SceneMath.clamp(p.y,margin,height-margin);p.vy=(p.y==margin?1:-1)*Math.abs(p.vy)*.68f;}
            p.angle=(p.angle+p.spin*dt)%360;
            p.spin=Math.copySign(12+(Math.abs(p.spin)-12)*drag,p.spin);
        }
    }
}
