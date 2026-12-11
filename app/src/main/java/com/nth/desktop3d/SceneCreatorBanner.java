package com.nth.desktop3d;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

/** A single creator shortcut illustrated with the first seven cards from Scene studio. */
final class SceneCreatorBanner extends Drawable {
    private static final int MESH_ROWS=16;
    private final Bitmap[] pictures=new Bitmap[7];
    private final float[][] vertices=new float[pictures.length][4*(MESH_ROWS+1)];
    private final Paint photoPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path[] strips=new Path[pictures.length];
    private final Path outline=new Path();
    private final RectF frame=new RectF();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float radius,divider;
    private final int accent;
    private Shader shade;
    private float band,lean;
    private boolean focused;
    private int alpha=255;

    private SceneCreatorBanner(Context c){
        radius=Ui.dp(c,18);divider=c.getResources().getDisplayMetrics().density;
        accent=Ui.accent(c);
        for(int i=0;i<pictures.length;i++){
            pictures[i]=((BitmapDrawable)c.getDrawable(SceneCatalog.PREVIEWS[i])).getBitmap();
            strips[i]=new Path();
        }
    }

    static void addTo(LinearLayout parent,String title,String detail,Runnable open){
        Context c=parent.getContext();
        Button button=Ui.quiet(c,title,open);
        button.setTextSize(21);button.setTextColor(Color.WHITE);button.setShadowLayer(Ui.dp(c,2),0,Ui.dp(c,1),0xCE000000);
        button.setGravity(Gravity.BOTTOM|Gravity.START);
        if(detail!=null){
            SpannableString caption=new SpannableString(title+"\n"+detail);
            int start=title.length()+1;
            caption.setSpan(new RelativeSizeSpan(.64f),start,caption.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            caption.setSpan(new ForegroundColorSpan(0xFFDFEAF0),start,caption.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            button.setText(caption);
        }
        button.setContentDescription(title);
        button.setBackground(Ui.touch(c,new SceneCreatorBanner(c),18));
        button.setPaddingRelative(Ui.dp(c,16),Ui.dp(c,76),Ui.dp(c,16),Ui.dp(c,12));
        button.setMinimumHeight(Ui.dp(c,126));button.setMinHeight(Ui.dp(c,126));
        boolean rtl=c.getResources().getConfiguration().getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
        Drawable arrow=OptionStyle.glyph(c,rtl?"left":"right",19,Color.WHITE);
        button.setCompoundDrawables(rtl?arrow:null,null,rtl?null:arrow,null);
        button.setCompoundDrawablePadding(Ui.dp(c,8));
        LinearLayout.LayoutParams space=new LinearLayout.LayoutParams(-1,-2);space.bottomMargin=Ui.dp(c,10);
        parent.addView(button,space);
    }

    @Override protected void onBoundsChange(Rect bounds){
        frame.set(bounds);
        if(bounds.isEmpty())return;
        outline.reset();outline.addRoundRect(frame,radius,radius,Path.Direction.CW);
        band=frame.width()/pictures.length;
        lean=Math.min(frame.height()*.82f,band*1.65f);
        for(int i=0;i<pictures.length;i++){
            Path path=strips[i];path.reset();
            path.moveTo(edge(i,0),frame.top);path.lineTo(edge(i+1,0),frame.top);
            path.lineTo(edge(i+1,1),frame.bottom);path.lineTo(edge(i,1),frame.bottom);path.close();
            fitPicture(i);
        }
        shade=new LinearGradient(0,frame.top,0,frame.bottom,
                new int[]{0x00081320,0x00081320,0xA4081320,0xF3081320},
                new float[]{0,.52f,.80f,1},Shader.TileMode.CLAMP);
    }
    private float edge(int i,float position){
        if(i==0)return frame.left;
        if(i==pictures.length)return frame.right;
        return frame.left+i*band+(.5f-position)*lean;
    }
    private void fitPicture(int index){
        // Keep the subject at its original proportions in the middle. Pan only where
        // the diagonal would reach past the photo, so every slice contains real pixels.
        Bitmap photo=pictures[index];
        float widest=Math.max(edge(index+1,0)-edge(index,0),edge(index+1,1)-edge(index,1));
        float scale=Math.max(frame.height()/photo.getHeight(),Math.max(widest+1,band*1.3f)/photo.getWidth());
        float width=photo.getWidth()*scale,height=photo.getHeight()*scale;
        float top=frame.top+(frame.height()-height)*.43f;
        float centered=(edge(index,.43f)+edge(index+1,.43f)-width)*.5f;
        float[] points=vertices[index];
        for(int row=0;row<=MESH_ROWS;row++){
            float y=top+height*row/MESH_ROWS;
            float position=Math.max(0,Math.min(1,(y-frame.top)/frame.height()));
            float left=Math.max(edge(index+1,position)-width,Math.min(centered,edge(index,position)));
            int k=row*4;points[k]=left;points[k+1]=y;points[k+2]=left+width;points[k+3]=y;
        }
    }
    @Override public void draw(Canvas canvas){
        if(frame.isEmpty())return;
        int outer=alpha==255?canvas.save():canvas.saveLayerAlpha(frame,alpha);
        canvas.clipPath(outline);
        for(int i=0;i<pictures.length;i++){
            int save=canvas.save();canvas.clipPath(strips[i]);
            canvas.drawBitmapMesh(pictures[i],1,MESH_ROWS,vertices[i],0,null,0,photoPaint);
            canvas.restoreToCount(save);
        }
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(divider);paint.setColor(0xDAF5FBFF);
        for(int i=1;i<pictures.length;i++)canvas.drawLine(edge(i,0),frame.top,edge(i,1),frame.bottom,paint);
        paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);paint.setShader(shade);canvas.drawRect(frame,paint);paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(focused?4*divider:1.5f*divider);
        paint.setColor(focused?accent:0x70DFECF9);canvas.drawRoundRect(frame,radius,radius,paint);
        canvas.restoreToCount(outer);
    }
    @Override public void getOutline(Outline out){out.setRoundRect(getBounds(),radius);}
    @Override public boolean isStateful(){return true;}
    @Override protected boolean onStateChange(int[] states){
        boolean next=false;for(int state:states)if(state==android.R.attr.state_focused)next=true;
        if(focused==next)return false;focused=next;invalidateSelf();return true;
    }
    @Override public void setAlpha(int value){
        alpha=value;invalidateSelf();
    }
    @Override public int getAlpha(){return alpha;}
    @Override public void setColorFilter(ColorFilter value){photoPaint.setColorFilter(value);paint.setColorFilter(value);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
