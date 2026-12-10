// SceneSurface builds one GLES2 variant per scene, keeping the other environments off the GPU path.
precision highp float;
uniform sampler2D backdrop, wildlife;
uniform vec2 resolution, tilt;
uniform float t; // Ambient clock. Held at zero when ambient motion is off.
uniform float touchAge;
uniform vec2 touchPoint;
uniform vec3 drops[10]; // UV center and physical radius (units of the short screen side).
const float PI=3.14159265, TAU=6.28318531;

float hash(vec2 p) {
    vec3 q=fract(vec3(p.xyx)*vec3(.1031,.1030,.0973));
    q+=dot(q,q.yzx+33.33);
    return fract((q.x+q.y)*q.z);
}
float noise(vec2 p) {
    vec2 i=floor(p), f=fract(p); f=f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.0),f.x),f.y);
}
mat2 rot(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}
vec2 extent(){return resolution/min(resolution.x,resolution.y);}
vec2 crop(vec2 uv){return .5+(uv-.5)*resolution/max(resolution.x,resolution.y)*.88;}
vec3 photo(vec2 q){return texture2D(backdrop,vec2(q.x,1.0-q.y)).rgb;}
vec3 softPhoto(vec2 q,float r){
    return (photo(q)*2.0+photo(q+vec2(r,r))+photo(q-vec2(r,r))
          +photo(q+vec2(r,-r))+photo(q-vec2(r,-r)))/6.0;
}
float segment(vec2 p,vec2 a,vec2 b){
    vec2 v=b-a;return length(p-a-v*clamp(dot(p-a,v)/max(dot(v,v),.0000001),0.0,1.0));
}
float line(float d,float width){float aa=1.0/min(resolution.x,resolution.y);return 1.0-smoothstep(width,width+aa,d);}

// Isolated foreground photographs share a two-by-two atlas, in bitmap (top-down) order.
vec4 life(vec2 uv,vec2 tile){
    if(min(uv.x,uv.y)<0.0 || max(uv.x,uv.y)>1.0)return vec4(0);
    return texture2D(wildlife,(tile+clamp(vec2(uv.x,1.0-uv.y),.002,.998))*.5);
}

#if SCENE == 11
vec3 bead(vec3 base,vec2 n,vec2 center){
    float d=dot(n,n);
    if(d>=1.0)return base;
    float z=sqrt(max(0.0,1.0-d));
    vec3 normal=vec3(n,z);
    // A bead acts as a small convex lens: the garden is inverted on BOTH axes.
    vec3 refracted=photo(mix(vec2(.5),center,.25)-n*.41+tilt*.032);
    vec3 light=normalize(vec3(-.46,.69,.69)+vec3(tilt*.32,0));
    float rim=pow(1.0-z,3.0);
    vec3 glass=refracted*(.82+.15*z)+vec3(.31,.39,.40)*rim;
    glass+=vec3(1.0,.98,.86)*pow(max(dot(normal,light),0.0),48.0);
    return mix(base,glass,1.0-smoothstep(.89,1.0,d));
}
#endif

#if SCENE == 11
uniform sampler2D sill, beadMap, waterFilm;

#include "drizzle.glsl"

float outdoorStreak(vec2 physical,float depth,float density,float phase){
    float fall=.15+.58*depth, gust=.43*t+phase;
    vec2 field=(physical-tilt*mix(.009,.022,depth)-drizzleDrift(fall,gust,t))*density;
    vec2 cell=floor(field);
    vec2 offset=vec2(hash(cell+phase),hash(cell.yx+phase+17.0));
    vec2 p=(fract(field)-mix(vec2(.13),vec2(.87),offset))/density;
    vec2 velocity=drizzleVelocity(fall,gust);
    float pixel=1.0/min(resolution.x,resolution.y);
    float trail=max(2.1*pixel,.0018+.023*length(velocity));
    float width=max(.85*pixel,mix(.0010,.0028,depth))/trail;
    return drizzleExposure(p/trail,normalize(velocity),width)*mix(.21,.52,offset.y);
}

vec3 outsideWindow(vec3 forest,vec2 uv){
    vec2 p=uv*extent(),air=p-tilt*.015;
    float bank=.5+.5*sin(4.1*air.x+5.0*air.y-.42*t+.65*sin(air.y*4.0));
    float wisps=noise(air*vec2(2.9,6.3)-vec2(.16,-.05)*t);
    vec3 haze=mix(forest,vec3(.77,.84,.86),(.035+.20*bank)*smoothstep(.14,.83,wisps));
    float farRain=outdoorStreak(p,.24,13.4,.27);
    float nearRain=outdoorStreak(p,.82,7.5,1.08);
    return mix(haze,vec3(.87,.92,.93),1.0-(1.0-farRain)*(1.0-nearRain));
}

vec3 windowsill(vec3 col,vec2 uv){
    // Anchor the photograph to the short side so the candle keeps its shape in landscape.
    vec2 near=vec2(uv.x-.76,uv.y)*extent()-tilt*vec2(.058,.024);
    float shelfY=min(.175,.12*extent().y);
    vec2 pixel=vec2(1120.0,782.0)+vec2(near.x,shelfY-near.y)/.00080;
    if(pixel.y<520.0)return col;
    float flicker=.55*sin(t*3.4)+.29*sin(t*5.7)+.16*sin(t*8.3);
    // Flex the flame about its wick. The glass holder and its contact shadow stay planted.
    vec2 flame=pixel-vec2(1120,630);
    float warm=exp(-dot(flame,flame)/9900.0);
    col+=vec3(.088,.041,.009)*warm*(.94+.06*flicker);
    float tip=(1.0-smoothstep(567.0,645.0,pixel.y))* (1.0-smoothstep(12.0,30.0,abs(flame.x)));
    pixel.x-=tip*flicker*5.0;
    pixel.y+=tip*flicker*2.5;
    if(pixel.x<0.0)pixel.x=abs(mod(pixel.x+320.0,640.0)-320.0);
    if(pixel.x>1536.0)pixel.x=1536.0-abs(mod(pixel.x-1536.0+100.0,200.0)-100.0);
    vec4 wood=texture2D(sill,clamp((pixel-vec2(0,520))/vec2(1536,504),.001,.999));
    wood.rgb*=1.0+.07*flicker*warm;
    return mix(col,wood.rgb,wood.a);
}

