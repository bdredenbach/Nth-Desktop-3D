package com.nth.desktop3d;

import java.util.Random;

/** Four leaves share their rendered poses with touch picking. Distances use the short screen side. */
final class CanopyLeaves {
    static final int COUNT = 4;
    private static final float[] SPANS = {.078f, .103f, .133f, .159f};
    private final float[] lane = {.45f, .79f, .36f, .63f};
    private final float[] height = {.81f, .64f, .40f, .25f};
    private final int[] specimen = {1, 3, 4, 2};
    private int nextSpecimen;
    private final float[] velocity = new float[COUNT];
    private final Random random = new Random(1742);
    final float[] pose = new float[4*COUNT];     // UV center, physical span, rotation
    final float[] surface = new float[2*COUNT]; // projected width and atlas tile
    private float time, aspectX, aspectY;

    CanopyLeaves() {
        for (int i=0;i<COUNT;i++) velocity[i]=-fallSpeed(i);
    }

    private static float fallSpeed(int i) { return .016f + .0035f*i; }

    synchronized void frame(float dt,int width,int pixelsHigh,float tiltX,float tiltY) {
        float shortSide=Math.min(width,pixelsHigh);
        aspectX=width/shortSide;
        aspectY=pixelsHigh/shortSide;
        time+=dt;
        for (int i=0; i<COUNT; i++) {
            float span=SPANS[i], fall=fallSpeed(i);
            // Linear drag brings a lifted leaf back to its gentle terminal descent.
            float decay=(float)Math.exp(-2.1f*dt);
            float travel=(velocity[i]+fall)*(1-decay)/2.1f-fall*dt;
            velocity[i]=(velocity[i]+fall)*decay-fall;
            height[i]+=travel/aspectY;
            if(height[i]<-span/aspectY) {
                height[i]=1+span/aspectY;
                lane[i]=.13f+.74f*random.nextFloat();
                specimen[i]=nextSpecimen;
                nextSpecimen=(nextSpecimen+5)%6;
            }
            float phase=time*(.51f+i*.074f)+i*2.27f;
            float drift=(float)Math.sin(phase)*.037f+(float)Math.sin(phase*.57f+i)*.019f;
            float parallax=.021f+i*.012f;
            int p=4*i;
            pose[p]=lane[i]+(drift+tiltX*parallax)/aspectX;
            pose[p+1]=height[i]+tiltY*parallax/aspectY;
            pose[p+2]=span;
            pose[p+3]=i*1.27f+.52f*(float)Math.sin(phase*.88f)+.22f*(float)Math.sin(phase*1.37f);
            surface[2*i]=.46f+.54f*Math.abs((float)Math.cos(phase*.71f));
            surface[2*i+1]=specimen[i];
        }
    }

    synchronized boolean lift(float x,float y) {
        if(aspectX==0 || aspectY==0)return false;
        for (int i=COUNT-1;i>=0;i--) {
            int p=i*4;
            float dx=(x-pose[p])*aspectX, dy=(y-pose[p+1])*aspectY;
            float cs=(float)Math.cos(pose[p+3]), sn=(float)Math.sin(pose[p+3]);
            float localX=(cs*dx+sn*dy)/(pose[p+2]*surface[2*i]*.50f+.012f);
            float localY=(-sn*dx+cs*dy)/(pose[p+2]*.50f+.012f);
            if(localX*localX+localY*localY>1)continue;
            // Leave room overhead even on a repeated tap near the top.
            float headroom=Math.max(0,(1-y)*aspectY-pose[p+2]*.40f);
            velocity[i]=Math.min(.43f+.018f*i,2.1f*headroom);
            return true;
        }
        return false;
    }
}
