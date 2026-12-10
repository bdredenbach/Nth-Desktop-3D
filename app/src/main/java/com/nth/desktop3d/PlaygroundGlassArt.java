package com.nth.desktop3d;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;

/** Optical materials shared by the shortcut covers and the eight pieces of a broken pane. */
final class PlaygroundGlassArt {
    private final Resources resources;
    private final Bitmap fracture;
    private Bitmap bakedShell,bakedPieces;
    private final GravityOptics optics;
    private final Paint bakedPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Rect sample=new Rect();
    private final RectF unit=new RectF(0,0,1,1);
    // Tight drawing bounds for the nine cells in the surface-normal atlas, including their back faces.
    private final RectF[] bounds={unit,new RectF(0,0,.48f,.51f),new RectF(.24f,0,.89f,.44f),
            new RectF(.58f,0,1,.60f),new RectF(0,.22f,.70f,.89f),new RectF(.37f,.31f,1,.84f),
            new RectF(0,.63f,.48f,1),new RectF(.30f,.63f,.98f,1),new RectF(.74f,.47f,1,1)};
    private final int[] origin=new int[2],surfaceOrigin=new int[2];
    private int width=1,height=1,left,top;
    private float tiltX,tiltY,parallaxGain=1;

    PlaygroundGlassArt(Resources res) {
        resources=res;
        fracture=BitmapFactory.decodeResource(res,R.drawable.gravity_fracture);
        optics=Build.VERSION.SDK_INT>=33?new GravityOptics(res):null;
    }
    void viewport(View desktop,LauncherStore store){
        View surface=desktop.getRootView().findViewById(android.R.id.content);
        if(surface==null || surface.getWidth()==0)surface=desktop;
        width=Math.max(1,surface.getWidth());height=Math.max(1,surface.getHeight());
        desktop.getLocationInWindow(origin);surface.getLocationInWindow(surfaceOrigin);
        left=origin[0]-surfaceOrigin[0];top=origin[1]-surfaceOrigin[1];
        CrystalPreferences prefs=new CrystalPreferences(desktop.getContext());
        parallaxGain=prefs.parallax()?store.strength*prefs.depth()*.02f*prefs.motion()/35f:0;
        if(optics!=null)optics.viewport(width,height,store.preferences.getInt("wallpaper_source",0)==0);
    }
    void light(float x,float y){
        tiltX=x;tiltY=y;
        if(optics!=null)optics.camera(SceneMath.clamp(x*parallaxGain,-1.5f,1.5f),SceneMath.clamp(y*parallaxGain,-1.5f,1.5f));
    }
    private void draw(Canvas c,int shape,float x,float y,float size,float cos,float sin,float squeeze,float fold,int alpha,ColorFilter filter){
        x+=left;y+=top;
        float lookX=(.5f-x/width)*1.06f+tiltX*.56f+sin*.53f;
        float lookY=(.5f-y/height)*.77f-tiltY*.49f;
        if(optics!=null && c.isHardwareAccelerated()){
            optics.draw(c,shape,bounds[shape],x,y,size,cos,sin,squeeze,lookX,lookY,fold,alpha,filter);
            return;
        }
        // The same material baked from three viewing directions for older Android renderers.
        if(bakedShell==null){
            bakedShell=BitmapFactory.decodeResource(resources,R.drawable.gravity_shell);
            bakedPieces=BitmapFactory.decodeResource(resources,R.drawable.gravity_shards);
        }
        float angle=SceneMath.clamp(lookX+fold*.65f,-.6f,.6f)/.6f+1;
        int index=Math.min(1,(int)angle);
        float t=angle-index;
        bakedPaint.setColorFilter(filter);
        drawBaked(c,shape,index,Math.round(alpha*(1-t)));
        drawBaked(c,shape,index+1,Math.round(alpha*t));
    }
    private void drawBaked(Canvas c,int shape,int column,int alpha){
        if(alpha<=0)return;
        Bitmap bitmap=shape==0?bakedShell:bakedPieces;
        int cell=bitmap.getWidth()/3, row=Math.max(0,shape-1);
        sample.set(column*cell,row*cell,(column+1)*cell,(row+1)*cell);
        bakedPaint.setAlpha(alpha);c.drawBitmap(bitmap,sample,unit,bakedPaint);
    }
    private static final ColorFilter CRACK_SHADOW=new PorterDuffColorFilter(0xCC112727,PorterDuff.Mode.SRC_IN);