vec3 environment(vec2 uv,vec2 p){
    vec2 q=crop(uv)+tilt*.011;
    float focus=clamp(.5+tilt.y*.5,0.0,1.0);
    vec3 col=outsideWindow(softPhoto(q,.003+.013*abs(q.y-focus)),uv);
    // Mobile drops, condensation and old tracks all live on the SAME pane.
    vec2 pane=uv-tilt*.024/extent();
    vec2 physical=pane*extent();
    vec2 filmSize=floor(extent()*224.0+.5);
    vec2 filmUV=physical*224.0/filmSize;
    if(min(filmUV.x,filmUV.y)>0.0 && max(filmUV.x,filmUV.y)<1.0){
        vec2 texel=1.0/filmSize;
        float wet=texture2D(waterFilm,filmUV).r;
        vec2 slope=vec2(texture2D(waterFilm,filmUV+vec2(texel.x,0)).r-texture2D(waterFilm,filmUV-vec2(texel.x,0)).r,
                        texture2D(waterFilm,filmUV+vec2(0,texel.y)).r-texture2D(waterFilm,filmUV-vec2(0,texel.y)).r);
        // A thin clear ribbon bends the pine image and catches daylight on its raised edge.
        if(wet>0.0)col=mix(col,outsideWindow(photo(q+slope*.016),uv+slope*.016),wet*.57);
        float edge=dot(slope,normalize(vec2(-.87,.36)+tilt*.15));
        col=col*(1.0-.24*max(-edge,0.0))+vec3(.35,.41,.43)*max(edge,0.0);
    }
    vec2 grid=physical*34.0+3.0;
    vec2 cells=ceil(extent()*34.0)+6.0;
    vec3 pin=texture2D(beadMap,(floor(grid)+.5)/cells).rgb;
    if(pin.b>.001)col=bead(col,(fract(grid)-pin.rg)/pin.b,q);
    for(int i=0;i<10;i++){
        vec2 center=drops[i].xy;
        vec2 n=(pane-center)*extent()/drops[i].z;
        n.x+=clamp(n.y,-1.0,1.0)*tilt.x*.18;
        n.y*=.79;
        col=bead(col,n,crop(center));
    }
    return windowsill(col,uv);
}
#elif SCENE == 12
// Separable cubic B-spline reconstruction with four hardware-linear samples.
vec3 canopyPhoto(vec2 uv){
    vec2 dims=vec2(1254.0,1254.0);
    vec2 xy=vec2(uv.x,1.0-uv.y)*dims-.5;
    vec2 f=fract(xy), g=1.0-f;
    vec2 a=g*g*g/6.0, b=(3.0*f*f*f-6.0*f*f+4.0)/6.0;
    vec2 c=(-3.0*f*f*f+3.0*f*f+3.0*f+1.0)/6.0, d=f*f*f/6.0;
    vec2 lo=(floor(xy)-.5+b/(a+b))/dims;
    vec2 hi=(floor(xy)+1.5+d/(c+d))/dims;
    vec2 w=c+d;
    return mix(mix(texture2D(backdrop,lo).rgb,texture2D(backdrop,vec2(hi.x,lo.y)).rgb,w.x),
               mix(texture2D(backdrop,vec2(lo.x,hi.y)).rgb,texture2D(backdrop,hi).rgb,w.x),w.y);
}
vec3 environment(vec2 uv,vec2 p){
    // Favor the overhanging leaves in both orientations. The clearing stays behind the silk.
    vec2 framing=.94*sqrt(resolution/max(resolution.x,resolution.y));
    vec2 foliageUV=vec2(.50,.97)+(uv-vec2(.50,1.0))*framing;
    float canopy=smoothstep(.60,.94,foliageUV.y);
    foliageUV-=tilt*mix(.006,.021,canopy)/extent();
    foliageUV.x+=.0028*canopy*sin(t*.72+foliageUV.y*8.0);
    vec3 garden=canopyPhoto(foliageUV)*vec3(.80,.84,.77);
    // Backlit drifting moisture sits between the distant garden and the elm.
    vec2 air=uv*extent()-tilt*.018;
    float bank=.5+.5*sin(4.1*air.x+5.0*air.y-.42*t+.65*sin(air.y*4.0));
    vec2 drift=air*vec2(2.9,6.3)-vec2(.16,-.05)*t;
    float wisps=.68*noise(drift)+.32*noise(drift*2.2+3.4);
    float density=(.045+.29*bank)*smoothstep(.14,.83,wisps);
    garden=mix(garden,vec3(.78,.83,.76),density);
    // The twig attachment points and silk share the foreground parallax transform.
    vec2 branchUV=uv-tilt*.032/extent();
    vec4 elm=texture2D(wildlife,clamp(vec2(branchUV.x,1.0-branchUV.y),.001,.999));
    return mix(garden,elm.rgb*.87,elm.a);
}
#elif SCENE == 13
uniform sampler2D mapleTree, mapleLeaves, fern;
uniform vec4 leafPose[4];
uniform vec2 leafSurface[4];

