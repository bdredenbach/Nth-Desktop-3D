package com.nth.desktop3d;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/** Drawn above the desktop so a landed insect shares the plane of the glass. */
final class MeadowGlassVisitor extends View {
    private final MeadowLanding landing=new MeadowLanding();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final LightingColorFilter shadow=new LightingColorFilter(0,0);
    private final Rect source=new Rect();
    private final RectF target=new RectF();
    private Bitmap insects;
    private float activeSeconds, previous=-1;

    MeadowGlassVisitor(Context context) {
        super(context);
        setVisibility(GONE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void frame(float now,boolean active) {
        if (active && previous>=0) activeSeconds+=Math.min(.10f,Math.max(0,now-previous));
        previous=active?now:-1;
        View desktop=(View)getParent();
        boolean drawing=active && desktop!=null && landing.sample(activeSeconds,desktop.getWidth(),desktop.getHeight());
        if (!drawing) {
            if(getVisibility()==VISIBLE) setVisibility(GONE);
            return;
        }
        if(insects==null) {
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inScaled=false;
            options.inSampleSize=2;
            insects=BitmapFactory.decodeResource(getResources(),R.drawable.wildflower_insects,options);
        }
        setVisibility(VISIBLE);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if(insects==null)return;
        float half=landing.size*.5f;
        target.set(-half,-half,half,half);
        canvas.save();
        canvas.translate(landing.x,landing.y);
        float gap=landing.size*(.018f+.12f*landing.elevation);
        canvas.save();
        canvas.translate(gap,gap*1.5f);
        paint.setColorFilter(shadow);
        drawPose(canvas,.22f*(1-landing.elevation));
        canvas.restore();
        paint.setColorFilter(null);
        drawPose(canvas,1);
        canvas.restore();
    }

    private void drawPose(Canvas canvas,float opacity) {
        canvas.rotate(landing.angle);
        int tile=insects.getWidth()/4,left=tile*landing.species;
        if(landing.folded<1) {
            canvas.save();
            canvas.scale(landing.reach,1);
            source.set(left,0,left+tile,tile);
            paint.setAlpha(Math.round(255*opacity*(1-landing.folded)));
            canvas.drawBitmap(insects,source,target,paint);
            canvas.restore();
        }
        if(landing.folded>0) {
            source.set(left,tile,left+tile,tile*2);
            paint.setAlpha(Math.round(255*opacity*landing.folded));
            canvas.drawBitmap(insects,source,target,paint);
        }
    }
}
