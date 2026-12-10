package com.nth.desktop3d;

/** Stable scene order: append new modes so saved desktops keep their environment. */
final class SceneCatalog {
    static final int RAIN = 11, DEW_WEB = 12, CANOPY = 13, MOVEMENT = 14, STORM = 15, FIREFLIES = 16, DUNES = 17, OIL = 18, WILDFLOWERS = 19;
    static final int[] BACKDROPS = {
        R.drawable.nature_forest, R.drawable.nature_garden, R.drawable.nature_canopy, R.drawable.nature_plate,
        R.drawable.nature_storm, R.drawable.nature_meadow, R.drawable.nature_dunes, R.drawable.nature_oil, R.drawable.nature_wildflowers
    };
    static final int[] PREVIEWS={R.drawable.scene_spatial,R.drawable.scene_gravity,R.drawable.scene_holographic,R.drawable.scene_pond,R.drawable.scene_atrium,R.drawable.scene_aurora,R.drawable.scene_reef,R.drawable.scene_focus,R.drawable.scene_ice,R.drawable.scene_lava,R.drawable.scene_asteroids,
            R.drawable.scene_rain, R.drawable.scene_web, R.drawable.scene_canopy, R.drawable.scene_movement, R.drawable.scene_storm, R.drawable.scene_fireflies, R.drawable.scene_dune, R.drawable.scene_oil, R.drawable.scene_wildflowers};
    static final String[] DESCRIPTIONS={"Sunset waves wash over pebbles beside a lakeside wildlife trail.","Toss shortcuts against the glass walls or each other. Hard hits leave cracks. The third breaks the shell into floating pieces.","A sunlit planet turning against distant stars.","Koi, floating leaves, and touch ripples.","Layered architectural glass. Sky reflections in motion.","Moving northern lights above moonlit alpine peaks.","Luminous jellyfish drifting through deep blue water.","Photographic glasses. A clearer city through moving lenses.","Translucent ice floes drifting on cold blue water.","Molten currents through deeply textured basalt.","Cratered asteroids drifting at different depths among stars.",
            "Drizzle falls beyond the candlelit window. Beads cling to the glass until enough mist gathers for them to slide. Tilt to steer the drops.",
            "Fine drizzle falls through an elm canopy. Tap the web to shake off dew and watch new beads gather on its threads.",
            "Sunlight filters past a foreground maple. Tap a drifting autumn leaf to send it floating upward.",
            "A mechanical watch shows local time. Its stitched leather strap changes color every quarter hour. Tilt to catch the light on the balance wheel and polished steel.",
            "A dark cloud rolls overhead with the shelf as distant thunderheads drift left. Tilting reveals their depth. Flashes and forked bolts light the low fog above the ridge.",
            "Fireflies blink over a cypress bayou at dusk. Tilt past the reeds to find a treefrog, or tap near the fireflies to scatter them.",
            "Tilt to steer the glowing sand plumes and catch light on the ripples. Beyond the grass, a bird soars past the buttes as golden hour slowly turns blue.",
            "Small oil patches break free, drift with the current and rejoin the slick. Tilt to catch their changing colors. Tap open water to send a ripple through the slick and the reflected branches.",
            "Honeybees and butterflies visit sunlit wildflowers. Tilt through the beds as a breeze bends the stems. Occasionally an insect settles on the glass."};
    static void drawPreview(android.graphics.drawable.Drawable image,android.graphics.Canvas canvas,float left,float top,float width,float height){
        float iw=Math.max(1,image.getIntrinsicWidth()),ih=Math.max(1,image.getIntrinsicHeight()),scale=Math.max(width/iw,height/ih);
        int x=Math.round(left+(width-iw*scale)/2),y=Math.round(top+(height-ih*scale)/2);
        image.setBounds(x,y,Math.round(x+iw*scale),Math.round(y+ih*scale));image.draw(canvas);
    }
    private SceneCatalog(){}
}
