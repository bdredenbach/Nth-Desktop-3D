package com.nth.desktop3d;

import java.util.Random;

/** The same bead centers, radii and water film drive collision detection and the glass shader. */
final class RainPane {
    static final int CELLS = 34, BORDER = 3, FILM_RESOLUTION = 224;
    int columns, rows, filmWidth, filmHeight;
    byte[] beads, film;
    boolean beadsChanged;
    private byte[] fullRadius;
    private float[] moisture;
    private float time, fadeTime;

    float elapsed(){return time;}

    boolean resize(float aspectX, float aspectY) {
        int w = Math.round(aspectX * FILM_RESOLUTION), h = Math.round(aspectY * FILM_RESOLUTION);
        int cols = (int)Math.ceil(aspectX * CELLS) + 2*BORDER;
        int lines = (int)Math.ceil(aspectY * CELLS) + 2*BORDER;
        if (w == filmWidth && h == filmHeight && cols == columns && lines == rows) return false;
        filmWidth=w; filmHeight=h; columns=cols; rows=lines;
        film=new byte[w*h]; beads=new byte[cols*lines*4];
        fullRadius=new byte[cols*lines]; moisture=new float[cols*lines];
        Random random=new Random(19073);
        for (int i=0; i<fullRadius.length; i++) {
            beads[4*i]=(byte)(42+random.nextInt(172));
            beads[4*i+1]=(byte)(42+random.nextInt(172));
            fullRadius[i]=(byte)(15+random.nextInt(39)); // radius in 1/255 cell units
            beads[4*i+2]=fullRadius[i];
            beads[4*i+3]=(byte)255;
            moisture[i]=1;
        }
        time=0; fadeTime=0; beadsChanged=true;
        return true;
    }

    void advance(float dt) {
        time+=dt; fadeTime+=dt;
        if (fadeTime < .1f) return;
        float elapsed=fadeTime;
        int fade=Math.round(elapsed*50);
        fadeTime=0;
        for (int i=0; i<film.length; i++)
            film[i]=(byte)Math.max(0,(film[i]&255)-fade);
        for (int i=0; i<fullRadius.length; i++) {
            if (beads[4*i+2]==fullRadius[i]) continue;
            float x=(i%columns-BORDER+(beads[4*i]&255)/255f)/CELLS;
            float y=(i/columns-BORDER+(beads[4*i+1]&255)/255f)/CELLS;
            float radius=(fullRadius[i]&255)/(255f*CELLS);
            moisture[i]=Math.min(1,moisture[i]+elapsed*Drizzle.moistureRate(x,y,time,radius));
            float growth=Drizzle.beadFraction(moisture[i]);
            byte size=(byte)Math.round((fullRadius[i]&255)*growth);
            if (size!=beads[4*i+2]) {
                beads[4*i+2]=size;
                beadsChanged=true;
            }
        }
    }

    private static float distanceSquared(float px,float py,float dx,float dy,float lengthSquared) {
        float along=Math.max(0,Math.min(1,(px*dx+py*dy)/Math.max(lengthSquared,1e-10f)));
        float x=px-along*dx, y=py-along*dy;
        return x*x+y*y;
    }

    // All arguments are in short-screen-side units, before camera parallax.
    float collect(float x,float y,float nextX,float nextY,float radius) {
        if (x==nextX && y==nextY) return 0;
        return gather(x,y,nextX,nextY,radius);
    }

    float gather(float x,float y,float nextX,float nextY,float radius){
        float dx=nextX-x,dy=nextY-y,lengthSquared=dx*dx+dy*dy;
        float margin=radius+.22f/CELLS;
        int left=Math.max(0,(int)Math.floor((Math.min(x,nextX)-margin)*CELLS)+BORDER);
        int right=Math.min(columns-1,(int)Math.floor((Math.max(x,nextX)+margin)*CELLS)+BORDER);
        int bottom=Math.max(0,(int)Math.floor((Math.min(y,nextY)-margin)*CELLS)+BORDER);
        int top=Math.min(rows-1,(int)Math.floor((Math.max(y,nextY)+margin)*CELLS)+BORDER);
        float volume=0;
        for (int row=bottom; row<=top; row++) for (int col=left; col<=right; col++) {
            int cell=row*columns+col, index=cell*4;
            float r=(beads[index+2]&255)/(255f*CELLS);
            if (r==0) continue;
            float cx=(col-BORDER+(beads[index]&255)/255f)/CELLS;
            float cy=(row-BORDER+(beads[index+1]&255)/255f)/CELLS;
            if (distanceSquared(cx-x,cy-y,dx,dy,lengthSquared)>(radius+r)*(radius+r)) continue;
            moisture[cell]=0;
            beads[index+2]=0;
            beadsChanged=true;
            volume+=r*r*r;
        }
        return volume;
    }

    void streak(float x,float y,float nextX,float nextY,float radius) {
        x*=FILM_RESOLUTION; y*=FILM_RESOLUTION;
        nextX*=FILM_RESOLUTION; nextY*=FILM_RESOLUTION;
        float dx=nextX-x,dy=nextY-y,lengthSquared=dx*dx+dy*dy;
        if (lengthSquared<1e-8f) return;
        float width=Math.max(1.15f,radius*.34f*FILM_RESOLUTION);
        int left=Math.max(0,(int)Math.floor(Math.min(x,nextX)-width));
        int right=Math.min(filmWidth-1,(int)Math.ceil(Math.max(x,nextX)+width));
        int bottom=Math.max(0,(int)Math.floor(Math.min(y,nextY)-width));
        int top=Math.min(filmHeight-1,(int)Math.ceil(Math.max(y,nextY)+width));
        for (int row=bottom; row<=top; row++) for (int col=left; col<=right; col++) {
            float d=distanceSquared(col+.5f-x,row+.5f-y,dx,dy,lengthSquared);
            int filmLevel=Math.round(255*(1-d/(width*width)));
            int index=row*filmWidth+col;
            if (filmLevel>(film[index]&255)) film[index]=(byte)filmLevel;
        }
    }
}
