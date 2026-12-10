package com.nth.desktop3d;

import java.io.DataOutputStream;
import java.io.IOException;

/** Supplies the desktop GLES check with the exact water state used by Android. */
public final class RainSnapshot {
    static void write(GlassRain rain, DataOutputStream out) throws IOException {
        RainPane pane=rain.pane;
        out.writeInt(pane.columns); out.writeInt(pane.rows);
        out.writeInt(pane.filmWidth); out.writeInt(pane.filmHeight);
        out.writeInt(rain.drops.length/3);
        for (float value:rain.drops) out.writeFloat(value);
        out.write(pane.beads); out.write(pane.film);
    }

    public static void main(String[] args) throws Exception {
        int w=Integer.parseInt(args[0]), h=Integer.parseInt(args[1]);
        float ax=w/(float)Math.min(w,h), ay=h/(float)Math.min(w,h);
        int steps=Math.round(Float.parseFloat(args[2])*60);
        float tx=Float.parseFloat(args[3]),ty=Float.parseFloat(args[4]);
        GlassRain rain=new GlassRain();
        rain.step(0,tx,ty,ax,ay);
        int tapStep=args.length>5?steps-Math.round(Float.parseFloat(args[5])*60):-1;
        for (int i=0;i<=steps;i++) {
            if(i==tapStep)rain.tap(.5f,.39f,tx,ty,ax,ay);
            if(i<steps)rain.step(1f/60,tx,ty,ax,ay);
        }
        write(rain,new DataOutputStream(System.out));
    }
}
