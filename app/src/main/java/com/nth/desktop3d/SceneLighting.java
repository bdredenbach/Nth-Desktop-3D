package com.nth.desktop3d;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import java.util.*;

/** One foreground light clock, bounded reflection maps and weak drawable observers per launcher. */
final class SceneLighting {
    private final Context context;
    private final WeakHashMap<Drawable,Boolean> drawables=new WeakHashMap<>();
    private final WeakHashMap<View,Boolean> views=new WeakHashMap<>();
    private final Map<Integer,int[]> environments=new HashMap<>();
    private int[] canopyMask;
    private LayeredScene.Document custom;
    private int reflectionMode=-1;
    private float waterLight;
    private int reflectionTick;
    private int[] mixed;private int mixedKey=Integer.MIN_VALUE;
    private int mode=-1,strength=VisualDefaults.LIGHT_STRENGTH;private boolean enabled,moving,steady;private long lastFrame;
    private float seconds,tiltX,tiltY,tiltGain;
    private final float[] stormRoute=new float[4];
    private final int[] sceneOrigin=new int[2];
    private SceneLight.Frame frame=SceneLight.frame(-1,false,0,false,true,0,0,0);
    SceneLighting(Context context){this.context=context;}
    static SceneLighting from(Context context){
        Context current=context;while(current instanceof ContextWrapper){if(current instanceof MainActivity){SceneLighting shared=((MainActivity)current).sceneLighting();if(shared!=null)return shared;}Context base=((ContextWrapper)current).getBaseContext();if(base==current)break;current=base;}
        return new SceneLighting(context); // Standalone snapshots use the neutral legacy material.
    }
    void configure(LauncherStore store,CrystalPreferences crystal,boolean reducedMotion){
        configure(store,crystal,reducedMotion,null);
    }
    void configure(LauncherStore store,CrystalPreferences crystal,boolean reducedMotion,LayeredScene.Document document){
        int source=store.preferences.getInt("wallpaper_source",0);mode=source==0||source==1&&!WallpaperStore.file(context).exists()?store.mode:-1;
        custom=source==3?document:null;
        SceneLibrary.Entry base=custom!=null&&custom.liveBase?SceneLibrary.get(custom.base):null;
        reflectionMode=base!=null&&base.background()?base.mode:mode;
        waterLight=SceneMath.clamp(store.preferences.getInt("aquatic_light",75)/100f,0,1);
        enabled=store.preferences.getBoolean("scene_lighting",true);strength=store.preferences.getInt("scene_light_strength",VisualDefaults.LIGHT_STRENGTH);
        steady=reducedMotion;
        tiltGain=store.strength*(crystal.depth()/100f)*2f*(crystal.motion()/35f);
        moving=store.ambient&&crystal.dynamicLighting()&&!steady;
        if(steady||!store.tilt||!crystal.parallax()||!crystal.dynamicLighting()){tiltX=0;tiltY=0;}
        update(true,false);
    }
    void tick(float seconds,float x,float y,boolean allowTilt){
        long now=android.os.SystemClock.uptimeMillis();if(now-lastFrame<33)return;lastFrame=now;
        float nextX=allowTilt&&!steady?x:0,nextY=allowTilt&&!steady?y:0;
        boolean tiltChanged=Math.round(tiltX*256)!=Math.round(nextX*256)||Math.round(tiltY*256)!=Math.round(nextY*256);
        this.seconds=seconds;tiltX=nextX;tiltY=nextY;
        update(false,tiltChanged);
    }
    private void update(boolean force,boolean tiltChanged){
        SceneLight.Frame next=SceneLight.frame(mode,enabled,strength,moving,steady,seconds,tiltX,tiltY);
        boolean frameChanged=force||!next.same(frame);
        // The light crossing an individual tile can change while the global palette is steady.
        int tick=(int)(seconds*15);
        boolean authored=custom!=null&&custom.lightIntensity>0;
        boolean refreshIcons=enabled&&strength>0&&((moving&&reflectionMode>=0&&tick!=reflectionTick)
                ||(custom!=null&&(authored||reflectionMode>=0)&&tiltChanged));
        reflectionTick=tick;
        if(!frameChanged&&!refreshIcons)return;
        frame=next;
        for(Drawable d:new ArrayList<>(drawables.keySet()))if(d!=null&&(frameChanged||d instanceof IconShellDrawable)){Drawable.Callback target=d.getCallback();for(int depth=0;target instanceof Drawable&&depth<8;depth++)target=((Drawable)target).getCallback();if(target!=null&&(!(target instanceof View)||((View)target).isShown()))d.invalidateSelf();}
        if(frameChanged)for(View v:new ArrayList<>(views.keySet()))if(v!=null&&v.isShown())v.invalidate();
    }
    SceneLight.Frame frame(){return frame;}
    void watch(View view){views.put(view,true);}
    void watch(Drawable drawable){drawables.put(drawable,true);}
    boolean iconReflection(View tile,int[] location,IconReflection light){
        if(!enabled||strength<=0||(reflectionMode<0&&(custom==null||custom.lightIntensity<=0)))return false;
        float u=.5f,v=.5f,aspect=1;
        if(tile!=null){
            View scene=tile.getRootView().findViewById(android.R.id.content);
            if(scene==null)scene=tile.getRootView();
            int w=scene.getWidth(),h=scene.getHeight();
            if(w>0&&h>0){
                scene.getLocationInWindow(sceneOrigin);
                tile.getLocationInWindow(location);
                u=(location[0]-sceneOrigin[0]+tile.getWidth()*.5f)/w;
                v=(location[1]-sceneOrigin[1]+tile.getHeight()*.5f)/h;
                aspect=w/(float)h;
            }
        }
        int[] material=null;
        if(reflectionMode==SceneCatalog.CANOPY)material=canopyMask();
        else if(reflectionMode==9||reflectionMode==5)material=map(reflectionMode);
        float tx=SceneMath.clamp(tiltX*tiltGain,-1.5f,1.5f),ty=SceneMath.clamp(tiltY*tiltGain,-1.5f,1.5f);
        light.sample(reflectionMode,u,v,aspect,moving?seconds:0,tx,ty,waterLight,material);
        if(custom!=null&&custom.lightIntensity>0){
            float mix=custom.lightIntensity;
            double angle=Math.toRadians(custom.lightAngle);
            // Scene creator lights the end opposite the gradient's travel direction.
            light.dx=light.dx*(1-mix)-(float)Math.cos(angle)*mix;
            light.dy=light.dy*(1-mix)-(float)Math.sin(angle)*mix;
            light.color=SceneLight.blend(light.color,custom.lightColor,mix);
            light.energy=light.energy*(1-mix)+.8f*mix;
        }
        light.dx+=tx*.11f;light.dy-=ty*.09f;
        light.energy*=SceneMath.clamp(strength/100f,0,1);
        return light.energy>0;
    }
    private int[] canopyMask(){
        if(canopyMask==null){
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inScaled=false;opts.inSampleSize=8;
            Bitmap tree=BitmapFactory.decodeResource(context.getResources(),R.drawable.canopy_tree,opts);
            Bitmap mask=Bitmap.createScaledBitmap(tree,128,128,true);
            canopyMask=new int[128*128];mask.getPixels(canopyMask,0,128,0,0,128,128);
            if(tree!=mask)tree.recycle();
            mask.recycle();
        }
        return canopyMask;
    }
    void stormReflection(View view, int[] location, float[] result) {
        View scene=view.getRootView().findViewById(android.R.id.content);
        if(scene==null)scene=view.getRootView();
        float w=scene.getWidth(),h=scene.getHeight(),unit=Math.min(w,h);
        if(unit<=0){result[2]=0;return;}
        scene.getLocationInWindow(sceneOrigin);
        view.getLocationInWindow(location);
        float x=(location[0]-sceneOrigin[0]+view.getWidth()*.5f)/w;
        float y=1f-(location[1]-sceneOrigin[1]+view.getHeight()*.5f)/h;
        x-=.017f*SceneMath.clamp(tiltX*tiltGain,-1.5f,1.5f)*unit/w;
        y-=.017f*SceneMath.clamp(tiltY*tiltGain,-1.5f,1.5f)*unit/h;
        int key=StormFlash.key(seconds);
        StormFlash.route(key,stormRoute);
        StormFlash.reflection(stormRoute,StormFlash.leader(StormFlash.age(seconds,key)),x,y,w/unit,h/unit,result);
    }
    int environmentKey(){return frame.signature();}
    int[] environment(){
        int key=environmentKey();if(key==mixedKey&&mixed!=null)return mixed;
        int[] legacy=map(-1);if(!frame.active()){mixed=legacy;mixedKey=key;return mixed;}
        int[] scene=map(frame.mode);mixed=new int[128*128];for(int i=0;i<mixed.length;i++)mixed[i]=SceneLight.blend(legacy[i],scene[i],frame.amount);
        mixedKey=key;return mixed;
    }
    private int[] map(int mode){
        int[] cached=environments.get(mode);if(cached!=null)return cached;
        int resource=mode>=SceneCatalog.RAIN?SceneCatalog.PREVIEWS[mode]:mode==0?R.drawable.spatial_environment:mode==1?R.drawable.gravity_chamber:mode==2?R.drawable.scene_holographic:mode==3?R.drawable.pond_bed:mode==5||mode==10?R.drawable.celestial_sky:mode==6?R.drawable.reef_water:mode==7?R.drawable.focus_city:mode==8?R.drawable.ice_material:mode==9?R.drawable.lava_material:R.drawable.glass_sky;
        BitmapFactory.Options options=new BitmapFactory.Options();options.inScaled=false;options.inSampleSize=8;
        Bitmap image=BitmapFactory.decodeResource(context.getResources(),resource,options);if(image==null)throw new IllegalStateException("Missing scene-light environment");
        try{
            int w=image.getWidth(),h=image.getHeight();int[] source=new int[w*h];image.getPixels(source,0,w,0,0,w,h);cached=new int[128*128];
            for(int y=0;y<128;y++)for(int x=0;x<128;x++){
                float u=x/127f,v=y/127f;if(mode==5)v=.502f+v*.496f;else if(mode==10)v=.002f+v*.496f;else if(mode==7)u*=.5f;
                cached[y*128+x]=source[Math.min(h-1,Math.round(v*(h-1)))*w+Math.min(w-1,Math.round(u*(w-1)))];
            }
        }finally{image.recycle();}
        environments.put(mode,cached);return cached;
    }
    /** A cached gradient, transformed by the shared scene clock rather than rebuilt each frame. */
    static final class Cover {
        final SceneLighting lighting;private final Paint paint=new Paint(3);private final Matrix matrix=new Matrix();
        private Shader shader;private float left,top,width,height;private int primary,secondary;
        Cover(Context context,Drawable target){lighting=SceneLighting.from(context);lighting.watch(target);}
        void draw(Canvas canvas,RectF bounds,int alpha,float scale){
            SceneLight.Frame f=lighting.frame();if(!f.active()||bounds.isEmpty())return;
            if(shader==null||left!=bounds.left||top!=bounds.top||width!=bounds.width()||height!=bounds.height()||primary!=f.primary||secondary!=f.secondary){
                left=bounds.left;top=bounds.top;width=bounds.width();height=bounds.height();primary=f.primary;secondary=f.secondary;
                shader=new LinearGradient(left-width*.35f,top-height*.15f,left+width*1.1f,top+height*.9f,new int[]{primary&0xFFFFFF,(0x78<<24)|(primary&0xFFFFFF),(0x36<<24)|(secondary&0xFFFFFF),secondary&0xFFFFFF},new float[]{0,.35f,.65f,1},Shader.TileMode.CLAMP);
            }
            matrix.setTranslate(f.x*width,f.y*height);shader.setLocalMatrix(matrix);paint.setShader(shader);paint.setAlpha(Math.round(Math.max(0,Math.min(255,alpha))*Math.min(1,f.amount*f.pulse*scale)));canvas.drawRect(bounds,paint);
        }
    }
}
