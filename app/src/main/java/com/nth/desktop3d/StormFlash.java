package com.nth.desktop3d;

/** The cloud renderer and reflected light use the same event even on different frame clocks. */
final class StormFlash {
    private static final int SESSION_SEED = new java.util.Random().nextInt();
    static final float WINDOW = 11f;

    static int key(float seconds) {
        int bits = (int)(seconds / WINDOW) + SESSION_SEED;
        bits = (bits ^ (bits >>> 16)) * 0x7feb352d;
        bits = (bits ^ (bits >>> 15)) * 0x846ca68b;
        return bits ^ (bits >>> 16);
    }

    private static float random(int key, int salt) {
        int bits = key * 0x9e3779b9 + salt * 0x85ebca6b;
        bits = (bits ^ (bits >>> 16)) * 0x7feb352d;
        return ((bits ^ (bits >>> 15)) & 65535) / 65535f;
    }

    // UV coordinates run from bottom left to top right, as in the scene shader.
    static void route(int key, float[] endpoints) {
        boolean cross = (key & 3) >= 2;
        float ax = cross ? .04f+.16f*random(key,1) : .18f+.64f*random(key,1);
        float ay = cross ? .23f+.51f*random(key,2) : .63f+.27f*random(key,2);
        float bx = cross ? .80f+.16f*random(key,3) : .12f+.76f*random(key,3);
        float by = cross ? Math.max(.09f, Math.min(.92f, ay+.49f*(random(key,4)-.5f))) : .07f+.22f*random(key,4);
        boolean reverse = (key & 3) == 1 || (cross && random(key,5) > .5f);
        endpoints[0]=reverse?bx:ax; endpoints[1]=reverse?by:ay;
        endpoints[2]=reverse?ax:bx; endpoints[3]=reverse?ay:by;
    }

    // Direction toward the nearest luminous channel, and distance falloff in short-side units.
    static void reflection(float[] route, float travel, float x, float y, float aspectX, float aspectY, float[] result) {
        float dx=(route[2]-route[0])*aspectX, dy=(route[3]-route[1])*aspectY;
        float px=(x-route[0])*aspectX, py=(y-route[1])*aspectY;
        float u=Math.max(0, Math.min(travel,(px*dx+py*dy)/Math.max(.0001f,dx*dx+dy*dy)));
        float rx=u*dx-px, ry=u*dy-py;
        result[0]=rx; result[1]=-ry;
        result[2]=1f/(1f+6f*(rx*rx+ry*ry));
    }

    static float onset(int key) {
        return 2f + 6.5f * ((key >>> 12) & 1023) / 1023f;
    }

    static float age(float seconds, int key) {
        return seconds % WINDOW - onset(key);
    }

    static float leader(float age) {
        return Math.max(0, Math.min(1, age / .105f));
    }

    private static float pulse(float age, float decay) {
        if (age < 0 || age > 1.4f) return 0;
        return Math.min(1, age / .025f) * (float)Math.exp(-decay * Math.max(0, age - .025f));
    }

    private static float echoAge(float age, int key) {
        return age - .24f - ((key >>> 26) & 7) * .018f;
    }

    static float channel(float age, int key) {
        if (age < 0 || age > 1.4f || (key & 3) == 3) return 0;
        float first = .34f * leader(age) * (1 - leader(age)) + pulse(age - .083f, 10f);
        float echo = (key & 16) == 0 ? 0 : .52f * pulse(echoAge(age,key), 13f);
        return Math.min(1, first + echo);
    }

    static float glow(float age, int key) {
        if (age < -.55f || age > 1.4f) return 0;
        // The cloud bank lights up ahead of the return stroke, even for a buried discharge.
        float sheet = Math.max(0f, ((float)Math.exp(-5.5f * Math.abs(age - .10f)) - .03f) / .97f);
        float light = .10f * pulse(age, 4f) + .86f * pulse(age - .072f, 4.6f);
        if ((key & 16) != 0) light += .25f * pulse(echoAge(age,key), 5f);
        return Math.min(1, Math.max(sheet,light));
    }

    private StormFlash() {}
}
