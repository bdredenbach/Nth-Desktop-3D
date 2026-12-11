package com.nth.desktop3d;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

/** Rounded optical glass with photograph-based reflections and a recessed folder tint. */
final class IconShellDrawable extends Drawable {
    private static final int SIZE=192;
    private static final LruCache<String,Bitmap> CACHE=new LruCache<>(24);
    private final SceneLighting.Cover sceneLight;
    private final Paint paint=new Paint(3),reflectionPaint=new Paint(3);
    private final Path clip=new Path();private final RectF face=new RectF();private final Matrix reflectionMatrix=new Matrix();
    private Bitmap image;private final int shape,material,transparency;private final boolean dynamic,shadows,folder;
    private final int[] windowPosition = new int[2];
    private final Paint sceneGlint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] strike=new float[3];
    private final LinearGradient stormEdge=new LinearGradient(0,0,1,0,
            new int[]{0,0x16C8DCFF,0x9DDFEDFF,0xF4F5FAFF},
            new float[]{0,.55f,.92f,1},Shader.TileMode.CLAMP);
    private final Matrix stormMatrix=new Matrix();
    private final IconReflection incident=new IconReflection();
    private final Path bevel=new Path();
    private final Paint specular=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix highlightMatrix=new Matrix();
    private int highlightColor;
    private RadialGradient highlight;
    private int environmentKey=Integer.MIN_VALUE;
    private LinearGradient reflection;private int alpha=255;private float lightX,lightY;
    IconShellDrawable(Context context,boolean folder){
        CrystalPreferences prefs=new CrystalPreferences(context);int stored=context.getSharedPreferences("desktop3d",Context.MODE_PRIVATE).getInt(folder?"folder_shape":"icon_shape",folder?VisualDefaults.FOLDER_SHAPE:VisualDefaults.APP_SHAPE);
        shape=stored==2?2:stored==(folder?0:1)?1:0;dynamic=prefs.dynamicLighting();shadows=prefs.shadows();
        this.folder=folder;material=prefs.material();transparency=prefs.transparency();sceneLight=new SceneLighting.Cover(context,this);refreshImage();
    }
    private void refreshImage(){
        int environment=sceneLight.lighting.environmentKey();if(image!=null&&environmentKey==environment)return;
        String key=shape+":"+folder+":"+material+":"+transparency+":"+environment;
        synchronized(CACHE){
            Bitmap cached=CACHE.get(key);
            if(cached==null){
                SceneLight.Frame light=sceneLight.lighting.frame();int tint=SceneLight.blend(light.primary,light.secondary,.25f);
                int[] pixels=IconOptics.render(SIZE,shape,folder,material,transparency,sceneLight.lighting.environment(),128,128,tint,light.dominantPalette()?light.amount*.85f:0);
                cached=Bitmap.createBitmap(pixels,SIZE,SIZE,Bitmap.Config.ARGB_8888);CACHE.put(key,cached);
            }
            image=cached;environmentKey=environment;
        }
    }
    void light(float x,float y){x=dynamic?SceneMath.clamp(x,-1,1):0;y=dynamic?SceneMath.clamp(y,-1,1):0;if(Math.abs(x-lightX)<.008f&&Math.abs(y-lightY)<.008f)return;lightX=x;lightY=y;invalidateSelf();}
    @Override protected void onBoundsChange(Rect bounds){
        face.set(bounds);float inset=Math.min(face.width(),face.height())*.06f;face.inset(inset,inset);float radius=shape==1?Math.min(face.width(),face.height())*.5f:shape==2?Math.min(face.width(),face.height())*.012f:Math.min(face.width(),face.height())*.227f;
        clip.reset();clip.addRoundRect(face,radius,radius,Path.Direction.CW);
        float insetRim=Math.min(face.width(),face.height())*.022f;
        RectF rim=new RectF(face);rim.inset(insetRim,insetRim);
        bevel.reset();bevel.addRoundRect(rim,Math.max(0,radius-insetRim),Math.max(0,radius-insetRim),Path.Direction.CW);
        specular.setStrokeWidth(2*insetRim);
        reflection=new LinearGradient(bounds.left,bounds.top,bounds.right,bounds.bottom,new int[]{0,0,0x32EAF8FF,0x04DBEEFF,0,0},new float[]{0,.15f,.27f,.40f,.49f,1},Shader.TileMode.CLAMP);
    }
    @Override public void draw(Canvas canvas){
        if(getBounds().isEmpty())return;refreshImage();paint.setAlpha(alpha);canvas.drawBitmap(image,null,getBounds(),paint);
    }
    // Draw above the real app artwork so it appears beneath one continuous glass cover.
    void drawCover(Canvas canvas){
        if(reflection!=null){int save=canvas.save();canvas.clipPath(clip);reflectionMatrix.setTranslate(lightX*face.width()*.15f,lightY*face.height()*.12f);reflection.setLocalMatrix(reflectionMatrix);reflectionPaint.setShader(reflection);reflectionPaint.setAlpha(alpha);canvas.drawRect(face,reflectionPaint);canvas.restoreToCount(save);}
        int save=canvas.save();canvas.clipPath(clip);sceneLight.draw(canvas,face,alpha,.55f);
        SceneLight.Frame frame=sceneLight.lighting.frame();
        android.view.View tile=getCallback() instanceof android.view.View?(android.view.View)getCallback():null;
        if(sceneLight.lighting.iconReflection(tile,windowPosition,incident))drawHighlight(canvas);
        if(frame.mode==SceneCatalog.STORM && frame.pulse>.581f && tile!=null){
            sceneLight.lighting.stormReflection((android.view.View)getCallback(),windowPosition,strike);
            float radius=Math.min(face.width(),face.height())*.5f;
            stormMatrix.setScale(radius,radius);
            stormMatrix.postRotate((float)Math.toDegrees(Math.atan2(strike[1],strike[0])));
            stormMatrix.postTranslate(face.centerX(),face.centerY());
            stormEdge.setLocalMatrix(stormMatrix);
            sceneGlint.setShader(stormEdge);
            sceneGlint.setColor(0xFFFFFFFF);
            sceneGlint.setAlpha(Math.round(alpha*frame.amount*(frame.pulse-.58f)*1.85f*strike[2]));
            canvas.drawRect(face,sceneGlint);
            sceneGlint.setShader(null);
        }
        canvas.restoreToCount(save);
    }
    private void drawHighlight(Canvas canvas){
        if(highlight==null||highlightColor!=incident.color){
            highlightColor=incident.color;
            int rgb=highlightColor&0xFFFFFF;
            highlight=new RadialGradient(0,0,1,new int[]{
                    SceneLight.blend(highlightColor,0xFFFFFFFF,.35f),0xBD000000|rgb,0x39000000|rgb,rgb
            },new float[]{0,.32f,.72f,1},Shader.TileMode.CLAMP);
        }
        float dx=incident.dx,dy=incident.dy;
        float length=(float)Math.hypot(dx,dy);
        if(length<.001f){dx=0;dy=-1;}else{dx/=length;dy/=length;}
        float size=Math.min(face.width(),face.height()),major=Math.max(Math.abs(dx),Math.abs(dy));
        float distance=size*.48f/(shape==1?1:shape==2?major:.3f+.7f*major);
        float cx=face.centerX()+distance*dx,cy=face.centerY()+distance*dy;
        // The broad axis runs along the bevel. Only a soft shoulder reaches the artwork.
        highlightMatrix.setScale(size*.49f,size*.32f);
        highlightMatrix.postRotate((float)Math.toDegrees(Math.atan2(dy,dx))+90);
        highlightMatrix.postTranslate(cx,cy);highlight.setLocalMatrix(highlightMatrix);
        specular.setShader(highlight);specular.setStyle(Paint.Style.FILL);
        specular.setAlpha(Math.round(alpha*.55f*incident.energy));canvas.drawRect(face,specular);
        specular.setStyle(Paint.Style.STROKE);
        specular.setAlpha(Math.round(alpha*incident.energy));canvas.drawPath(bevel,specular);
    }
    @Override public void getOutline(Outline outline){float radius=shape==1?Math.min(face.width(),face.height())*.5f:shape==2?1:Math.min(face.width(),face.height())*.227f;outline.setRoundRect(Math.round(face.left),Math.round(face.top),Math.round(face.right),Math.round(face.bottom),radius);outline.setAlpha(shadows?alpha/255f*.55f:0);}
    @Override public void setAlpha(int value){alpha=Math.max(0,Math.min(255,value));invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);reflectionPaint.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
