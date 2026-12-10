package com.nth.desktop3d;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.nio.FloatBuffer;

/** Emit the launcher's actual web geometry for the offscreen GLES scene check. */
public final class DewWebSnapshot {
    private static void write(DataOutputStream out,FloatBuffer data) throws Exception {
        out.writeInt(data.position());
        for(int i=0;i<data.position();i++)out.writeFloat(data.get(i));
    }
    public static void main(String[] args) throws Exception {
        DewWebGeometry geometry=new DewWebGeometry(Integer.parseInt(args[0]),Integer.parseInt(args[1]));
        DewWeb web=geometry.web;
        int frames=Math.round(60*Float.parseFloat(args[2]));
        int tapFrame=frames-Math.round(60*Float.parseFloat(args[5]));
        for(int i=0;i<frames;i++){
            if(i==tapFrame)web.shake(.5f,.39f,Float.parseFloat(args[3]),Float.parseFloat(args[4]));
            web.step(1f/60,1f/60);
        }
        geometry.update();
        DataOutputStream out=new DataOutputStream(new BufferedOutputStream(System.out));
        for(float v:new float[]{web.width,web.height,web.time(),web.impactX(),web.impactY(),Math.min(web.impactAge(),5),
                web.x,web.y,web.heading,web.walkPhase,web.walking})out.writeFloat(v);
        write(out,geometry.threads);write(out,geometry.beads);write(out,geometry.body);write(out,geometry.mist);write(out,geometry.distantMist);
        out.flush();
    }
}