vec3 environment(vec2 uv,vec2 p){
    vec2 screenCrop=resolution/max(resolution.x,resolution.y);
    // Keep the photographed solar disk inside the clearing in both orientations.
    vec2 q=crop(uv)+vec2(.04+.075*(1.0-screenCrop.x),.25*(1.0-screenCrop.y));
    vec2 sun=vec2(.670,.751);
    float foreground=max(1.0-smoothstep(.14,.29,q.x),1.0-smoothstep(.13,.58,q.y));
    vec2 forest=q+tilt*mix(.007,.024,foreground);
    vec3 col=mix(softPhoto(forest,.0015),photo(forest),foreground);
    vec2 toSun=forest-sun;
    col+=vec3(.17,.102,.036)*exp(-dot(toSun,toSun)*890.0);
    float ray=q.x-.48*q.y-tilt.x*.095+sin(t*.18)*.016;
    float shafts=pow(.5+.5*cos(ray*43.0+sin(ray*71.0)),5.0);
    col+=vec3(.066,.045,.018)*shafts*(1.0-.75*foreground);
    vec2 dust=(p-tilt*.04-vec2(t*.004,t*.006))*27.0;
    vec2 cell=floor(dust),n=fract(dust)-.2-.6*vec2(hash(cell),hash(cell+6.0));
    col+=.02*vec3(.68,.55,.28)*(1.0-smoothstep(.018,.085,length(n)))*step(.80,hash(cell+8.0));
    // Visits are separated by 135–165 seconds, with every sixteenth visit paired.
    float visit=floor(t/150.0);
    float flight=t-visit*150.0-30.0-15.0*hash(vec2(visit,19.0));
    float seed=hash(vec2(visit,4.0));
    float direction=seed<.5?1.0:-1.0;
    float route=floor(hash(vec2(visit,8.0))*4.0);
    float duration=23.0+7.0*hash(vec2(visit,9.0));
    float progress=clamp(flight/duration,0.0,1.0);
    vec2 center=vec2(.5+direction*(progress-.5)*1.35,
        .62+.18*sin(progress*PI+seed*TAU)-.19*progress+.035*sin(flight*.8));
    if(route==1.0)center.y+=.16*sin(progress*TAU);
    if(route==2.0)center.y=.98-.76*progress+.08*sin(progress*TAU);
    if(route==3.0)center.y=.23+.52*sin(progress*PI);
    // Reserve a landing phase for single visits. Anchor coordinates will be
    // calibrated against the actual foreground photographs before release.
    bool restingVisit=mod(visit+1.0,16.0)!=0.0 && hash(vec2(visit,32.0))<.30;
    float rest=0.0;
    if(restingVisit){
        // Perches measured in the source photographs, not fixed screen coordinates.
        float choice=floor(hash(vec2(visit,33.0))*6.0);
        float aspect=resolution.x/resolution.y;
        vec2 fit=.86*min(vec2(1),vec2(aspect/(2.0/3.0),(2.0/3.0)/aspect));
        vec2 anchor=vec2(.34,.156);
        if(choice==1.0)anchor=vec2(.49,.137);
        if(choice==2.0)anchor=vec2(.63,.115);
        vec2 mapped=(anchor-vec2(.065,.058+.07*(1.0-fit.y)))/fit;
        vec2 perch=vec2(mapped.x,1.0-mapped.y)+tilt*.055/extent();
        if(choice>=3.0 || min(perch.x,perch.y)<.07 || max(perch.x,perch.y)>.93){
            vec2 frond=vec2(.29,.82);
            if(choice==4.0)frond=vec2(.67,.91);
            if(choice==5.0)frond=vec2(.24,.52);
            frond.x-=.012*sin(t*.65+frond.y*3.0)*frond.y;
            perch=vec2(.70,.13)+((frond-.5)*vec2(.69,.52)+tilt*.075)/extent();
        }
        // Cancel the flight renderer's own parallax while attached to the perch.
        perch-=tilt*.05/extent();
        perch.y+=.018/extent().y;
        vec2 entry=vec2(.5-direction*.65,.70);
        vec2 exitPoint=vec2(.5+direction*.65,.58);
        center=mix(entry,perch,smoothstep(0.0,.32,progress));
        center=mix(center,exitPoint,smoothstep(.68,1.0,progress));
        rest=smoothstep(.26,.32,progress)*(1.0-smoothstep(.68,.74,progress));
        center.y+=.045*sin(progress*TAU*3.0)*(1.0-rest);
    }
    float depth=mix(1.0,.30,smoothstep(restingVisit?.74:.35,1.0,progress));
    // The sharp photographic bark and branches occlude the butterfly and distant sunlight.
    float aspect=resolution.x/resolution.y, treeAspect=2.0/3.0;
    vec2 fit=.86*min(vec2(1),vec2(aspect/treeAspect,treeAspect/aspect));
    vec2 treeUV=vec2(.065,.058+.07*(1.0-fit.y))+vec2(uv.x,1.0-uv.y)*fit;
    treeUV-=vec2(tilt.x,-tilt.y)*.055*fit/extent();
    vec4 tree=texture2D(mapleTree,clamp(treeUV,.001,.999));


    float foregroundAlpha=0.0;
    for(int i=0;i<4;i++){
        if(i==2){
            col=mix(col,tree.rgb,tree.a);
            foregroundAlpha=tree.a;
            vec2 fernUV=(uv-vec2(.70,.13))*extent()/vec2(.69,.52)+.5;
            fernUV-=tilt*.075/vec2(.69,.52);
            fernUV.x+=.012*sin(t*.65+fernUV.y*3.0)*clamp(fernUV.y,0.0,1.0);
            if(min(fernUV.x,fernUV.y)>0.0 && max(fernUV.x,fernUV.y)<1.0){
                vec4 frond=texture2D(fern,vec2(fernUV.x,1.0-fernUV.y));
                col=mix(col,frond.rgb*(.91+.09*shafts),frond.a);
                foregroundAlpha=1.0-(1.0-foregroundAlpha)*(1.0-frond.a);
            }
        }
        vec4 pose=leafPose[i];
        vec2 surface=leafSurface[i];
        vec2 local=rot(-pose.w)*((uv-pose.xy)*extent());
        vec2 leafUV=local/(pose.z*vec2(surface.x,1.0))+.5;
        if(min(leafUV.x,leafUV.y)>0.0 && max(leafUV.x,leafUV.y)<1.0){
            vec2 tile=vec2(mod(surface.y,3.0),floor(surface.y/3.0));
            vec2 atlasUV=(tile+clamp(vec2(leafUV.x,1.0-leafUV.y),.002,.998))/vec2(3,2);
            vec4 leaf=texture2D(mapleLeaves,atlasUV);
            float light=.85+.12*surface.x+.10*shafts;
            col=mix(col,leaf.rgb*light,leaf.a);
        }
    }
    if(flight>=0.0 && flight<duration){
        for(int k=0;k<2;k++){
            if(k==0 || mod(visit+1.0,16.0)==0.0){
                float companion=float(k);
                vec2 orbit=vec2(cos(flight*.65+companion*PI),sin(flight*.65+companion*PI))*.065;
                vec2 position=center;
                if(mod(visit+1.0,16.0)==0.0)position+=orbit/extent();
                vec2 b=(uv-position)*extent()-tilt*.05*depth;
                vec2 flightPose=rot(direction*(-.25+.22*sin(flight*.9+companion))*(1.0-rest))*b;
                float wingBeat=abs(sin(flight*6.0+companion*2.1));
                wingBeat=mix(wingBeat,.15+.65*pow(max(0.0,sin(flight*1.1)),12.0),rest);
                float wingspan=(.035+.064*wingBeat)*depth;
                vec2 wingUV=flightPose/vec2(wingspan,.080*depth)+.5;
                float species=mod(floor(hash(vec2(visit,45.0))*16.0)+companion*7.0,16.0);
                vec2 tile=vec2(mod(species,4.0),floor(species/4.0));
                vec4 butterfly=vec4(0.0);
                if(min(wingUV.x,wingUV.y)>0.0 && max(wingUV.x,wingUV.y)<1.0)
                    {
                    // The source sheet is 1024 x 683, with uneven row spacing.
                    // Sample measured row interiors rather than equal quarters.
                    float top=8.0, bottom=163.0;
                    if(tile.y==1.0){top=174.0;bottom=330.0;}
                    if(tile.y==2.0){top=336.0;bottom=491.0;}
                    if(tile.y==3.0){top=500.0;bottom=674.0;}
                    vec2 pixel=vec2(tile.x*256.0+4.0+wingUV.x*248.0,
                        mix(top,bottom,1.0-wingUV.y));
                    butterfly=texture2D(wildlife,pixel/vec2(1024.0,683.0));
                    vec2 edge=min(wingUV,1.0-wingUV);
                    butterfly.a*=smoothstep(0.0,.018,min(edge.x,edge.y));
                }
                float fade=smoothstep(0.0,2.0,flight)*(1.0-smoothstep(duration-1.0,duration,flight));
                col=mix(col,butterfly.rgb*.86,butterfly.a*fade*(1.0-foregroundAlpha*step(depth,.70)));
            }
        }
    }
    return col;
}
#elif SCENE == 14
uniform sampler2D leatherMap;
uniform float dialTime; // Local seconds since twelve. Independent of ambient motion.
const vec3 brass=vec3(.79,.57,.27), nickel=vec3(.69,.74,.75), blueSteel=vec3(.18,.27,.34);
float coverage(float d){
    float aa=.9/min(resolution.x,resolution.y);
    return 1.0-smoothstep(-aa,aa,d);
}
float ringDist(vec2 q,float r,float w){return abs(length(q)-r)-w;}
vec3 metal(vec2 q,vec3 tint,float orientation){
    vec2 light=normalize(vec2(-.61,.79)+tilt*.38);
    float angular=dot(vec2(cos(orientation),sin(orientation)),light);
    float reflection=.50+.30*angular+.51*pow(abs(angular),10.0);
    float brush=.026*sin(dot(q,vec2(.31,.95))*1620.0)+.018*sin(q.y*761.0);
    return tint*(reflection+brush)+vec3(.12)*pow(max(angular,0.0),22.0);
}
vec3 finish(vec3 col,vec2 q,float d,vec3 tint,float angle,float bevel){
    vec3 face=metal(q,tint,angle);
    float rim=1.0-smoothstep(.0,bevel,-d);
    vec3 edge=metal(q,tint,angle+.64)*1.32;
    return mix(col,mix(face,edge,rim),coverage(d));
}
vec3 setting(vec3 col,vec2 q,float r,bool ruby){
    float len=length(q);
    if(len>r+.005)return col;
    float angle=atan(q.y,q.x);
    col=finish(col,q,len-r,brass,angle+.4,.003);
    if(ruby){
        vec2 n=q/(.68*r);
        float z=sqrt(max(0.0,1.0-dot(n,n)));
        vec2 lit=vec2(-.32,.42)+tilt*.14;
        vec3 stone=mix(vec3(.14,.012,.045),vec3(.80,.075,.27),z*(.55-.35*n.y));
        stone+=vec3(.99,.82,.85)*exp(-20.0*dot(n-lit,n-lit));
        col=mix(col,stone,coverage(len-.69*r));
        return mix(col,vec3(.13,.065,.09),coverage(len-.16*r));
    }
    col=finish(col,q,len-.83*r,blueSteel,angle-.8,.002);
    return mix(col,vec3(.035,.043,.05),coverage(segment(q,vec2(-.58,-.28)*r,vec2(.58,.28)*r)-.0018));
}
float gearCut(vec2 q,float pitch,float teeth,float phase,float spokes){
    float r=length(q),a=atan(q.y,q.x)-phase;
    float flank=clamp(cos(a*teeth)*1.65,-1.0,1.0);
    float perimeter=pitch+.0056*flank;
    float arm=abs(sin(a*spokes*.5))*r*2.0/spokes-.0045;
    return max(r-perimeter,min(min(.79*pitch-r,r-.22*pitch),arm));
}
vec3 wheel(vec3 col,vec2 q,float teeth,float phase,float spokes,vec3 tint){
    float radius=.0059*teeth;
    if(length(q)>radius+.028)return col;
    vec2 shadow=vec2(.009,-.012)+tilt*.003;
    float sd=gearCut(q-shadow,radius,teeth,phase,spokes);
    col*=.69+.31*smoothstep(-.001,.009,sd);
    float a=atan(q.y,q.x);
    float d=gearCut(q,radius,teeth,phase,spokes);
    col=finish(col,q,d,tint,a+.14*sin(length(q)*830.0),.0032);
    float lip=coverage(ringDist(q,.867*radius,.0009));
    return mix(col,metal(q,tint,a+.6)*1.20,lip);
}
// Tooth maxima on one wheel align with gaps on its mate along their fixed line of centers.
float mateAngle(float driver,float n,float m,vec2 axleDelta){
    float bearing=atan(axleDelta.y,axleDelta.x);
    return bearing+PI+((bearing-driver)*n-PI)/m;
}
vec2 bridgeProfile(vec2 q,vec2 c1,vec2 c2,float bend){
    vec2 v=c2-c1;
    float along=clamp(dot(q-c1,v)/dot(v,v),0.0,1.0);
    vec2 normal=normalize(vec2(-v.y,v.x));
    vec2 center=c1+v*along+normal*(4.0*bend*along*(1.0-along));
    return vec2(length(q-center)-mix(.026,.017,sin(PI*along)),along);
}
vec3 bridge(vec3 col,vec2 q,vec2 c1,vec2 c2,float bend){
    float shadow=bridgeProfile(q-vec2(.008,-.013)-tilt*.003,c1,c2,bend).x;
    col*=.49+.51*smoothstep(-.004,.008,shadow);
    vec2 profile=bridgeProfile(q,c1,c2,bend);
    return finish(col,q,profile.x,nickel,.65+1.3*profile.y+.14*sin(q.y*380.),.0037);
}
float balanceMetal(vec2 q,float phase){
    float r=length(q),a=atan(q.y,q.x)-phase;
    return min(ringDist(q,.136,.0085),min(abs(sin(1.5*a))*r/1.5-.0042,r-.020));
}
vec3 balance(vec3 col,vec2 q,float phase){
    if(length(q)>.166)return col;
    float a=atan(q.y,q.x),r=length(q);
    float sd=balanceMetal(q-vec2(.009,-.013),phase);
    col*=.60+.40*smoothstep(-.001,.008,sd);
    col=finish(col,q,length(q)-.045,blueSteel,a,.004);
    vec2 impulse=q-rot(phase)*vec2(-.029,-.031);
    col=mix(col,vec3(.72,.12,.24),coverage(length(impulse)-.006));
    col=finish(col,q,balanceMetal(q,phase),brass,a+.3,.0027);
    // Rim weights share the balance angle. The hairspring winds more at its inner collet.
    float weight=length(vec2(r-.135,sin((a-phase)*4.0)*r*.25))-.0040;
    col=finish(col,q,weight,nickel,a,.002);
    float wind=phase*(1.0-smoothstep(.013,.102,r));
    float coil=abs(fract(r/.0125-(a-wind)/TAU+.5)-.5)*.0125;
    if(r>.014 && r<.102)col=finish(col,q,coil-.00125,nickel,a+.55,.001);
    return col;
}
vec3 hand(vec3 col,vec2 q,float turns,float tip,float width,vec3 tint){
    // Zero points at twelve. Face coordinates increase upward and the dial advances clockwise.
    vec2 local=rot(turns*TAU)*q;
    float breadth=width*mix(1.0,.12,clamp((local.y-.012)/(tip-.012),0.0,1.0));
    float d=max(abs(local.x)-breadth,max(local.y-tip,-.023-local.y));
    vec3 facet=tint*mix(.62,1.16,smoothstep(-.0009,.0009,local.x));
    return mix(col,facet,coverage(d));
}
vec3 dial(vec3 col,vec2 q){
    const float r=.241;
    float len=length(q),a=atan(q.y,q.x);
    if(len>r+.025)return col;
    col*=.60+.40*smoothstep(r-.006,r+.01,length(q-vec2(.007,-.011)));
    col=finish(col,q,len-r,brass,a,.006);
    col=finish(col,q,len-(r-.006),nickel,a+PI,.004);
    vec3 printColor=texture2D(wildlife,.5+vec2(q.x,-q.y)/(2.0*(r-.012))).rgb;
    col=mix(col,printColor,coverage(len-(r-.012)));
    if(len<r-.02){
        float tick=floor(dialTime);
        float h=tick/43200.0,m=mod(tick,3600.0)/3600.0,s=mod(tick,60.0)/60.0;
        vec2 shadowPoint=q-vec2(.0035,-.006);
        col=hand(col,shadowPoint,h,.125,.009,col*.44);
        col=hand(col,shadowPoint,m,.184,.0065,col*.44);
        col=hand(col,q,h,.125,.009,vec3(.94,.84,.63));
        col=hand(col,q,m,.184,.0065,vec3(.96,.96,.85));
        vec2 local=rot(s*TAU)*q;
        float needle=segment(local,vec2(0,-.041),vec2(0,.199))-.0018;
        float counter=ringDist(local-vec2(0,-.045),.009,.0025);
        col=mix(col,vec3(.95,.36,.21),coverage(min(needle,counter)));
        col=finish(col,q,len-.012,brass,a,.0027);
        col=finish(col,q,len-.005,nickel,a,.002);
    }
    return col;
}
// A six-dye rotation divides both halves of the local day into equal quarter hours.
vec3 strapDye(float quarter){
    float n=mod(quarter,6.0);
    if(n<1.0)return vec3(.41,.20,.103); // cognac
    if(n<2.0)return vec3(.124,.236,.175); // forest
    if(n<3.0)return vec3(.336,.10,.123); // oxblood
    if(n<4.0)return vec3(.11,.175,.266); // midnight blue
    if(n<5.0)return vec3(.49,.325,.176); // saddle tan
    return vec3(.18,.175,.169); // charcoal
}
vec3 hideFinish(vec2 q,vec3 dye,float crown){
    // R is scanned grain intensity, GB are its prefiltered slopes. Mirror at tile bounds.
    vec2 tile=q*vec2(1.81,1.97)+vec2(.51,.47);
    vec2 f=fract(tile*.5)*2.0;
    vec3 grain=texture2D(leatherMap,1.0-abs(f-1.0)).rgb;
    vec2 slope=(grain.gb-.5)*sign(1.0-f);
    vec3 normal=normalize(vec3(crown+slope.x*.63,slope.y*.63,1.0));
    vec3 light=normalize(vec3(-.57,.55,.89)+vec3(tilt*.24,0.0));
    float sheen=pow(max(dot(normal,normalize(light+vec3(0,0,1))),0.0),19.0);
    return dye*(.48+.57*grain.r)*(.65+.50*max(dot(normal,light),0.0))+
        vec3(.105,.095,.085)*sheen*(.52+.55*grain.r);
}
float lugProfile(vec2 q,out float side,out float u){
    u=clamp((q.y-.54)/.225,0.0,1.0);
    float center=mix(.338,.275,u)-.009*sin(PI*u);
    float w=mix(.046,.020,u);
    side=(q.x-center)/w;
    // Rounded free end and a flared root milled from the case.
    return length(vec2(q.x-center,q.y-mix(.54,.765,u)))-w;
}
vec3 strapMount(vec2 p){
    vec2 q=abs(p);
    vec3 col=vec3(.046,.052,.057)*(.84+.28*noise(p*90.0));
    float halfWidth=mix(.249,.207,smoothstep(.72,1.27,q.y));
    float edge=q.x-halfWidth;
    float quarter=floor(dialTime/900.0);
    float fade=smoothstep(0.0,6.0,mod(dialTime,900.0));
    vec3 dye=mix(strapDye(quarter-1.0),strapDye(quarter),fade);
    // Light caught by the cylindrical spring bar through the small gaps beside the strap.
    float bar=segment(vec2(p.x,q.y),vec2(-.279,.732),vec2(.279,.732))-.009;
    float cylinder=clamp((q.y-.732)/.009,-1.0,1.0);
    float barLight=.38+.46*sqrt(max(0.0,1.0-cylinder*cylinder))
        +.32*exp(-24.0*(cylinder-.46)*(cylinder-.46));
    float collar=1.0-.42*(1.0-smoothstep(.001,.0027,abs(q.x-.253)));
    col=mix(col,nickel*barLight*collar,coverage(bar));
    if(edge<.018 && q.y>.59){
        float crown=sign(p.x)*(.21*q.x/halfWidth+.70*smoothstep(-.039,.0,edge));
        vec3 hide=hideFinish(p,dye,crown);
        float crease=exp(-abs(edge+.031)*430.0);
        hide*=1.0-.23*crease;
        // Saddler's angled stitch, recessed needle holes and short twisted waxed thread.
        float stitchY=mod(q.y+.012,.044)-.022;
        vec2 stitch=vec2(edge+.024,stitchY);
        float hole=length(stitch-vec2(.003,.015))-.0033;
        hide=mix(hide,hide*.29,coverage(hole));
        float thread=segment(stitch,vec2(-.003,-.014),vec2(.003,.015))-.0024;
        vec3 flax=mix(dye,vec3(.76,.64,.45),.48)*(.85+.14*cos(stitchY*1800.0));
        hide=mix(hide,flax,coverage(thread));
        hide=mix(hide,dye*.44+vec3(.025),smoothstep(-.006,-.002,edge));
        // The leather turns over the bar. A shallow crease separates the roll from the strap.
        float fold=q.y-.731-.005*crown*crown;
        hide*=1.0+.16*exp(-fold*fold/.00023)-.22*exp(-abs(fold-.032)*94.0);
        col=mix(col,hide,coverage(edge));
        // Raised keeper on the upper strap: its contact shadow follows the padded leather.
        vec2 loop=vec2(q.x-halfWidth-.008,abs(p.y-1.005)-.037);
        float keeper=length(max(loop,0.0))+min(max(loop.x,loop.y),0.0)-.004;
        col*=.70+.30*smoothstep(-.001,.014,abs(p.y-.998)-.039);
        vec3 loopHide=hideFinish(vec2(p.y+.37,p.x),dye,crown);
        float roll=(p.y-1.005)/.037;
        loopHide*=.82+.23*exp(-8.0*(roll-.53)*(roll-.53));
        col=mix(col,loopHide,coverage(keeper));
    }
    float side,u;
    float shadow=lugProfile(abs(p-vec2(.006,-.010)),side,u);
    col*=.54+.46*smoothstep(-.001,.012,shadow);
    float lug=lugProfile(q,side,u);
    if(lug<.003){
        float chamfer=smoothstep(.61,.89,abs(side));
        vec3 n=normalize(vec3(sign(p.x)*side*(.27+.85*chamfer),sign(p.y)*(.24+.36*u),1.0));
        vec3 view=normalize(vec3(tilt*.31,1.0));
        vec3 env=reflect(-view,n);
        // A broad softbox crosses the brushed face; the polished chamfer reflects a narrow strip.
        float softbox=exp(-5.0*pow(env.x+.35,2.0));
        float strip=exp(-38.0*pow(env.x+.34*env.y-.42,2.0));
        float brushing=.021*sin((q.x+.23*q.y)*1280.0);
        vec3 steel=nickel*(.32+.57*softbox+brushing*(1.0-chamfer));
        steel+=vec3(.65,.67,.69)*strip*(.33+.67*chamfer);
        col=mix(col,steel,coverage(lug));
    }
    return col;
}
vec3 environment(vec2 uv,vec2 p){
    float scale=mix(.79,1.0,smoothstep(.9,1.35,extent().y));
    p=(p-vec2(0.0,.024*extent().y))/scale;
    vec2 base=p-tilt*.009;
    float r=length(base),az=atan(base.y,base.x);
    vec2 strapCoords=resolution.x>resolution.y?vec2(-base.y,base.x):base;
    vec3 col=r>.62?strapMount(strapCoords):vec3(.06);
    if(r>.681)return col;
    col=finish(col,base,r-.679,nickel,az,.012);
    col=finish(col,base,r-.656,blueSteel,az+.9,.005);
    col=finish(col,base,r-.648,nickel,az+PI,.009);
    if(r>.630)return col;
    vec3 plate=photo(.5+base*.68);
    col=mix(col,plate*vec3(.70,.66,.61)+vec3(.023),coverage(r-.630));
    if(r>.623)return col;
    vec2 train=p-tilt*.026;
    vec2 A=vec2(-.180,-.269);
    vec2 B=A+.295*normalize(vec2(.99,.15));
    vec2 C=B+.2124*normalize(vec2(.67,.74));
    vec2 D=C+.2242*normalize(vec2(-.51,.86));
    vec2 E=D+vec2(.106,.242);
    float beats=2.0*t;
    float advance=floor(beats)+smoothstep(.0,.19,fract(beats));
    float phaseD=-advance*TAU/15.0, phaseC=mateAngle(phaseD,8.,30.,C-D);
    float phaseB=mateAngle(phaseC,10.,26.,B-C),phaseA=mateAngle(phaseB,10.,40.,A-B);
    col=wheel(col,train-A,40.,phaseA,5.,brass);
    col=wheel(col,train-B,10.,phaseB,5.,nickel);
    col=wheel(col,train-B,26.,phaseB,6.,nickel);
    col=wheel(col,train-C,10.,phaseC,5.,brass);
    col=wheel(col,train-C,30.,phaseC,5.,brass);
    col=wheel(col,train-D,8.,phaseD,4.,nickel);
    col=wheel(col,train-D,15.,phaseD,5.,blueSteel);
    // Fork rocks between the impulse pin and the next tooth of the escape wheel.
    vec2 F=D+vec2(.017,.117);
    float swing=sin(t*TAU);
    vec2 fork=rot(-.17*swing)*(train-F);
    float bar=segment(fork,vec2(0,-.009),vec2(.048,.092))-.005;
    float tine=segment(fork,vec2(.048,.092),vec2(.043,.109))-.003;
    tine=min(tine,segment(fork,vec2(.048,.092),vec2(.065,.101))-.003);
    float lever=segment(fork,vec2(-.045,-.043),vec2(.043,-.025))-.005;
    lever=min(lever,segment(fork,vec2(0),vec2(0,-.033))-.005);
    col=finish(col,fork,min(min(bar,tine),lever),nickel,1.15,.002);
    float pallets=min(length(fork-vec2(-.045,-.043)),length(fork-vec2(.043,-.025)))-.006;
    col=mix(col,vec3(.54,.06,.17),coverage(pallets));
    col=setting(col,train-F,.009,true);
    col=balance(col,train-E,1.48*swing);
    vec2 top=p-tilt*.030;
    // Curved brushed bridges sit on the bearings, casting shadows on the wheels below.
    col=bridge(col,top,A,B,-.064);
    col=setting(col,top-A,.021,false);
    col=setting(col,top-B,.018,true);
    col=setting(col,train-C,.018,true);
    col=setting(col,train-D,.013,true);
    vec2 mount=E+vec2(.134,.035);
    col=bridge(col,top,E,mount,.015);
    col=setting(col,top-mount,.017,false);
    col=setting(col,top-E,.018,true);
    col=dial(col,(p-tilt*.021-vec2(-.180,.236))/1.18);
    // Weak sapphire reflection crosses the metal as the phone tilts.
    float reflectBand=dot(p,vec2(.88,.48))-.34-dot(tilt,vec2(.16,.09));
    col+=vec3(.040,.055,.061)*exp(-35.0*reflectBand*reflectBand);
    return col;
}
#elif SCENE == 15
// Stable path seed, leader travel, channel intensity, diffuse cloud light.
uniform vec4 stormEvent, stormRoute;
uniform sampler2D stormSky, stormOverhang, stormFog;