    final class Cover extends Drawable {
        private final GravityGlass.Shell state;
        private final IconTile tile;
        private final android.widget.FrameLayout pane;
        private final View icon;
        private final Paint crackPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private float lastX=Float.NaN,lastY,angle;
        private int alpha=255;
        private ColorFilter filter;
        Cover(GravityGlass.Shell state,IconTile tile){
            this.state=state;this.tile=tile;pane=(android.widget.FrameLayout)tile.getChildAt(0);
            icon=pane.getChildAt(0);
        }
        void moved(){
            float x=tile.getX(),y=tile.getY(),a=tile.getRotation();
            if(x==lastX && y==lastY && a==angle)return;
            lastX=x;lastY=y;angle=a;
            if(state.hits<3)relight();
        }
        void relight(){
            // The shortcut sits just behind a slightly convex face. Angle changes displace its
            // transmitted image by a fraction of the slab thickness; shattering exposes the original.
            float size=pane.getWidth(),depth=state.hits<3?size*.037f:0;
            float x=(tile.getX()+pane.getLeft()+size*.5f+left)/width;
            float y=(tile.getY()+pane.getTop()+size*.5f+top)/height;
            icon.setTranslationX(depth*((.5f-x)*.8f+tiltX*.85f));
            icon.setTranslationY(depth*((.5f-y)*.6f-tiltY*.75f));
            float scale=state.hits<3?1.035f:1f;
            icon.setScaleX(scale);icon.setScaleY(scale);
            invalidateSelf();
        }
        @Override public void draw(Canvas c){
            if(state.hits>=3)return;
            Rect box=getBounds();
            float angle=(float)Math.toRadians(tile.getRotation()),cos=(float)Math.cos(angle),sin=(float)Math.sin(angle);
            float dx=pane.getLeft()+pane.getWidth()*.5f-tile.getPivotX(),dy=pane.getTop()+pane.getHeight()*.5f-tile.getPivotY();
            float cx=tile.getX()+tile.getPivotX()+dx*cos-dy*sin,cy=tile.getY()+tile.getPivotY()+dx*sin+dy*cos;
            c.save();c.translate(box.left,box.top);c.scale(box.width(),box.height());
            PlaygroundGlassArt.this.draw(c,0,cx,cy,box.width(),cos,sin,1,0,alpha,filter);c.restore();
            if(state.hits>0)drawCrack(c,box,state.firstSide,false);
            if(state.hits>1)drawCrack(c,box,state.secondSide,true);
        }
        private void drawCrack(Canvas c,Rect box,int side,boolean second){
            c.save();c.rotate(90f*side,box.exactCenterX(),box.exactCenterY());
            c.translate(box.width()*.039f,second?box.height()*.15f:0);
            c.scale(second?.91f:.80f,second?-.78f:.87f,box.left,box.exactCenterY());
            crackPaint.setColorFilter(CRACK_SHADOW);crackPaint.setAlpha(alpha*3/4);
            c.save();c.translate(box.width()*.008f,box.height()*.007f);c.drawBitmap(fracture,null,box,crackPaint);c.restore();
            crackPaint.setColorFilter(filter);crackPaint.setAlpha(alpha);c.drawBitmap(fracture,null,box,crackPaint);c.restore();
        }
        @Override public void setAlpha(int value){alpha=value;invalidateSelf();}
        @Override public void setColorFilter(ColorFilter value){filter=value;invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    @android.annotation.SuppressLint("ViewConstructor")
    final class Debris extends View {
        private final GravityGlass world;
        private final int page;
        Debris(Context c,GravityGlass world,int page){
            super(c);this.world=world;this.page=page;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c){
            float density=getResources().getDisplayMetrics().density;
            for(GravityGlass.Piece p:world.pieces){
                if(p.page!=page)continue;
                float size=p.size*density,dx=GravityGlass.CX[p.tile]*size,dy=GravityGlass.CY[p.tile]*size;
                float angle=(float)Math.toRadians(p.angle),cos=(float)Math.cos(angle),sin=(float)Math.sin(angle);
                float squeeze=p.faceWidth(),fold=(float)Math.sin(p.age*p.tumble);
                float x=p.x*density,y=p.y*density;
                float offX=(size*.5f-dx)*squeeze,offY=size*.5f-dy;
                c.save();c.translate(x,y);c.rotate(p.angle);c.scale(squeeze,1);c.translate(-dx,-dy);c.scale(size,size);
                PlaygroundGlassArt.this.draw(c,p.tile+1,x+offX*cos-offY*sin,y+offX*sin+offY*cos,size,cos,sin,squeeze,fold,255,null);
                c.restore();
            }
        }
    }
}
