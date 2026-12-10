package com.nth.desktop3d;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/** Shared WebP materials. The icon and its accessible touch surface are independent of the cover. */
final class PlaygroundGlassArt {
    private final Bitmap shell,fracture,shards;
    private final Rect[] shardCells=new Rect[GravityGlass.CX.length];

    PlaygroundGlassArt(Resources res) {
        shell=BitmapFactory.decodeResource(res,R.drawable.gravity_shell);
        fracture=BitmapFactory.decodeResource(res,R.drawable.gravity_fracture);
        shards=BitmapFactory.decodeResource(res,R.drawable.gravity_shards);
        int cell=shards.getWidth()/4;
        for(int i=0;i<shardCells.length;i++) {
            int x=i%4*cell,y=i/4*cell;
            shardCells[i]=new Rect(x,y,x+cell,y+cell);
        }
    }

    final class Cover extends Drawable {
        private final GravityGlass.Shell state;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        Cover(GravityGlass.Shell state) {this.state=state;}
        @Override public void draw(Canvas canvas) {
            if(state.hits>=3)return;
            Rect box=getBounds();
            canvas.drawBitmap(shell,null,box,paint);
            if(state.hits>0)drawCrack(canvas,box,state.firstSide,false);
            if(state.hits>1)drawCrack(canvas,box,state.secondSide,true);
        }
        private void drawCrack(Canvas c,Rect box,int side,boolean second) {
            c.save();
            c.rotate(90f*side,box.exactCenterX(),box.exactCenterY());
            // The first chip starts at the bevel. A second blow can splinter the same edge elsewhere.
            c.translate(box.width()*.034f,second?box.height()*.15f:0);
            c.scale(second?.91f:.80f,second?-.78f:.87f,box.left,box.exactCenterY());
            c.drawBitmap(fracture,null,box,paint);c.restore();
        }
        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
        @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }

    @android.annotation.SuppressLint("ViewConstructor")
    final class Debris extends View {
        private final GravityGlass world;
        private final int page;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF rect=new RectF();
        Debris(Context c,GravityGlass world,int page) {
            super(c);this.world=world;this.page=page;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas canvas) {
            float density=getResources().getDisplayMetrics().density;
            canvas.save();canvas.scale(density,density);
            for(GravityGlass.Piece p:world.pieces) {
                if(p.page!=page)continue;
                float dx=GravityGlass.CX[p.tile]*p.size,dy=GravityGlass.CY[p.tile]*p.size;
                rect.set(-dx,-dy,p.size-dx,p.size-dy);
                canvas.save();canvas.translate(p.x,p.y);canvas.rotate(p.angle);canvas.scale(p.faceWidth(),1);
                canvas.drawBitmap(shards,shardCells[p.tile],rect,paint);canvas.restore();
            }
            canvas.restore();
        }
    }
}
