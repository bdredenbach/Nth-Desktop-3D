package com.nth.desktop3d;

/** Unpinned shortcuts drift in a level chamber. Touch releases supply independent momentum. */
final class GravityMotion {
    private float pending;
    private double seconds;

    float advance(float elapsed,boolean batterySaver){
        pending+=Math.max(0,Math.min(elapsed,.08f));
        // Coalesce display ticks without slowing the simulation on a 60/90/120 Hz screen.
        if(batterySaver && pending+1e-6f<.05f)return 0;
        float dt=Math.min(pending,.10f);
        pending=0;
        seconds+=dt;
        return dt;
    }

    void pause(){pending=0;}

    static float phaseFor(String id){
        int hash=id.hashCode()*0x9e3779b9;
        return (hash>>>8)*(6.2831853f/16777216f);
    }

    float driftX(float phase){
        return (float)(15*Math.sin(.37*seconds+phase)+5*Math.cos(.17*seconds+2*phase));
    }

    float driftY(float phase){
        return (float)(14*Math.cos(.31*seconds+phase)+5*Math.sin(.23*seconds+3*phase));
    }

    /** Turn inward near either wall, so idle folders can leave the floor and corners. All lengths in dp. */
    static float edgeDrift(float position,float travel){
        float margin=Math.min(48,travel*.35f);
        if(margin<=0)return 0;
        return 37*(SceneMath.clamp(1-position/margin,0,1)
                -SceneMath.clamp(1-(travel-position)/margin,0,1));
    }
}
