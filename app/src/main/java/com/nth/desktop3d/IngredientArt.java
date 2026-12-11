package com.nth.desktop3d;

import android.graphics.*;

/** Artwork and motion shared by thumbnails, the editor and the applied wallpaper. */
final class IngredientArt {
    private final Shader fireflyGlow=new RadialGradient(0,0,1,new int[]{0xFFFEFFC4,0xC9DCF679,0x3A9DB434,0x009ABA33},new float[]{0,.10f,.40f,1},Shader.TileMode.CLAMP);
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Rect source=new Rect();
    private final RectF target=new RectF();
    private final Path path=new Path();
    private final java.util.Calendar localTime=java.util.Calendar.getInstance();

    void draw(Canvas canvas,SceneLibrary.Entry entry,Bitmap image,RectF r,float time){
        int save=canvas.save();
        canvas.translate(r.centerX(),r.centerY());
        canvas.scale(r.width(),r.height());
        paint.reset();paint.setAntiAlias(true);paint.setFilterBitmap(true);paint.setColor(Color.WHITE);
        if(image==null)effect(canvas,entry.action,time);
        else {
            float phase=time*2, wave=(float)Math.sin(phase);
            switch(entry.action){
                case FLUTTER: canvas.scale(.40f+.60f*Math.abs((float)Math.cos(time*6)),1); break;
                case SWAY: canvas.rotate(4*wave,0,.46f);break;
                case SWIM: canvas.rotate(7*wave);canvas.scale(1+.025f*wave,1);break;
                case PULSE: canvas.scale(1+.08f*wave,1-.05f*wave);break;
                default:break;
            }
            if(entry.action==SceneLibrary.Action.CLOCK){
                path.reset();path.addCircle(0,0,.49f,Path.Direction.CW);canvas.clipPath(path);
                canvas.drawBitmap(image,null,new RectF(-.5f,-.5f,.5f,.5f),paint);
                localTime.setTimeInMillis(System.currentTimeMillis());int minute=localTime.get(java.util.Calendar.MINUTE);
                drawHand(canvas,(localTime.get(java.util.Calendar.HOUR)+minute/60f)*30,.235f,.022f);
                drawHand(canvas,minute*6,.345f,.012f);
                canvas.restoreToCount(save);return;
            }
            int frame=(int)(time*5)%entry.frames;
            int width=image.getWidth()/entry.frames;
            source.set(frame*width,0,(frame+1)*width,image.getHeight());
            float aspect=entry.frames>1?1f:width/(float)image.getHeight();
            float halfW=.5f*Math.min(1,aspect),halfH=.5f*Math.min(1,1/aspect);
            target.set(-halfW,-halfH,halfW,halfH);
            canvas.drawBitmap(image,source,target,paint);
        }
        canvas.restoreToCount(save);
    }

