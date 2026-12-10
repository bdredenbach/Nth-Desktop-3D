package com.nth.desktop3d;

import android.opengl.GLES20;
import java.nio.ByteBuffer;

/** Uses two slots in the existing bank. Reallocate on resize, context loss or bank switch. */
final class RainTextures {
    private ByteBuffer upload;
    private int width,height,columns,rows;

    void sync(RainPane pane,int[] textures,boolean entering,boolean moving) {
        boolean allocate=entering || width!=pane.filmWidth || height!=pane.filmHeight
                || columns!=pane.columns || rows!=pane.rows;
        if (!allocate && !moving) return;
        width=pane.filmWidth; height=pane.filmHeight; columns=pane.columns; rows=pane.rows;
        int size=Math.max(pane.film.length,pane.beads.length);
        if (upload==null || upload.capacity()<size) upload=ByteBuffer.allocateDirect(size);
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT,1);
        if (allocate || pane.beadsChanged) {
            write(6,textures[6],columns,rows,GLES20.GL_RGBA,pane.beads,allocate);
            pane.beadsChanged=false;
        }
        write(7,textures[7],width,height,GLES20.GL_LUMINANCE,pane.film,allocate);
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT,4);
    }

    private void write(int unit,int texture,int w,int h,int format,byte[] data,boolean allocate) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0+unit);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);
        upload.clear(); upload.put(data); upload.flip();
        if (allocate) {
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D,0,format,w,h,0,format,GLES20.GL_UNSIGNED_BYTE,upload);
        } else
            GLES20.glTexSubImage2D(GLES20.GL_TEXTURE_2D,0,0,0,w,h,format,GLES20.GL_UNSIGNED_BYTE,upload);
    }
}