// Wrap in an overlap between opposite ends of each photograph, keeping travel continuous.
const float stripPeriod=.82;
vec3 highClouds(vec2 uv){
    float x=mod(uv.x,stripPeriod);
    float y=1.0-uv.y;
    vec3 cloud=texture2D(stormSky,vec2(x,y)).rgb;
    if(x<.18)cloud=mix(texture2D(stormSky,vec2(x+stripPeriod,y)).rgb,cloud,smoothstep(0.0,.18,x));
    return cloud;
}
float stormMatte(float alpha){return clamp((alpha-64.0/255.0)*(255.0/191.0),0.0,1.0);}
// Each copy follows the same broad, gently undulating shelf. Align each photograph
// across its whole width so the overlap never pinches the cloud into a point.
vec4 shelfSample(float x,float y,float depth){
    float top=.342+.46*x-.20*x*x;
    float base=.697-.04*x;
    float sourceY=mix(y,mix(top,base,depth),.80);
    vec4 cloud=texture2D(backdrop,vec2(x,sourceY));
    float opacity=stormMatte(cloud.a)*(1.0-smoothstep(.78,.84,sourceY));
    return vec4(cloud.rgb*opacity,opacity);
}
vec4 lowClouds(vec2 uv){
    const float period=.66, overlap=.18;
    float x=mod(uv.x-.09,period);
    float phase=TAU*x/period, y=1.0-uv.y;
    float top=.495+.018*sin(phase+2.2);
    float base=.680+.009*sin(phase+.8);
    float depth=(y-top)/(base-top);
    vec4 nearCloud=shelfSample(.09+x,y,depth);
    if(x>=overlap)return nearCloud;
    vec4 incoming=shelfSample(.09+x+period,y,depth);
    return mix(incoming,nearCloud,smoothstep(0.0,overlap,x));
}

