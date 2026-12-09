package com.nth.desktop3d;

import java.io.DataOutputStream;
import java.io.IOException;

/** Keep the desktop GLES check's leaf poses and hit testing identical to the launcher. */
public final class CanopySnapshot {
    static void write(CanopyLeaves leaves,DataOutputStream out) throws IOException {
        for(float value:leaves.pose)out.writeFloat(value);
        for(float value:leaves.surface)out.writeFloat(value);
    }

    public static void main(String[] args) throws Exception {
        int w=Integer.parseInt(args[0]),h=Integer.parseInt(args[1]);
        int frames=Math.round(60*Float.parseFloat(args[2]));
        float x=Float.parseFloat(args[3]),y=Float.parseFloat(args[4]);
        CanopyLeaves leaves=new CanopyLeaves();
        leaves.frame(0,w,h,x,y);
        for(int f=0;f<frames;f++){
            if(args.length>5 && f==60 && !leaves.lift(leaves.pose[12],leaves.pose[13]))
                throw new AssertionError("Target leaf missed");
            leaves.frame(1f/60,w,h,x,y);
        }
        write(leaves,new DataOutputStream(System.out));
    }
}
