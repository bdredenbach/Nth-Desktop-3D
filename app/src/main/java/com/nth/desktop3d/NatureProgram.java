package com.nth.desktop3d;

import android.opengl.GLES20;
import java.nio.FloatBuffer;

/** Locations belong to a single linked variant and EGL context. */
final class NatureProgram {
    private final int program, position, resolution, tilt, clock, touchAge, touchPoint, drops, leafPose, leafSurface;

    NatureProgram(int mode, String source) {
        program = SceneSurface.link(SceneSurface.QUAD_VERTEX, "#define SCENE " + mode + "\n" + source);
        position = GLES20.glGetAttribLocation(program, "position");
        resolution = uniform("resolution");
        tilt = uniform("tilt");
        clock = uniform("t");
        touchAge = uniform("touchAge");
        touchPoint = uniform("touchPoint");
        drops = uniform("drops[0]");
        leafPose = uniform("leafPose[0]");
        leafSurface = uniform("leafSurface[0]");
        GLES20.glUseProgram(program);
        GLES20.glUniform1i(uniform("backdrop"), 3);
        GLES20.glUniform1i(uniform("wildlife"), 4);
        if (mode == SceneCatalog.CANOPY) {
            GLES20.glUniform1i(uniform("fern"), 5);
            GLES20.glUniform1i(uniform("mapleTree"), 6);
            GLES20.glUniform1i(uniform("mapleLeaves"), 7);
        }
        if (mode == SceneCatalog.RAIN) {
            GLES20.glUniform1i(uniform("sill"), 4);
            GLES20.glUniform1i(uniform("beadMap"), 6);
            GLES20.glUniform1i(uniform("waterFilm"), 7);
        }
    }

    private int uniform(String name) {
        return GLES20.glGetUniformLocation(program, name);
    }

    void draw(FloatBuffer quad, int w, int h, float x, float y, float seconds,
              float tapX, float tapY, float age, GlassRain rain, CanopyLeaves leaves) {
        GLES20.glUseProgram(program);
        GLES20.glUniform2f(resolution, w, h);
        GLES20.glUniform2f(tilt, x, y);
        GLES20.glUniform1f(clock, seconds);
        GLES20.glUniform2f(touchPoint, tapX, tapY);
        GLES20.glUniform1f(touchAge, age);
        if (leafPose >= 0) {
            GLES20.glUniform4fv(leafPose, CanopyLeaves.COUNT, leaves.pose, 0);
            GLES20.glUniform2fv(leafSurface, CanopyLeaves.COUNT, leaves.surface, 0);
        }
        if (drops >= 0) GLES20.glUniform3fv(drops, GlassRain.COUNT, rain.drops, 0);
        quad.position(0);
        GLES20.glEnableVertexAttribArray(position);
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(position);
    }
}