// Premultiply before blending the overlapping ends so translucent edges carry their own color.
vec4 vaporStrip(sampler2D layer,vec2 uv){
    float x=mod(uv.x,stripPeriod);
    vec4 a=texture2D(layer,vec2(x,uv.y));
    a.rgb*=a.a;
    if(x>=.18)return a;
    vec4 b=texture2D(layer,vec2(x+stripPeriod,uv.y));
    b.rgb*=b.a;
    return mix(b,a,smoothstep(0.0,.18,x));
}
vec4 overheadBank(vec2 corner,float frameHeight){
    vec2 near=corner+tilt*.035;
    // Project onto the face of an inclined cloud. Orthogonal axes keep its billows round.
    float along=dot(near,vec2(.985,-.174))-.00385*t;
    float above=dot(near,vec2(.174,.985))+.177*frameHeight;
    above-=.195*smoothstep(.058,.335,-near.x);
    float curl=.010*sin(13.0*along+.070*t)+.004*sin(29.0*along-.045*t);
    float y=.63-(above+curl)/.37;
    if(y>.75)return vec4(0);
    vec4 bank=vaporStrip(stormOverhang,vec2(.61+along/.56,y));
    bank.rgb=bank.rgb*vec3(.85,.97,1.06)+vec3(.015,.028,.038)*bank.a;
    return bank*.94;
}

