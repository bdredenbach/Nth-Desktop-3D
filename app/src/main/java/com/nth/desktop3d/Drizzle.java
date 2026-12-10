package com.nth.desktop3d;

/** Local rate at which the passing mist deposits water on silk or a pane. */
final class Drizzle {
    private Drizzle(){}
    static float moistureRate(float x,float y,float time,float radius){
        float bank=.5f+.5f*(float)Math.sin(4.1f*x+5.0f*y-.42f*time+.65f*Math.sin(y*4));
        return (.035f+.058f*bank)/(1+95*radius);
    }
    static float beadFraction(float moisture){return Math.max(0,(moisture-.12f)/.88f);}
}
