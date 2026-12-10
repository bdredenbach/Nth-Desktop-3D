package com.nth.desktop3d;

/** A close visitor approaches the glass, folds its wings, rests, then flies out of frame. */
final class MeadowLanding {
    static final float PERIOD = 236f, DURATION = 12f;
    float x, y, size, angle, folded, reach, elevation;
    int species;

    static float start(int cycle) {
        return cycle*PERIOD + 132f + 31f*(float)Math.sin(cycle*2.31);
    }

    boolean sample(float seconds, float width, float height) {
        int cycle=(int)(seconds/PERIOD);
        float age=seconds-start(cycle);
        if (age<0 || age>DURATION || width<=0 || height<=0) return false;
        species=(cycle+1)%3;
        float side=cycle%2==0 ? -1 : 1;
        float shorter=Math.min(width,height);
        float targetX=width*(.50f+.22f*(float)Math.sin(.86+cycle*2.4));
        float targetY=height*(.40f+.14f*(float)Math.sin(cycle*1.8));
        float arrival=ease(age/3.8f), departure=ease((age-8.5f)/3.5f);
        float away=1-arrival;
        float entry=side<0 ? -.20f*shorter : width+.20f*shorter;
        float exit=side<0 ? width+.20f*shorter : -.20f*shorter;
        float bank=(float)Math.sin(Math.PI*arrival);
        x=targetX+(entry-targetX)*away+(exit-targetX)*departure;
        y=targetY+shorter*(.17f*away-.20f*departure+bank*(.09f+.05f*(float)Math.sin(arrival*8)));
        // Two short steps and a pause once all six feet touch the glass.
        float step=ease((age-5.0f)/.72f)+ease((age-6.4f)/.64f);
        x+=shorter*.006f*step*(-side)*(1-departure);
        y-=shorter*.008f*step*(1-departure);
        folded=ease((age-3.4f)/.65f)*(1-ease((age-8.0f)/.65f));
        elevation=away+departure;
        float naturalSize=species==2 ? .215f : species==0 ? .153f : .123f;
        size=shorter*naturalSize*(1-.65f*elevation);
        float yaw=-side*(54f+9f*(float)Math.sin(age*1.9)*bank);
        angle=yaw*(1-folded)+(-side*(28f+8f*step))*folded;
        float beat=.5f+.5f*(float)Math.cos(age*(species==2?16f:39f));
        reach=1-(1-folded)*(1-beat)*(species==2?.32f:.13f);
        return true;
    }

    private static float ease(float value) {
        float u=Math.max(0, Math.min(1, value));
        return u*u*(3-2*u);
    }
}