    private void drawHand(Canvas c,float degrees,float length,float width){
        c.save();c.rotate(degrees);paint.setColor(0xFFE1CF9F);paint.setStrokeWidth(width);paint.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(0,.025f,0,-length,paint);c.drawCircle(0,0,.022f,paint);c.restore();
    }
    private static float sin(float a){return (float)Math.sin(a);}
    private static float cos(float a){return (float)Math.cos(a);}
    private static float fraction(float n){return n-(float)Math.floor(n);}
    private void effect(Canvas c,SceneLibrary.Action action,float t){
        switch(action){
            case CRYSTAL:case ORB:case STAR:
                paint.setShader(new RadialGradient(-.12f,-.17f,.66f,new int[]{0xFFECFEFF,0xFF77C6E7,0xFF372F69},null,Shader.TileMode.CLAMP));
                if(action==SceneLibrary.Action.ORB)c.drawCircle(0,0,.41f,paint);
                else if(action==SceneLibrary.Action.CRYSTAL)c.drawRoundRect(-.39f,-.39f,.39f,.39f,.08f,.08f,paint);
                else{path.reset();for(int i=0;i<10;i++){float a=i*.628319f-1.570796f,r=(i%2==0?.47f:.22f);if(i==0)path.moveTo(cos(a)*r,sin(a)*r);else path.lineTo(cos(a)*r,sin(a)*r);}path.close();c.drawPath(path,paint);}
                break;
            case FIREFLIES:
                for(int i=0;i<15;i++){
                    float x=.4f*sin(i*7.23f+t*.19f),y=.4f*cos(i*11.2f+t*.23f);
                    float pulse=Math.max(0,cos(i*2.6f+t*1.5f));
                    c.save();c.translate(x,y);float radius=.031f+.010f*pulse;c.scale(radius,radius);
                    paint.setShader(fireflyGlow);paint.setAlpha((int)(245*pulse));c.drawCircle(0,0,1,paint);c.restore();
                }break;
            case RAIN:
                paint.setStrokeWidth(.003f);paint.setStrokeCap(Paint.Cap.ROUND);
                for(int i=0;i<46;i++){
                    float y=fraction(i*.371f+t*(.56f+.04f*(i%3)))*.91f-.48f,x=fraction(i*.617f-y*.10f)*.93f-.46f;
                    paint.setColor(i%3==0?0x98E5F1FF:0x5BCADEF5);c.drawLine(x,y,x-.009f,y+.045f,paint);
                }break;
            case WEB:
                paint.setColor(0xA4D4E5E4);paint.setStrokeWidth(.0027f);
                for(int i=0;i<13;i++){
                    float a=i*6.2832f/13, b=(i+1)*6.2832f/13;
                    float ra=.47f+.025f*sin(i*7),rb=.47f+.025f*sin((i+1)%13*7);
                    c.drawLine(0,0,ra*cos(a),ra*sin(a),paint);
                    for(int k=1;k<9;k++){
                        float p=k/9f;c.drawLine(p*ra*cos(a),p*ra*sin(a),p*rb*cos(b),p*rb*sin(b),paint);
                        if((i+k)%5==0)c.drawCircle(p*ra*cos(a),p*ra*sin(a),.006f,paint);
                    }
                }break;
            case RIPPLE:
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(.007f);
                for(int i=0;i<4;i++){
                    float age=fraction(t*.28f+i*.25f),r=.05f+.44f*age;
                    paint.setColor(0xFFCBEFFF);paint.setAlpha((int)(165*(1-age)));
                    c.drawOval(-r,-r*.39f,r,r*.39f,paint);
                }break;
            case BIRD:
                paint.setColor(0xE22F2829);float bank=.08f*sin(t*.8f);
                path.reset();path.moveTo(-.49f,-.10f+bank);path.quadTo(-.24f,-.21f,0,.019f);
                path.quadTo(.26f,-.19f,.49f,-.08f-bank);path.quadTo(.29f,-.11f,.08f,.035f);
                path.lineTo(.016f,.06f);path.lineTo(-.014f,.065f);path.quadTo(-.32f,-.12f,-.49f,-.10f+bank);path.close();c.drawPath(path,paint);break;
            case RAYS:
                for(int i=0;i<3;i++){
                    float left=-.45f+i*.12f,dx=.24f+.04f*sin(t*.4f+i);
                    paint.setShader(new LinearGradient(left,-.48f,left+dx,.48f,0x72FFF0C6,0x00FFF3D2,Shader.TileMode.CLAMP));
                    for(int j=0;j<6;j++){float half=.04f+j*.011f;paint.setAlpha(52);path.reset();path.moveTo(left,-.48f);path.lineTo(left+dx+half,.48f);path.lineTo(left+dx-half,.48f);path.close();c.drawPath(path,paint);}
                }paint.setShader(null);break;
            case FLASH:
                float cycle=fraction(t/6.3f);float intensity=t==0?1:Math.max(0,1-cycle*24);
                if(intensity>0){paint.setColor(0xFFF2F1FF);paint.setAlpha((int)(235*intensity));paint.setStrokeWidth(.009f);
                    float x=.20f;for(int i=0;i<11;i++){float next=.20f-i*.032f+.08f*sin(i*15.3f);c.drawLine(x,-.46f+i*.084f,next,-.376f+i*.084f,paint);if(i==5||i==7)c.drawLine(next,-.376f+i*.084f,next+.13f,-.30f+i*.084f,paint);x=next;}}
                break;
            default:break;
        }
    }
}
