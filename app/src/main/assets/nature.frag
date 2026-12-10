// SceneSurface builds one GLES2 variant per scene, keeping the other environments off the GPU path.
precision highp float;
uniform sampler2D backdrop, wildlife;
uniform vec2 resolution, tilt;
uniform float t; // Ambient clock. Held at zero when ambient motion is off.
uniform float touchAge;
uniform vec2 touchPoint;
uniform vec3 drops[13]; // UV center and physical radius (units of the short screen side).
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
    for(int i=0;i<13;i++){
        if(drops[i].z<=0.0)continue;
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
vec3 alloy(vec2 p,vec3 metal,float angle){
    float grain=noise(p*vec2(80,620))*.07;
    float shine=pow(.5+.5*cos(angle-tilt.x*1.9+tilt.y+1.1),4.0);
    return metal*(.49+shine*.88+grain)+vec3(.13)*shine;
}
vec3 gear(vec3 col,vec2 q,float radius,float count,float phase,vec3 metal,float blur){
    vec2 g=q/radius;
    float r=length(g),angle=atan(g.y,g.x);
    float tooth=.94+.058*clamp(cos((angle-phase)*count)*2.1,-1.0,1.0);
    float edge=tooth-r;
    float spoke=abs(sin((angle-phase)*3.0))*r;
    float metalDist=min(edge,max(max(r-.75,.23-r),.061-spoke));
    float aa=blur+1.1/(min(resolution.x,resolution.y)*radius);
    col*=1.0-.44*smoothstep(-.10,-.015,metalDist);
    vec3 grain=alloy(g,metal,angle+sin(r*420.0)*.15);
    grain+=vec3(.37,.32,.21)*(1.0-smoothstep(.006,.035,abs(metalDist)))*(.6+.4*sin(angle+tilt.x));
    float bevel=1.0-smoothstep(.006,.035,metalDist);
    grain=mix(grain,grain*(.55+.55*cos(angle-tilt.x-.8)),bevel*.72);
    grain*=.88+.12*smoothstep(.69,.78,r);
    grain+=vec3(.16)*exp(-abs(r-.815)*140.0);
    col=mix(col,grain,smoothstep(-aa,aa,metalDist));
    float hub=1.0-smoothstep(.102,.112,r);
    col=mix(col,alloy(g,vec3(.68,.71,.73),angle),hub);
    float slot=abs(dot(g,vec2(cos(phase+.6),sin(phase+.6))));
    return mix(col,vec3(.08,.074,.068),hub*(1.0-smoothstep(.008,.021,slot)));
}
vec3 environment(vec2 uv,vec2 p){
    vec2 plate=p-tilt*.009;
    float milling=.5+.5*cos(length(fract(plate*8.0)-.5)*119.0);
    vec3 col=softPhoto(crop(uv)+tilt*.009,.0016)*(.73+.055*milling);
    vec3 brass=vec3(.79,.56,.24),steel=vec3(.58,.64,.69);
    float tick=floor(t)+smoothstep(.0,.09,fract(t));
    float a=tick*TAU/180.0;
    col=gear(col,p-vec2(.03,.46)-tilt*.014,.33,36.0,a,steel,.018);
    col=gear(col,p-vec2(-.28,-.37)-tilt*.026,.29,32.0,-a*1.125,brass,.009);
    vec2 near=p-tilt*.043;
    col=gear(col,near-vec2(.31,.15),.24,24.0,-a*1.25+PI/24.0,steel,.002);
    col=gear(col,near-vec2(-.16,.04),.25,25.0,a*1.2,brass,.002);
    col=gear(col,near-vec2(.17,-.25),.20,20.0,-a*1.5+PI/20.0,brass,.002);
    // Balance spring and ruby-bearing bridge sit above the gear train.
    vec2 jewel=p-tilt*.059-vec2(-.15,-.51);
    float jr=length(jewel),ja=atan(jewel.y,jewel.x);
    float spiral=abs(fract(jr/.014-ja/TAU+.5+sin(t*PI*2.0)*.13)-.5)*.014;
    col=mix(col,steel,line(spiral,.0015)*(1.0-smoothstep(.09,.104,jr)));
    float bridge=segment(jewel,vec2(0),vec2(-.52,-.25));
    col=mix(col,alloy(jewel,steel,ja),1.0-smoothstep(.036,.041,bridge));
    col=mix(col,vec3(.49,.035,.12)+vec3(.45,.28,.32)*pow(max(0.0,1.0-length(jewel-vec2(-.006,.007))/.012),2.0),1.0-smoothstep(.017,.02,jr));
    return col;
}
#elif SCENE == 15
vec3 environment(vec2 uv,vec2 p){
    vec2 q=crop(uv);
    vec2 drift=.012*vec2(sin(t*.052),cos(t*.065));
    vec3 col=softPhoto(q+tilt*.009+drift,.005);
    vec2 front=q+tilt*.040-drift*.8;
    front+=.009*vec2(noise(front*7.0+t*.04),noise(front*11.0-t*.046));
    vec3 cloud=photo(front);
    float density=1.0-smoothstep(.17,.60,dot(cloud,vec3(.27,.58,.15)));
    col=mix(col,cloud,.75*density);
    float phase=mod(t,12.0)-5.0;
    float flash=exp(-abs(phase)*5.5);
    vec2 strike=(q-vec2(.62,.57)-tilt*.019)*vec2(1.15,1.0);
    float scatter=exp(-dot(strike,strike)*9.0);
    return col+vec3(.44,.49,.60)*flash*scatter*(1.0-.56*density)+vec3(.017,.021,.032)*density;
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
