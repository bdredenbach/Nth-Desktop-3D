package com.nth.desktop3d;

import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.ByteArrayOutputStream;
import java.util.function.Consumer;

/** Frame exactly the portion of the wallpaper visible in the 72 by 88 dp library thumbnail. */
final class SceneCover extends Dialog {
    private static final int WIDTH=270,HEIGHT=330;
    private final LayerSceneView layers;
    private final SceneSurface live;
    private final LayeredScene.Document document;
    private final Consumer<byte[]> result;
    private final Button shutter;
    private boolean capturing;
    private long lastFrame;
    SceneCover(Context c,LayeredScene.Document doc,boolean reduced,boolean parallax,boolean ambient,Consumer<byte[]> result){
        super(c,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        document=doc;this.result=result;FrameLayout stage=new FrameLayout(c);stage.setBackgroundColor(0xFF061326);
        layers=new LayerSceneView(c);layers.document(doc);layers.moving(!reduced&&parallax);layers.lighting(!reduced&&ambient);
        if(doc.liveBase&&!doc.base.isEmpty()){
            live=new SceneSurface(c);LauncherStore settings=new LauncherStore(c);settings.ambient=ambient;
            live.configure(settings,reduced,SceneLibrary.get(doc.base).mode);live.configureCrystal(new CrystalPreferences(c));stage.addView(live);
            layers.liveUnderlay(true);
        }else live=null;
        stage.addView(layers);
        View guide=new View(c){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas cv){
                Rect r=crop(getWidth(),getHeight());pen.setStyle(Paint.Style.FILL);pen.setColor(0x82040A13);
                cv.drawRect(0,0,getWidth(),r.top,pen);cv.drawRect(0,r.bottom,getWidth(),getHeight(),pen);
                cv.drawRect(0,r.top,r.left,r.bottom,pen);cv.drawRect(r.right,r.top,getWidth(),r.bottom,pen);
                pen.setColor(0xCFFFFFFF);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(Ui.dp(c,1));cv.drawRect(r,pen);
            }
        };
        guide.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);stage.addView(guide);
        Button close=Ui.icon(c,"close","Cancel scene photo",this::dismiss);close.setForeground(Ui.touch(c,null,24));
        FrameLayout.LayoutParams exit=new FrameLayout.LayoutParams(Ui.dp(c,48),Ui.dp(c,48),Gravity.TOP|Gravity.END);exit.setMarginEnd(Ui.dp(c,10));exit.topMargin=Ui.dp(c,12);stage.addView(close,exit);
        shutter=Ui.icon(c,"camera","Capture scene photo",this::capture);
        shutter.setBackground(Ui.surface(0xEF122031,40,c));shutter.setForeground(Ui.touch(c,new GlyphDrawable.Centered(new GlyphDrawable("camera",0xFFFFFFFF),c),40));
        FrameLayout.LayoutParams button=new FrameLayout.LayoutParams(Ui.dp(c,70),Ui.dp(c,70),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);button.bottomMargin=Ui.dp(c,24);stage.addView(shutter,button);
        stage.setOnApplyWindowInsetsListener((v,insets)->{stage.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;});
        setContentView(stage);setOnDismissListener(ignore->{if(live!=null)live.onPause();layers.dispose();});
    }
    static Rect crop(int w,int h){
        int width=Math.min(w,Math.round(h*(WIDTH/(float)HEIGHT))),height=Math.min(h,Math.round(width*(HEIGHT/(float)WIDTH)));
        int x=(w-width)/2,y=(h-height)/2;return new Rect(x,y,x+width,y+height);
    }
    private static Bitmap layerImage(LayerSceneView view,Rect rect){
        Bitmap image=Bitmap.createBitmap(WIDTH,HEIGHT,Bitmap.Config.ARGB_8888);Canvas cv=new Canvas(image);
        cv.scale(WIDTH/(float)rect.width(),HEIGHT/(float)rect.height());cv.translate(-rect.left,-rect.top);view.draw(cv);return image;
    }
    static byte[] encode(Bitmap image){
        ByteArrayOutputStream out=new ByteArrayOutputStream();image.compress(Bitmap.CompressFormat.JPEG,89,out);return out.toByteArray();
    }
    static Drawable artwork(Context c,byte[] bytes){
        return new BitmapDrawable(c.getResources(),BitmapFactory.decodeByteArray(bytes,0,bytes.length));
    }
    static byte[] still(Context c,LayeredScene.Document doc){
        LayerSceneView view=new LayerSceneView(c);
        try{
            view.document(doc);view.layout(0,0,WIDTH,Math.round(WIDTH*1.92f));view.lighting(false);
            Bitmap b=layerImage(view,crop(view.getWidth(),view.getHeight()));try{return encode(b);}finally{b.recycle();}
        }finally{view.dispose();}
    }
    void tilt(float x,float y,boolean enabled){
        layers.tilt(x,y);
        if(live!=null){float gain=enabled&&document.motion?document.strength*document.backgroundDepth*2:0;live.tilt(x*gain,y*gain);live.requestRender();}
    }
    void frame(long time,boolean animate){
        if(live!=null&&isShowing()&&animate&&time-lastFrame>=33_000_000L){lastFrame=time;live.requestRender();}
    }
    private void capture(){
        if(capturing||layers.getWidth()==0||layers.getHeight()==0)return;
        Rect rect=crop(layers.getWidth(),layers.getHeight());Bitmap overlay=layerImage(layers,rect);
        if(live==null){try{result.accept(encode(overlay));dismiss();}finally{overlay.recycle();}return;}
        capturing=true;shutter.setEnabled(false);Bitmap base=Bitmap.createBitmap(WIDTH,HEIGHT,Bitmap.Config.ARGB_8888);
        try{
            PixelCopy.request(live,rect,base,status->{
                try{
                    if(!isShowing())return;
                    if(status!=PixelCopy.SUCCESS){retry();return;}
                    new Canvas(base).drawBitmap(overlay,null,new Rect(0,0,WIDTH,HEIGHT),null);
                    result.accept(encode(base));dismiss();
                }finally{base.recycle();overlay.recycle();}
            },new Handler(Looper.getMainLooper()));
        }catch(IllegalArgumentException unavailable){base.recycle();overlay.recycle();retry();}
    }
    private void retry(){capturing=false;shutter.setEnabled(true);Toast.makeText(getContext(),"The live scene is getting ready. Tap the camera again.",Toast.LENGTH_SHORT).show();}
}
