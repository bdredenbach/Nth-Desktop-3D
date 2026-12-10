package com.nth.desktop3d;

import android.opengl.GLES20;
import static com.nth.desktop3d.DewWebGeometry.STRIDE;
import java.nio.FloatBuffer;

/** Silk, refractive beads, an orb-weaver and airborne mist are batched by depth. */
final class DewWebRenderer {
    private final int program,geometry,edge,layer,size,tilt,pixels,clock,impact,spider,stride;
    private final int[] silkBuffer=new int[1];
    private DewWebGeometry mesh;
    private DewWeb web;
    private int width,height;

    DewWebRenderer(String vs,String fs){
        program=SceneSurface.link(vs,fs);
        GLES20.glGenBuffers(1,silkBuffer,0);
        geometry=GLES20.glGetAttribLocation(program,"geometry");edge=GLES20.glGetAttribLocation(program,"edge");
        layer=uniform("layer");size=uniform("size");tilt=uniform("tilt");pixels=uniform("pixels");
        clock=uniform("clock");impact=uniform("impact");spider=uniform("spider");stride=uniform("stride");
        GLES20.glUseProgram(program);
        GLES20.glUniform1i(uniform("garden"),3);GLES20.glUniform1i(uniform("animal"),6);
        GLES20.glUniform1i(uniform("elm"),4);
    }
    private int uniform(String name){return GLES20.glGetUniformLocation(program,name);}
    void prepare(int w,int h){
        if(w==width && h==height)return;
        width=w;height=h;mesh=new DewWebGeometry(w,h);web=mesh.web;
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,silkBuffer[0]);
        mesh.threads.rewind();
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER,mesh.threads.capacity()*4,mesh.threads,GLES20.GL_STATIC_DRAW);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,0);
    }
    void tap(float u,float v,float tx,float ty){if(web!=null)web.shake(u,v,tx,ty);}
    private void batch(int pass,int primitive,FloatBuffer data){
        GLES20.glUniform1i(layer,pass);
        int vertices=data.position()/STRIDE;
        data.position(0);GLES20.glVertexAttribPointer(geometry,4,GLES20.GL_FLOAT,false,STRIDE*4,data);
        data.position(4);GLES20.glVertexAttribPointer(edge,1,GLES20.GL_FLOAT,false,STRIDE*4,data);
        GLES20.glDrawArrays(primitive,0,vertices);data.position(vertices*STRIDE);
    }
    float advance(float dt,float touchDt){
        web.step(dt,touchDt);
        return web.time();
    }
    void draw(float tx,float ty){
        GLES20.glUseProgram(program);
        GLES20.glUniform2f(size,web.width,web.height);GLES20.glUniform2f(tilt,tx,ty);
        GLES20.glUniform1f(pixels,Math.min(width,height));GLES20.glUniform1f(clock,web.time());
        GLES20.glUniform3f(impact,web.impactX(),web.impactY(),Math.min(web.impactAge(),5));
        GLES20.glUniform3f(spider,web.x,web.y,web.heading);GLES20.glUniform2f(stride,web.walkPhase,web.walking);
        GLES20.glEnable(GLES20.GL_BLEND);GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glEnableVertexAttribArray(geometry);GLES20.glEnableVertexAttribArray(edge);
        batch(4,GLES20.GL_POINTS,mesh.distantMist);
        GLES20.glUniform1i(layer,0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,silkBuffer[0]);
        GLES20.glVertexAttribPointer(geometry,4,GLES20.GL_FLOAT,false,STRIDE*4,0);
        GLES20.glVertexAttribPointer(edge,1,GLES20.GL_FLOAT,false,STRIDE*4,16);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,mesh.threads.capacity()/STRIDE);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,0);
        mesh.update();
        batch(1,GLES20.GL_POINTS,mesh.beads);
        batch(2,GLES20.GL_TRIANGLE_STRIP,mesh.body);
        batch(3,GLES20.GL_POINTS,mesh.mist);
        GLES20.glDisableVertexAttribArray(geometry);GLES20.glDisableVertexAttribArray(edge);
        GLES20.glDisable(GLES20.GL_BLEND);
    }
}
