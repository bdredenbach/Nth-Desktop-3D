package com.nth.desktop3d;

/** Incident light on one icon, in screen coordinates (positive y points down). */
final class IconReflection {
    float dx,dy,energy;
    int color;

    private void source(float x,float y,float level,int tint){
        dx=x;dy=y;energy=level;color=tint;
    }
    private static float unit(float x){return Math.max(0,Math.min(1,x));}
    private static float smooth(float x){x=unit(x);return x*x*(3-2*x);}
    private static float sin(double x){return (float)Math.sin(x);}
    private static float exp(double x){return (float)Math.exp(x);}
    private static float band(float x,float sharpness){return exp(-x*x*sharpness);}
    private static float molten(int rgb){
        float r=(rgb>>16&255)/255f,g=(rgb>>8&255)/255f,b=(rgb&255)/255f;
        return smooth((r-Math.max(b,g*.42f)-.12f)/.5f);
    }
    // Both the reflected material and the alpha mask are bounded 128-square maps.
    private static int texel(int[] map,float x,float y){
        return map[Math.round(unit(y)*127)*128+Math.round(unit(x)*127)];
    }
    private static float heat(int[] map,float x,float y){
        float px=unit(x)*127,py=unit(y)*127;
        int left=(int)px,top=(int)py,right=Math.min(127,left+1),bottom=Math.min(127,top+1);
        float a=molten(map[top*128+left]),b=molten(map[top*128+right]);
        float c=molten(map[bottom*128+left]),d=molten(map[bottom*128+right]);
        float upper=a+(b-a)*(px-left),lower=c+(d-c)*(px-left);
        return upper+(lower-upper)*(py-top);
    }
    void sample(int mode,float u,float v,float aspect,float t,float tx,float ty,float waterLight,int[] material){
        float x=(.5f-u)*Math.min(1,aspect),y=(.5f-v)*Math.min(1,1/aspect);
        switch(mode){
            case 0: source(x+.18f,y-.02f,.53f,0xFFFFBE85);break; // Sunset over the lake
            case 1: source(x-.54f,y-.35f,.30f,0xFFC2EEEC);break; // Chamber, for fixed shortcuts
            case 2: source(-.85f,-.65f,.30f,0xFFDBEBFF);break; // Planet's sun
            case 3: case 6:{
                float wave=sin(14*u+v*8+t*.43+sin(v*13-t*.33));
                float focus=wave*wave;focus*=focus;
                source(x-.25f+.14f*wave,-.75f,.13f+waterLight*focus*(mode==3?.54f:.38f),mode==3?0xFF90EAD8:0xFF9EDBFF);
                break;
            }
            case 4: source(-.57f+sin(t*.15+u*3)*.20f,-.82f,.60f,0xFFBBE7FF);break;
            case 5:{
                float qx=.5f+(u-.5f)*Math.min(1,aspect/1.25f)*.8f+tx*.02f;
                float qy=.5f+(.5f-v)*Math.min(1,1.25f/aspect)*.8f+ty*.02f;
                qx+=sin(qy*5+t*.16)*.035f+sin(t*.07)*.025f;
                qy+=sin(qx*8-t*.12)*.025f+sin(qx*21+t*.20)*.007f;
                int curtain=texel(material,qx,1-qy);
                float green=(curtain>>8&255)/255f;
                source(x+sin(t*.16)*.2f,-.75f,.14f+green*.63f*(1-.65f*smooth((v-.5f)*3)),0xFF90FFA5);
                break;
            }
            case 7: source(x+.36f,-.76f,.45f,0xFFF7D4A9);break;
            case 8: source(-.60f,-.80f,.44f+.15f*band(sin(4*u+2*v+t*.22),9),0xFFBCF3FF);break;
            case 9: lava(u,v,aspect,t,tx,ty,material);break;
            case 10: source(-.85f,-.4f,.12f,0xFFB5C2CF);break; // Starlight
            case SceneCatalog.RAIN:{
                float width=Math.max(1,aspect),height=Math.max(1,1/aspect);
                float cx=(.76f-u)*width+.058f*tx;
                float cy=(1-v)*height-Math.min(.175f,.12f*height)-.1216f-.024f*ty;
                float flame=exp(-12*(cx*cx+cy*cy));
                float flicker=.55f*sin(t*3.4)+.29f*sin(t*5.7)+.16f*sin(t*8.3);
                source((1-flame)*(x-.32f)+flame*cx,(1-flame)*(-.65f)+flame*cy,
                        .23f+flame*(.43f+.03f*flicker),
                        SceneLight.blend(0xFFC7E4ED,0xFFFFBD83,Math.round(flame*12)/12f));
                break;
            }
            case SceneCatalog.DEW_WEB: source(-.52f,-.81f,.35f,0xFFE3EDCC);break;
            case SceneCatalog.CANOPY: canopy(u,v,aspect,t,tx,ty,material);break;
            case SceneCatalog.MOVEMENT: source(-.48f+tx*.16f,-.78f,.52f,0xFFFFDBA4);break;
            case SceneCatalog.STORM: source(x-.29f,-.73f,.17f,0xFFBCCAE1);break; // Bolt is drawn separately
            case SceneCatalog.FIREFLIES: source(x+.12f,y+.02f,.20f,0xFFE8D1A0);break; // Distant bayou sky
            case SceneCatalog.DUNES:{
                float dusk=(float)(.5-.5*Math.cos(t*(Math.PI/300)));
                source(-.94f,-.18f,.56f-.27f*dusk,SceneLight.blend(0xFFFFC788,0xFF9FB5DD,Math.round(dusk*24)/24f));
                break;
            }
            case SceneCatalog.OIL:{
                float sheen=.5f+.5f*sin(5*u+9*v+tx*1.3f-ty*.7f+t*.12);
                source(x-.43f,y-.6f,.28f+.18f*sheen,SceneLight.blend(0xFF8CEBDF,0xFFD5A4EC,Math.round(sheen*16)/16f));
                break;
            }
            case SceneCatalog.WILDFLOWERS:{
                float cycle=(t+3)%57,opening=smooth((cycle-7)/6)*(1-smooth((cycle-19)/9));
                float axis=(u-.5f)*Math.max(1,aspect)+(.5f-v)*Math.max(1,1/aspect)*.38f+.025f*sin(t*.14)-tx*.018f;
                float stripe=(axis+.26f)/(.75f+.38f*v);
                float rays=.65f*band(stripe,38)+.60f*band(stripe+.14f,780)+.49f*band(stripe-.18f,310);
                source(-.38f,-.9f,.34f+.62f*unit(rays)*opening*(1-.68f*v),0xFFFFD59A);
                break;
            }
            default: source(-.5f,-.8f,0,0xFFFFFFFF);
        }
    }
    private void lava(float u,float v,float aspect,float t,float tx,float ty,int[] image){
        float qx=.5f+(u-.5f)*Math.min(1,aspect/(2f/3f))*.8f+tx*.015f;
        float qy=.5f+(v-.5f)*Math.min(1,(2f/3f)/aspect)*.8f-ty*.015f;
        // Follow the shader's short parallax march over the cooler basalt.
        for(int i=0;i<3;i++){
            int rock=texel(image,qx,qy);
            float luma=((rock>>16&255)*.21f+(rock>>8&255)*.72f+(rock&255)*.07f)/255f;
            float h=(1-molten(rock))*.65f+luma*.15f;
            qx+=tx*h*.009f;qy-=ty*h*.009f;
        }
        float center=heat(image,qx,qy),left=heat(image,qx-.06f,qy),right=heat(image,qx+.06f,qy);
        float top=heat(image,qx,qy-.04f),bottom=heat(image,qx,qy+.04f);
        float nearby=(left+right+top+bottom)*.25f;
        float pulse=.92f+.08f*sin(t*.54+(1-qy)*12);
        source(right-left+.09f,bottom-top+.22f,(.08f+.59f*center+.28f*nearby)*pulse,
                SceneLight.blend(0xFFFF732F,0xFFFFCC6E,Math.round(center*8)/8f));
    }
    private void canopy(float u,float v,float aspect,float t,float tx,float ty,int[] tree){
        float w=Math.min(1,aspect),h=Math.min(1,1/aspect);
        float qx=.54f+.075f*(1-w)+(u-.5f)*.88f*w,qy=.5f+.25f*(1-h)+(.5f-v)*.88f*h;
        float ray=qx-.48f*qy-.095f*tx+.016f*sin(t*.18);
        float beam=(float)Math.pow(.5+.5*Math.cos(ray*43+Math.sin(ray*71)),5);
        float fx=.86f*Math.min(1,aspect/(2f/3f)),fy=.86f*Math.min(1,(2f/3f)/aspect);
        float treeX=.065f+(u-tx*.055f/Math.max(1,aspect))*fx;
        float treeY=.058f+.07f*(1-fy)+(v+ty*.055f/Math.max(1,1/aspect))*fy;
        float opening=1-(texel(tree,treeX,treeY)>>>24)/255f;
        source(.670f-qx,qy-.751f,.11f+opening*(.16f+.70f*beam),0xFFFFDD9B);
    }
}
