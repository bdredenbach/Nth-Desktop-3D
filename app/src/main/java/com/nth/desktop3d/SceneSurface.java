package com.nth.desktop3d;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.SystemClock;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** GPU scenery for the launcher. Native controls retain their accessibility. */
public final class SceneSurface extends GLSurfaceView implements GLSurfaceView.Renderer {
    static final String QUAD_VERTEX = "attribute vec2 position;void main(){gl_Position=vec4(position,0,1);}";
    private final String fragment, natureFragment;
    private final NatureProgram[] naturePrograms = new NatureProgram[SceneCatalog.BACKDROPS.length];
    private final RainTextures rainTextures = new RainTextures();
    private final GlassRain rain = new GlassRain();
    private final CanopyLeaves leaves = new CanopyLeaves();
    private float lastNatureTime, spatialTime, lastSpatialFrame;
    private DewWebRenderer dew;
    private int dewTouchIndex, oilFirstTouch;
    private final float[] oilTaps = new float[12];
    private final long start = SystemClock.uptimeMillis();
    private final FloatBuffer quad = buffer(new float[]{-1,-1,1,-1,-1,1,1,1});
    private final int[] scenePrograms = new int[SceneCatalog.RAIN];
    private int activeBaseMode=-1, program, width, height;
    private final float[] touchData = {0,0,-100, 0,0,-100, 0,0,-100, 0,0,-100};
    private int touchIndex;
    private volatile int sceneMode, count = 5;
    private volatile float tiltX, tiltY, strength = .5f, speed = .6f, crystalDepth = .60f, crystalMotion = .35f, waterLight=.75f;
    private volatile boolean crystalParallax = true, crystalShadows = true;
    private volatile boolean ambient = true, reduced, ripple = true, shadows = true;
    private int aPosition, uResolution, uTilt, uTime, uMotion, uCount, uSpeed, uRipple, uShadow, uTouches, uWaterLight;
    private final int[] sceneTextures=new int[8];
    // GLES2 guarantees eight fragment samplers. Swap four unused materials on the GL
    // thread instead of requiring twelve samplers or retaining all decoded bitmaps.
    private static final int SPATIAL_BANK=2, GRAVITY_BANK=3;
    private int textureBank=-1;
    private static final int[] BANK_SLOTS={3,4,6,7};
    private static final int[][] BANK_IMAGES={
        {R.drawable.jellyfish,R.drawable.glass_sky,R.drawable.ice_material,R.drawable.lava_material},
        {R.drawable.optical_frame,R.drawable.alpine_foreground,R.drawable.celestial_material,R.drawable.celestial_sky},
        {R.drawable.spatial_foreground,R.drawable.spatial_environment,R.drawable.spatial_trail,R.drawable.spatial_wildlife}
    };
    public SceneSurface(Context context) {
        super(context);
        fragment = readShader(context, "scene.frag");
        natureFragment = readShader(context, "nature.frag");
        setEGLContextClientVersion(2); setEGLConfigChooser(8,8,8,0,16,0);
        setPreserveEGLContextOnPause(true); setRenderer(this); setRenderMode(RENDERMODE_WHEN_DIRTY);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private static String readShader(Context context, String name) {
        try (java.io.InputStream in = context.getAssets().open(name)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] bytes = new byte[4096];
            int read;
            while ((read = in.read(bytes)) != -1) out.write(bytes, 0, read);
            String source=new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            for (String file : new String[]{"spatial.glsl", "drizzle.glsl", "bayou.glsl", "dunes.glsl", "oil.glsl", "wildflowers.glsl"}) {
                String include = "#include \"" + file + "\"";
                if (source.contains(include)) source = source.replace(include,readShader(context,file));
            }
            return source;
        } catch (IOException e) {
            throw new IllegalStateException("Missing scene shader " + name, e);
        }
    }

