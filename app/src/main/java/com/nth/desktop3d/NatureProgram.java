package com.nth.desktop3d;

import android.opengl.GLES20;
import java.nio.FloatBuffer;

/** Locations belong to a single linked variant and EGL context. */
final class NatureProgram {
    private final int program, position, resolution, tilt, clock, touchAge, touchPoint, drops, leafPose, leafSurface;

    private final int oilTouches, duneDusk, dialTime, stormEvent, stormRoute;
    private final float[] endpoints=new float[4];
    private long lastWallSecond = -1;
    private int secondsOnDial;

    NatureProgram(int mode, String source) {
        program = SceneSurface.link(SceneSurface.QUAD_VERTEX, "#define SCENE " + mode + "\n" + source);
        position = GLES20.glGetAttribLocation(program, "position");
        resolution = uniform("resolution");
        tilt = uniform("tilt");
        clock = uniform("t");
        oilTouches = uniform("oilTouches[0]");
        duneDusk = uniform("duneDusk");
        dialTime = uniform("dialTime");
        stormEvent = uniform("stormEvent");
        stormRoute = uniform("stormRoute");
        touchAge = uniform("touchAge");
        touchPoint = uniform("touchPoint");
        drops = uniform("drops[0]");
        leafPose = uniform("leafPose[0]");
        leafSurface = uniform("leafSurface[0]");
        GLES20.glUseProgram(program);
        GLES20.glUniform1i(uniform("backdrop"), 3);
        GLES20.glUniform1i(uniform("wildlife"), 4);
        if (mode == SceneCatalog.WILDFLOWERS) {
            GLES20.glUniform1i(uniform("sprigs"), 4);
            GLES20.glUniform1i(uniform("portraitField"), 5);
            GLES20.glUniform1i(uniform("pollinators"), 6);
            GLES20.glUniform1i(uniform("grasses"), 7);
        }
        if (mode == SceneCatalog.OIL) GLES20.glUniform1i(uniform("oilThickness"), 4);
        if (mode == SceneCatalog.DUNES) {
            GLES20.glUniform1i(uniform("duneCrests"), 4);
            GLES20.glUniform1i(uniform("dryGrass"), 5);
            GLES20.glUniform1i(uniform("farDesert"), 6);
            GLES20.glUniform1i(uniform("darkling"), 7);
        }
        if (mode == SceneCatalog.FIREFLIES) {
            GLES20.glUniform1i(uniform("marshReeds"), 6);
            GLES20.glUniform1i(uniform("frogPerch"), 7);
        }
        if (mode == SceneCatalog.STORM) {
            GLES20.glUniform1i(uniform("stormFog"), 4);
            GLES20.glUniform1i(uniform("stormSky"), 6);
            GLES20.glUniform1i(uniform("stormOverhang"), 7);
        }
        if (mode == SceneCatalog.MOVEMENT) GLES20.glUniform1i(uniform("leatherMap"), 6);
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

    static int secondsOnDial(long epochSecond, java.time.ZoneId zone) {
        return java.time.Instant.ofEpochSecond(epochSecond).atZone(zone).toLocalTime().toSecondOfDay() % 43200;
    }

    private int uniform(String name) {
        return GLES20.glGetUniformLocation(program, name);
    }

    void draw(FloatBuffer quad, int w, int h, float x, float y, float seconds,
              float tapX, float tapY, float age, GlassRain rain, CanopyLeaves leaves, float[] oilTaps) {
        GLES20.glUseProgram(program);
        GLES20.glUniform2f(resolution, w, h);
        GLES20.glUniform2f(tilt, x, y);
        if (oilTouches >= 0) GLES20.glUniform3fv(oilTouches, 4, oilTaps, 0);
        if (duneDusk >= 0) {
            // Five minutes from golden hour to blue hour. Reduced motion holds the opening light.
            double phase = (seconds % 600.0) * (2.0 * Math.PI / 600.0);
            GLES20.glUniform1f(duneDusk, (float) (.5 - .5 * Math.cos(phase)));
        }
        if (stormEvent >= 0) {
            int key = StormFlash.key(seconds);
            float flashAge = StormFlash.age(seconds, key);
            StormFlash.route(key, endpoints);
            GLES20.glUniform4fv(stormRoute, 1, endpoints, 0);
            GLES20.glUniform4f(stormEvent, key & 4095, StormFlash.leader(flashAge),
                    StormFlash.channel(flashAge, key), StormFlash.glow(flashAge, key));
        }
        if (dialTime >= 0) {
            long now = System.currentTimeMillis();
            long second = Math.floorDiv(now, 1000L);
            if (second != lastWallSecond) {
                secondsOnDial = secondsOnDial(second, java.time.ZoneId.systemDefault());
                lastWallSecond = second;
            }
            GLES20.glUniform1f(dialTime, secondsOnDial + Math.min(.996f, Math.floorMod(now, 1000L) * .001f));
            // All wheels complete whole turns in this interval. Keep subsecond precision on the GPU.
            if (seconds > 0) seconds = Math.floorMod(now, 2925000L) / 1000f;
        }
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