// The long bands share the valley wind. Displacing their density field curls the
// smaller wisps into and out of the bank, so each band changes shape as it travels.
float distantFog(vec2 air){
    vec2 field=air*vec2(7.1,26.0);
    vec2 eddy=vec2(noise(field*.82+vec2(.038*t,2.7)),
                   noise(field*.94+vec2(2.7,-.050*t)))-.5;
    vec2 folded=field+2.15*eddy;
    float folds=.63*noise(folded)+.26*noise(folded*2.14+4.0)+.11*noise(folded*4.1);
    float depth=.165+.015*sin(9.3*air.x+1.5)-air.y+.085*(folds-.48);
    float edge=smoothstep(-.024,.038,depth);
    return edge*(.18+.82*smoothstep(.22,.74,folds));
}
vec4 valleyFog(vec2 q,float land){
    if(q.y>.255 || land>=.999)return vec4(0);
    vec2 far=q+tilt*.012-vec2(.0018*t,0);
    vec2 near=q+tilt*.025-vec2(.0046*t,0);
    float back=.40*distantFog(far);
    float roll=near.x*15.0+.065*t;
    vec2 drift=vec2(.006*cos(roll),.009*sin(roll)+.003*sin(2.4*roll-.11*t));
    vec2 film=vec2(.37+(near.x+drift.x)/.58,(.210-near.y+drift.y)/.18);
    vec4 front=vaporStrip(stormFog,film)*(.64+.12*sin(roll));
    front.rgb=front.rgb*vec3(.65,.71,.75)+vec3(.067,.095,.108)*front.a;
    vec3 mist=front.rgb+vec3(.56,.63,.69)*(1.0-front.a)*back;
    return vec4(mist,front.a+(1.0-front.a)*back)*(1.0-land);
}