    private static FloatBuffer buffer(float[] data) { FloatBuffer b=ByteBuffer.allocateDirect(data.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(data).position(0);return b; }
    public void configure(LauncherStore store, boolean reducedMotion) {configure(store,reducedMotion,store.mode);}
    void configure(LauncherStore store,boolean reducedMotion,int mode) {
        sceneMode=mode; count=store.fishCount; strength=store.strength; speed=store.fishSpeed;
        reduced=reducedMotion; ambient=store.ambient && !reduced;
        ripple=store.ripples && !reduced; shadows=store.shadows;
        waterLight=Math.max(0,Math.min(100,store.preferences.getInt("aquatic_light",75)))/100f;
    }
    int displayedMode(){return sceneMode;}
    boolean ambientMotion(){return ambient;}
    public void configureCrystal(CrystalPreferences prefs) {
        crystalDepth=prefs.depth()/100f; crystalMotion=prefs.motion()/100f;
        crystalParallax=prefs.parallax(); crystalShadows=prefs.shadows();
    }
    public void tilt(float x,float y) { tiltX=x;tiltY=y; }
    boolean liftCanopyLeaf(float x,float y) {
        return sceneMode==SceneCatalog.CANOPY && ambient && leaves.lift(x,1-y);
    }
    public float elapsedSeconds(){return (SystemClock.uptimeMillis()-start)/1000f;}
    public void ripple(float x,float y) { synchronized(touchData) { int i=(touchIndex++%4)*3;touchData[i]=x;touchData[i+1]=1-y;touchData[i+2]=(SystemClock.uptimeMillis()-start)/1000f; } requestRender(); }
    private static int shader(int type,String source) {
        int s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,source);GLES20.glCompileShader(s);
        int[] ok=new int[1];GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0) throw new IllegalStateException("Scene shader: "+GLES20.glGetShaderInfoLog(s));return s;
    }
    static int link(String vs,String fs) {
        int p=GLES20.glCreateProgram(),v=shader(GLES20.GL_VERTEX_SHADER,vs),f=shader(GLES20.GL_FRAGMENT_SHADER,fs);
        GLES20.glAttachShader(p,v);GLES20.glAttachShader(p,f);GLES20.glLinkProgram(p);
        int[] ok=new int[1];GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,ok,0);
        GLES20.glDeleteShader(v);GLES20.glDeleteShader(f);
        if(ok[0]==0) throw new IllegalStateException("Scene program: "+GLES20.glGetProgramInfoLog(p));return p;
    }
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config) {
        java.util.Arrays.fill(naturePrograms, null);
        dew=null;
        // Program handles are only valid for the current EGL context.
        java.util.Arrays.fill(scenePrograms,0);
        activeBaseMode=-1;
        int[] images={R.drawable.pond_bed,R.drawable.koi_fish,R.drawable.reef_water,0,0,R.drawable.focus_city,0,0};
        GLES20.glGenTextures(8,sceneTextures,0);
        textureBank=-1;
        for(int i=0;i<8;i++){
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0+i);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,sceneTextures[i]);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
            if(images[i]!=0)uploadTexture(i,images[i]);
            else GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D,0,GLES20.GL_RGBA,1,1,0,GLES20.GL_RGBA,GLES20.GL_UNSIGNED_BYTE,null);
        }
    }
    private void selectBaseProgram(int mode) {
        if (mode==activeBaseMode) return;
        if (scenePrograms[mode]==0) {
            scenePrograms[mode]=link(QUAD_VERTEX,"#define SCENE " + mode + "\n" + fragment);
        }
        activeBaseMode=mode;
        program=scenePrograms[mode];
        aPosition=GLES20.glGetAttribLocation(program,"position");
        uResolution=GLES20.glGetUniformLocation(program,"resolution");uTilt=GLES20.glGetUniformLocation(program,"tilt");uTime=GLES20.glGetUniformLocation(program,"clockTime");
        uMotion=GLES20.glGetUniformLocation(program,"motion");uCount=GLES20.glGetUniformLocation(program,"fishCount");
        uSpeed=GLES20.glGetUniformLocation(program,"fishSpeed");uRipple=GLES20.glGetUniformLocation(program,"rippleEnabled");uShadow=GLES20.glGetUniformLocation(program,"shadowEnabled");uTouches=GLES20.glGetUniformLocation(program,"touches");
        uWaterLight=GLES20.glGetUniformLocation(program,"waterLight");
        String[] names={"pondBed","koiFish","reefWater","jellyfish","glassSky","focusCity","iceMaterial","lavaMaterial"};
        GLES20.glUseProgram(program);
        for(int i=0;i<names.length;i++) GLES20.glUniform1i(GLES20.glGetUniformLocation(program,names[i]),i);
    }
    private void uploadTexture(int unit,int resource) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0+unit);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,sceneTextures[unit]);
        boolean mipmap=resource==R.drawable.spatial_trail || resource==R.drawable.spatial_wildlife
                || resource==R.drawable.wildflower_sprigs || resource==R.drawable.wildflower_insects;
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inScaled=false;
        options.inPremultiplied=mipmap;
        options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap image=BitmapFactory.decodeResource(getResources(),resource,options);
        if(image==null)throw new IllegalStateException("Missing scene texture");
        try {
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,image,0);
            if(mipmap) GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,
                    mipmap?GLES20.GL_LINEAR_MIPMAP_LINEAR:GLES20.GL_LINEAR);
        } finally {image.recycle();}
    }
    private void selectTextureBank(int mode) {
        int bank=mode==0?SPATIAL_BANK:mode==1?GRAVITY_BANK:mode==2||mode==5||mode==7||mode==10?1:0;
        if(textureBank==bank)return;
        if(bank==GRAVITY_BANK)uploadTexture(4,R.drawable.gravity_chamber);
        else for(int i=0;i<BANK_SLOTS.length;i++)uploadTexture(BANK_SLOTS[i],BANK_IMAGES[bank][i]);
        textureBank=bank;
    }
    @Override public void onSurfaceChanged(GL10 gl,int w,int h) { width=w;height=h;GLES20.glViewport(0,0,w,h); }
    @Override public void onDrawFrame(GL10 gl) {
        if(width==0 || height==0)return;
        int selectedMode=sceneMode;
        float gain = reduced || !crystalParallax ? 0 : strength * crystalDepth * 2f * crystalMotion / .35f;
        float x = SceneMath.clamp(SceneMath.clamp(tiltX,-1,1)*gain,-1.5f,1.5f);
        float y = SceneMath.clamp(SceneMath.clamp(tiltY,-1,1)*gain,-1.5f,1.5f);
        float t=(SystemClock.uptimeMillis()-start)/1000f;
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        boolean usedMaterialSlot = textureBank==SPATIAL_BANK || textureBank==SceneCatalog.CANOPY
                || textureBank==SceneCatalog.DUNES || textureBank==SceneCatalog.WILDFLOWERS;
        if (usedMaterialSlot && selectedMode!=0 && selectedMode!=SceneCatalog.CANOPY
                && selectedMode!=SceneCatalog.DUNES && selectedMode!=SceneCatalog.WILDFLOWERS) {
            uploadTexture(5,R.drawable.focus_city);
        }
        if (selectedMode >= SceneCatalog.RAIN) {
            int index = selectedMode - SceneCatalog.RAIN;
            boolean entering = textureBank != selectedMode;
            if (entering) {
                if (selectedMode == SceneCatalog.RAIN) uploadTexture(4,R.drawable.rain_sill);
                else if (selectedMode == SceneCatalog.MOVEMENT) {
                    uploadTexture(4,R.drawable.watch_dial);
                    uploadTexture(6,R.drawable.watch_leather);
                }
                else if (selectedMode == SceneCatalog.DEW_WEB) {
                    uploadTexture(4,R.drawable.dew_elm);
                    uploadTexture(6,R.drawable.dew_spider);
                    if(dew==null)dew=new DewWebRenderer(readShader(getContext(),"dew.vert"),readShader(getContext(),"dew.frag"));
                    synchronized(touchData){dewTouchIndex=touchIndex;}
                }
                else if (selectedMode == SceneCatalog.WILDFLOWERS) {
                    uploadTexture(4,R.drawable.wildflower_sprigs);
                    uploadTexture(5,R.drawable.wildflower_portrait);
                    uploadTexture(6,R.drawable.wildflower_insects);
                    uploadTexture(7,R.drawable.wildflower_grasses);
                }
                else if (selectedMode == SceneCatalog.OIL) {
                    uploadTexture(4,R.drawable.oil_thickness);
                    synchronized (touchData) { oilFirstTouch=touchIndex; }
                }
                else if (selectedMode == SceneCatalog.DUNES) {
                    uploadTexture(4,R.drawable.dune_crests);
                    uploadTexture(5,R.drawable.dune_grass);
                    uploadTexture(6,R.drawable.dune_distance);
                    uploadTexture(7,R.drawable.dune_beetle);
                }
                else if (selectedMode == SceneCatalog.FIREFLIES) {
                    uploadTexture(6,R.drawable.bayou_reeds);
                    uploadTexture(7,R.drawable.bayou_frog);
                }
                else if (selectedMode == SceneCatalog.STORM) {
                    uploadTexture(4,R.drawable.storm_fog);
                    uploadTexture(6,R.drawable.storm_sky);
                    uploadTexture(7,R.drawable.storm_overhang);
                }
                else if (selectedMode != SceneCatalog.CANOPY) uploadTexture(4,R.drawable.nature_life);
                if (selectedMode==SceneCatalog.CANOPY) {
                    uploadTexture(4,R.drawable.canopy_butterflies);
                    uploadTexture(5,R.drawable.canopy_fern);
                    uploadTexture(6,R.drawable.canopy_tree);
                    uploadTexture(7,R.drawable.maple_leaves);
                }
                uploadTexture(3, SceneCatalog.BACKDROPS[index]);
                textureBank = selectedMode;
                lastNatureTime = t;
            }
            if (naturePrograms[index] == null) naturePrograms[index] = new NatureProgram(selectedMode, natureFragment);
            float frameDt = Math.min(.05f, t-lastNatureTime);
            float dt = ambient ? frameDt : 0;
            lastNatureTime = t;
            if (selectedMode == SceneCatalog.RAIN) {
                rain.step(dt, x, y, width/(float)Math.min(width,height), height/(float)Math.min(width,height));
                rainTextures.sync(rain.pane,sceneTextures,entering,dt>0);
            } else if (selectedMode == SceneCatalog.CANOPY) {
                leaves.frame(dt,width,height,x,y);
            }
            float tx, ty, age;
            synchronized(touchData) {
                int last = (touchIndex + 3) % 4 * 3;
                if (selectedMode == SceneCatalog.OIL) {
                    int count = Math.min(4, touchIndex-oilFirstTouch);
                    for (int i=0; i<4; i++) {
                        int target=i*3;
                        int source=((touchIndex+3-i)&3)*3;
                        oilTaps[target]=touchData[source];
                        oilTaps[target+1]=touchData[source+1];
                        oilTaps[target+2]=i<count && ripple
                                ? Math.max(0,t-touchData[source+2]) : 100;
                    }
                }
                tx = touchData[last];
                ty = touchData[last+1];
                age = reduced ? 100 : Math.max(0,t-touchData[last+2]);
            }
            float sceneTime=selectedMode==SceneCatalog.RAIN?rain.pane.elapsed():(ambient?t:0);
            if(selectedMode==SceneCatalog.DEW_WEB){
                dew.prepare(width,height);
                synchronized(touchData){
                    int first=Math.max(dewTouchIndex,touchIndex-4);
                    if(!reduced){
                        for(int n=first;n<touchIndex;n++){
                            int entry=(n%4)*3;
                            dew.tap(touchData[entry],touchData[entry+1],x,y);
                        }
                    }
                    dewTouchIndex=touchIndex;
                }
                sceneTime=dew.advance(dt,reduced?0:frameDt);
            }
            naturePrograms[index].draw(quad,width,height,x,y,sceneTime,tx,ty,age,rain,leaves,oilTaps);
            if(selectedMode==SceneCatalog.DEW_WEB)dew.draw(x,y);
            return;
        }
        if (selectedMode == 0) {
            if (textureBank != SPATIAL_BANK) {
                uploadTexture(5,R.drawable.spatial_relief);
            } else if (ambient) {
                spatialTime += Math.min(.10f,t-lastSpatialFrame);
            }
            lastSpatialFrame=t;
        }
        selectTextureBank(selectedMode);
        selectBaseProgram(selectedMode);
        GLES20.glUseProgram(program);quad.position(0);GLES20.glEnableVertexAttribArray(aPosition);GLES20.glVertexAttribPointer(aPosition,2,GLES20.GL_FLOAT,false,0,quad);
        for(int i=0;i<8;i++){GLES20.glActiveTexture(GLES20.GL_TEXTURE0+i);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,sceneTextures[i]);}
        GLES20.glUniform2f(uResolution,width,height);GLES20.glUniform2f(uTilt,x,y);
        GLES20.glUniform1f(uTime,selectedMode==0?spatialTime:t);GLES20.glUniform1f(uMotion,ambient?1:0);GLES20.glUniform1f(uCount,count);
        GLES20.glUniform1f(uSpeed,speed);GLES20.glUniform1f(uRipple,ripple?1:0);GLES20.glUniform1f(uShadow,shadows&&crystalShadows?1:0);
        GLES20.glUniform1f(uWaterLight,waterLight);
        synchronized(touchData){GLES20.glUniform3fv(uTouches,4,touchData,0);}
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);GLES20.glDisableVertexAttribArray(aPosition);
    }
}
