package com.nth.desktop3d;

import android.annotation.TargetApi;
import android.content.res.Resources;
import android.graphics.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** The bevel normal map is data. Only the photograph goes through color management. */
@TargetApi(33)
final class GravityOptics {
    private final RuntimeShader shader;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int cellSize;

    GravityOptics(Resources res){
        String code;
        try(InputStream input=res.openRawResource(R.raw.gravity_optics)){
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            byte[] chunk=new byte[4096];
            for(int n;(n=input.read(chunk))!=-1;)bytes.write(chunk,0,n);
            code=new String(bytes.toByteArray(),StandardCharsets.UTF_8);
        }catch(IOException ex){throw new IllegalStateException("Cannot read glass material",ex);}
        shader=new RuntimeShader(code);
        Bitmap normals=BitmapFactory.decodeResource(res,R.drawable.gravity_optics);
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=2;
        Bitmap room=BitmapFactory.decodeResource(res,R.drawable.gravity_chamber,opts);
        cellSize=normals.getWidth()/3;
        Bitmap studio=BitmapFactory.decodeResource(res,R.drawable.gravity_studio);
        shader.setInputBuffer("studio",texture(studio));
        shader.setFloatUniform("studioSize",studio.getWidth(),studio.getHeight());
        shader.setInputBuffer("shapeMap",texture(normals));
        shader.setInputShader("chamber",texture(room));
        shader.setFloatUniform("cellSize",cellSize);
        shader.setFloatUniform("photoSize",room.getWidth(),room.getHeight());
        paint.setShader(shader);
    }
    private BitmapShader texture(Bitmap bitmap){
        BitmapShader sampler=new BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        sampler.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        return sampler;
    }
    void viewport(float w,float h,boolean room){
        shader.setFloatUniform("resolution",w,h);
        shader.setFloatUniform("transmit",room?1f:0f);
    }
    void camera(float x,float y){shader.setFloatUniform("camera",x,y);}

    void draw(Canvas c,int shape,RectF bounds,float x,float y,float size,float cos,float sin,
              float squeeze,float tiltX,float tiltY,float fold,int alpha,ColorFilter filter){
        shader.setFloatUniform("cell",(shape%3)*cellSize,(shape/3)*cellSize);
        shader.setFloatUniform("center",x,y);
        shader.setFloatUniform("axes",size*squeeze*cos,size*squeeze*sin,-size*sin,size*cos);
        shader.setFloatUniform("orientation",cos,sin);
        shader.setFloatUniform("lean",tiltX,tiltY);
        shader.setFloatUniform("fold",fold);
        paint.setAlpha(alpha);paint.setColorFilter(filter);
        c.drawRect(bounds,paint);
    }
}