float channelNoise(float u,float n,float seed){
    float f=u*n;
    return mix(hash(vec2(floor(f),seed)),hash(vec2(floor(f)+1.0,seed)),fract(f))-.5;
}
float deflection(float u,float seed){
    // Nested, angular bends share endpoints at the cloud and at every fork.
    return (channelNoise(u,4.0,seed)*.13+channelNoise(u,12.0,seed+11.0)*.08
           +channelNoise(u,31.0,seed+23.0)*.042+channelNoise(u,77.0,seed+37.0)*.020)
           *min(1.0,12.0*min(u,1.0-u));
}
vec2 filament(vec2 p,vec2 a,vec2 b,float seed,float reach,float width,float pixel){
    vec2 v=b-a;
    float len=length(v);
    vec2 axis=v/len, normal=vec2(-axis.y,axis.x);
    float u=dot(p-a,axis)/len;
    if(u<0.0 || u>reach)return vec2(0.0);
    float dist=abs(dot(p-a,normal)-deflection(u,seed)*min(len,1.28));
    float taper=width*mix(1.0,.42,u);
    float core=(1.0-smoothstep(taper*.38,taper+pixel,dist))*min(1.0,taper/pixel);
    float buried=smoothstep(0.0,.028,u)*(1.0-smoothstep(.90,1.0,u));
    return vec2(core*buried,exp(-dist/max(taper*4.0,pixel))*.31*sqrt(buried));
}
vec2 lightning(vec2 p,vec2 a,vec2 b,float seed,float reach,float pixel){
    vec2 v=b-a;
    float len=length(v);
    vec2 axis=v/len, normal=vec2(-axis.y,axis.x);
    float width=.00125+pixel*.48;
    vec2 light=filament(p,a,b,seed,reach,width,pixel);
    for(int i=0;i<4;i++){
        float k=float(i);
        float forkSeed=seed+17.0*(k+1.0);
        float u=.13+.175*k+.095*hash(vec2(forkSeed,2.0));
        if(reach<=u)continue;
        vec2 fork=a+v*u+normal*deflection(u,seed)*min(len,1.28);
        float direction=hash(vec2(forkSeed,5.0))>.5?1.0:-1.0;
        vec2 end=fork+len*(axis*(.085+.14*hash(vec2(k,forkSeed)))
                   +normal*direction*(.07+.12*hash(vec2(forkSeed,8.0))));
        float travel=clamp((reach-u)*4.2,0.0,1.0);
        light=max(light,filament(p,fork,end,forkSeed,travel,width*.63,pixel)*.73);
        if(i<2 && travel>.56){
            vec2 twig=end-fork;
            vec2 across=normalize(vec2(-twig.y,twig.x));
            vec2 joint=fork+.56*twig+across*deflection(.56,forkSeed)*min(length(twig),1.28);
            vec2 tip=joint+.37*twig-.20*direction*length(twig)*across;
            light=max(light,.50*filament(p,joint,tip,forkSeed+7.0,
                clamp((travel-.56)*2.8,0.0,1.0),width*.43,pixel));
        }
    }
    return light;
}
// Wind shears a localized curtain of precipitation into fine, sloping fallstreaks.
float distantRain(vec2 air,float shelf,float land){
    float drop=.39-air.y;
    if(drop<0.0 || air.y<.025)return 0.0;
    float offset=.047*sin(t*.036)+.016*sin(t*.071+1.8);
    float track=air.x-(.515+offset+.14*drop+.22*drop*drop);
    float band=1.0-smoothstep(.028,.095+.046*drop,abs(track));
    float depth=smoothstep(0.0,.085,drop)*smoothstep(.037,.13,air.y);
    if(band*depth<.001)return 0.0;
    float wisps=noise(vec2(track*92.0,air.y*8.0+t*.16));
    float fine=noise(vec2(track*418.0+1.7*wisps,air.y*15.0+t*.44));
    return band*depth*(.27+.47*wisps+.26*fine)*(1.0-shelf)*(1.0-land);
}
vec3 environment(vec2 uv,vec2 p){
    vec2 span=.95*resolution/max(resolution.x,resolution.y);
    span.y=max(.66,span.y);
    vec2 q=vec2(.5+(uv.x-.5)*span.x,.018+uv.y*span.y);
    vec2 camera=tilt*.008;
    vec2 fixedUV=q+camera;
    vec2 highUV=fixedUV+vec2(t*.00185,0);
    highUV.y+=.003*sin(highUV.x*9.0+.041*t);
    vec2 lowUV=q+tilt*.021-vec2(t*.00385,0);
    // Advect the broad billows with the shelf. Faster, smaller eddies curl its lower lip.
    float roll=TAU*lowUV.x/.39+.135*t;
    float fringe=1.0-smoothstep(.31,.53,lowUV.y);
    lowUV+=vec2(.0045*cos(roll),.008*sin(roll))+
           fringe*vec2(.0025*cos(2.2*roll+7.0*q.y),.004*sin(2.2*roll+7.0*q.y));
    vec4 terrain=texture2D(backdrop,vec2(fixedUV.x,1.0-fixedUV.y));
    float land=fixedUV.y<.14?stormMatte(terrain.a):0.0;
    vec2 corner=(uv-1.0)*span;
    vec4 overhang=overheadBank(corner,span.y);
    vec3 sky=highClouds(highUV)*(1.0-overhang.a)+overhang.rgb;
    vec3 col=mix(terrain.rgb,sky,smoothstep(.078,.20,fixedUV.y)*(1.0-land));
    vec4 bank=lowClouds(lowUV);
    float shelf=bank.a;
    col=col*(1.0-shelf)+bank.rgb;
    float rain=distantRain(fixedUV,shelf,land);
    col=mix(col,vec3(.33,.43,.54),rain*.65);
    vec4 fog=valleyFog(q,land);
    if(stormEvent.w+stormEvent.z<.0005)return col*(1.0-fog.a)+fog.rgb;
    float seed=stormEvent.x;
    vec2 a=stormRoute.xy,b=stormRoute.zw;
    vec2 size=extent();
    vec2 pos=uv*size-tilt*.017;
    a*=size; b*=size;
    float spine=segment(pos,a,b);
    float belly=length(pos-mix(a,b,.32));
    float luma=dot(col,vec3(.24,.60,.16));
    vec2 lightOffset=vec2(.015,-.010);
    vec4 nearbyShelf=lowClouds(lowUV+lightOffset);
    vec4 nearbyOverhang=overheadBank(corner+lightOffset,span.y);
    vec3 nearbySky=highClouds(highUV+lightOffset)*(1.0-nearbyOverhang.a)+nearbyOverhang.rgb;
    vec3 nearby=nearbySky*(1.0-nearbyShelf.a)+nearbyShelf.rgb;
    float textureLight=clamp(.72+2.8*(luma-dot(nearby,vec3(.24,.60,.16))),.42,1.25);
    float scatter=.22*exp(-2.7*spine*spine)+.33*exp(-8.0*spine*spine)+.20*exp(-4.0*belly*belly);
    vec3 color=mix(vec3(.66,.75,1.0),vec3(.89,.84,1.0),hash(vec2(seed,3.0)));
    // A buried leader lights the moving underside softly before the return stroke.
    float travel=stormEvent.y;
    float diffuse=exp(-6.0*segment(pos,a,mix(a,b,max(.001,travel))));
    // Broad, blue-white intracloud light spans several billows, including the dark
    // shelf. Its apparent radius follows the cloud photograph in both orientations.
    vec2 sheetCenter=mix(stormRoute.xy,stormRoute.zw,.42);
    vec2 sheetOffset=(uv-sheetCenter)*span*vec2(1.15,1.0)-tilt*.009;
    float sheet=exp(-9.0*dot(sheetOffset,sheetOffset));
    float cover=max(shelf,overhang.a);
    float cloudDepth=max(cover,smoothstep(.18,.50,fixedUV.y));
    float sheetLight=stormEvent.w*sheet*(.24+.76*cloudDepth)*(.73+.25*textureLight);
    col+=(1.0-col)*vec3(.52,.59,.73)*sheetLight*(1.0-land);
    float transmitted=scatter*textureLight*(.96-.22*luma);
    col+=(1.0-col)*color*stormEvent.w*(transmitted*(1.0-.4*cover)+.19*cover*diffuse)*(1.0-.95*land);
    col+=vec3(.43,.51,.62)*rain*stormEvent.w*(.09+.66*diffuse);
    if(stormEvent.z>.0005){
        vec2 streak=lightning(pos,a,b,seed,stormEvent.y,1.0/min(resolution.x,resolution.y));
        float veil=.34+.66*smoothstep(.11,.44,luma+.12*noise(highUV*11.0));
        float gap=(1.0-smoothstep(.19,.87,cover))*(1.0-land);
        col+=stormEvent.z*veil*gap*(vec3(1.18,1.21,1.28)*streak.x+color*streak.y);
    }
    vec3 mistLight=vec3(.14,.16,.20)*stormEvent.w*sheet*fog.a;
    return col*(1.0-fog.a)+fog.rgb+mistLight;
}
#elif SCENE == 16
vec3 environment(vec2 uv,vec2 p){
    vec2 q=crop(uv)+tilt*.009;
    vec3 col=softPhoto(q,.004);
    for(int i=0;i<4;i++){
        float layer=float(i);
        float width=.17+.072*layer;
        vec2 position=(uv*extent()-tilt*(.011+layer*.013));
        float horizontal=position.x/width+layer*2.43;
        float id=floor(horizontal),seed=hash(vec2(id,layer));
        float height=width*(.75+.48*seed);
        float base=(.19-.077*layer)*extent().y;
        float y=(position.y-base)/height;
        float sway=(.037+.018*layer)*sin(t*(.66+layer*.07)+id+layer)*clamp(y,0.0,1.0);
        float x=fract(horizontal)+sway;
        if(seed>.5)x=1.0-x;
        vec4 grass=life(vec2(x,y),vec2(mod(id+layer,2.0),1.0));
        vec3 shade=mix(vec3(.42,.46,.52),vec3(.23,.31,.34),layer/3.0);
        col=mix(col,grass.rgb*shade,grass.a);
    }
    // Compute each insect's position first so a tap repels the insect as a whole.
    for(int i=0;i<22;i++){
        float k=float(i);
        vec2 home=vec2(hash(vec2(k,2)),.13+.49*hash(vec2(k,7)));
        vec2 fly=home+.026*vec2(sin(t*.43+k*4.1),cos(t*.36+k*2.3))+tilt*.018/extent();
        vec2 delta=(fly-touchPoint)*extent();
        float repel=(1.0-smoothstep(.035,.37,length(delta)))*smoothstep(.0,.18,touchAge)*exp(-touchAge*1.7);
        fly+=delta/max(.008,length(delta))*.21*repel/extent();
        float d=length((uv-fly)*extent())/(.0032+.0015*hash(vec2(k,5)));
        float pulse=pow(.5+.5*sin(t*(.86+.23*hash(vec2(k,1)))+k*1.83),1.8);
        col+=vec3(1.0,.88,.29)*pulse*(exp(-d*d)+.23*exp(-d*.39));
    }
    return col;
}
#elif SCENE == 17
vec3 environment(vec2 uv,vec2 p){
    float wind=clamp(.34+tilt.x,-1.0,1.0);
    vec2 q=crop(uv);
    q+=tilt*(.009+.029*pow(1.0-q.y,2.0));
    q.x+=sin(q.y*109.0+t*2.3+sin(q.x*21.0))*.0021*smoothstep(.39,.86,q.y);
    vec3 col=mix(photo(q),softPhoto(q,.003),smoothstep(.4,.85,q.y));
    float ridge=dot(photo(q+vec2(0,.007))-photo(q-vec2(0,.007)),vec3(.35,.50,.15));
    float sand=noise(vec2(q.x*125.0-wind*t*2.6,q.y*240.0+cos(q.x*31.0)*2.0));
    col+=vec3(.68,.50,.30)*smoothstep(.025,.20,abs(ridge))*sand*(.16+.36*abs(wind));
    float ripple=sin(q.y*450.0+sin(q.x*24.0+wind*2.3)*2.7+q.x*wind*64.0-t*.75);
    col+=vec3(.06,.037,.016)*ripple*(1.0-smoothstep(.08,.45,q.y));
    return col;
}
#elif SCENE == 18
vec3 environment(vec2 uv,vec2 p){
    vec2 q=p-tilt*.032;
    vec2 flow=q*vec2(1.8,3.6)+.49*vec2(sin(q.y*3.3+t*.11),cos(q.x*2.3-t*.13));
    flow+=.24*vec2(sin(flow.y*2.8+.7*sin(flow.x)),cos(flow.x*2.1));
    float film=noise(flow)+.19*noise(flow*2.5)+.045*noise(flow*7.7);
    float wave=sin(q.y*29.0+q.x*3.0+t*.61+sin(q.x*8.0)*1.6);
    vec3 normal=normalize(vec3(.17*cos(flow.y*3.1)+.11*wave,.25*sin(flow.x*4.3)+.12*wave,1.0));
    vec3 eye=normalize(vec3(.4+tilt.x*.66,.23+tilt.y*.55,1.0));
    float incidence=clamp(dot(normal,eye),0.0,1.0);
    // Refraction into the film, followed by wavelength-dependent phase interference.
    float cosInside=sqrt(1.0-(1.0-incidence*incidence)/(1.46*1.46));
    float thickness=185.0+690.0*film;
    vec3 phase=TAU*(2.0*1.46*thickness*cosInside)/vec3(650.0,535.0,455.0);
    // Average a narrow wavelength band per channel to soften higher-order fringes.
    vec3 spectral=.5+.5*cos(phase+PI)*(.54+.36*cos(phase*.048));
    spectral=mix(vec3(dot(spectral,vec3(.25,.57,.18))),spectral,.77);
    vec2 farUV=crop(uv)+tilt*.006+normal.xy*.035;
    vec3 water=softPhoto(farUV,.018)*vec3(.20,.23,.27);
    float coverage=smoothstep(.36,.76,film)*(.79+.12*wave);
    vec3 col=mix(water,water*.48+spectral*vec3(.55,.50,.56),coverage);
    vec3 light=normalize(vec3(-.53,.44,.88));
    float glint=pow(max(0.0,dot(normal,normalize(eye+light))),70.0);
    return col+vec3(.29,.31,.33)*glint*(.48+.52*wave);
}
#endif
void main(){
    vec2 uv=gl_FragCoord.xy/resolution;
    vec3 col=environment(uv,(uv-.5)*extent());
    float vignette=1.0-.15*dot(uv-.5,uv-.5);
    gl_FragColor=vec4(col*vignette,1.0);
}
