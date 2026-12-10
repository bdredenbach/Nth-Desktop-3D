// Slot 3 is the pebble photograph, 4 the lake, 5 the relief map, 6 the
// left bank and 7 the wildlife poses. All shore measurements move with the land.
vec3 lakePhoto(vec2 q) {
    return texture2D(glassSky, vec2(q.x,1.0-q.y)).rgb;
}

float wavePulse(float age, float drain) {
    return smoothstep(0.0,1.55,age)*(1.0-smoothstep(1.70,drain,age));
}

float shoreClock(float t, float x) {
    return t+.55*sin(t*.16)+x*.87+.25*sin(x*6.2+t*.17);
}

float hasSecondWave(float group) {
    return step(5.0,mod(group*3.0+3.0,7.0));
}

// In the distance, more wave fronts fit in each pixel. Resolve them into the
// photograph before they reach the horizon. The leading and following crests
// use the same arrival clock as the wash between the stones.
vec3 lakeSurface(vec2 q, vec2 rock, float t) {
    vec3 base=lakePhoto(q)*vec3(.88,.94,.97);
    float water=1.0-smoothstep(.352,.395,q.y);
    if(water<=0.0 || motion<.5) return base;
    float depth=clamp((.392-q.y)/.31,0.0,1.0);
    float shoreDepth=clamp(depth+(.858-rock.y)*.88/(.95*.31),.10,1.15);
    float lead=10.3*log((1.0+8.0*shoreDepth)/(1.0+8.0*depth));
    float lateral=(1.0-exp(-abs(lead)*.46))*(.23*sin(q.x*25.+t*.19)+.20*sin(q.x*51.-depth*6.5));
    float phase=shoreClock(t,rock.x)+lead+lateral;
    float group=floor(phase/10.5);
    float age=mod(phase,10.5);
    float arrival=3.0+.32*sin(group*1.64);
    float first=age-1.58, second=first-arrival;
    float one=exp(-first*first*2.5), two=hasSecondWave(group)*exp(-second*second*2.9);
    float swell=2.9*first*one+3.25*second*two;
    float wave=phase*2.57+.61*sin(q.x*44.+depth*8.-t*.18);
    float chop=sin(wave)+.24*sin(1.74*wave+q.x*39.);
    float strength=water*smoothstep(.012,.16,depth)*mix(.35,1.0,depth);
    float slope=swell+.49*chop;
    vec2 bend=strength*vec2(.0019*sin(wave+q.x*8.),.0085*slope);
    vec3 reflected=lakePhoto(q+bend)*vec3(.88,.94,.97);
    float gaps=.52+.48*sin(42.0*q.x+9.0*depth+.32*sin(wave*.39));
    float crest=(one+two+.53*smoothstep(.53,1.17,chop))*(.25+.75*gaps);
    return reflected+strength*(crest*vec3(.125,.105,.080)-max(0.0,-slope)*vec3(.036,.034,.028));
}

// Water elevation and the highest remaining wet mark. The delayed crest
// arrives before the first one has finished draining on occasional sets.
vec2 shoreLevels(float t, float x) {
    float elapsed=shoreClock(t,x);
    float group=floor(elapsed/10.5), age=mod(elapsed,10.5);
    float second=hasSecondWave(group);
    float reach=.39+.085*sin(group*2.65+.4);
    float arrival=3.00+.32*sin(group*1.64);
    float water=reach*wavePulse(age,5.25)+second*.48*wavePulse(age-arrival,4.05);
    float previous=reach*wavePulse(age-1.35,5.25)+second*.48*wavePulse(age-arrival-1.35,4.05);
    float drying=reach*wavePulse(age-2.65,5.25)+second*.48*wavePulse(age-arrival-2.65,4.05);
    float film=max(previous*.99,drying*.91);
    float surface=.012*sin(28.0*x-t*1.26);
    return vec2(water,max(water,film))-.28+surface;
}

vec3 wetPebbles(vec3 stone, vec3 reflection, vec2 levels, float elevation,
                vec2 slope, float facets, float glint) {
    float depth=levels.x-elevation;
    float under=smoothstep(-.018,.022,depth);
    float damp=smoothstep(-.028,.09,levels.y-elevation);
    vec3 bed=stone*(1.0-.245*damp);
    vec2 halfVector=vec2(-.19,.14)+tilt*vec2(.32,-.24);
    vec2 error=(slope-halfVector)*vec2(1.0,1.3);
    float sheen=exp(-dot(error,error)*17.0)*damp*(1.0-.76*under);
    bed+=vec3(.205,.125,.075)*sheen*(.37+.63*glint);
    float fresnel=.25+.22*smoothstep(0.0,.33,depth)+.055*facets;
    vec3 wash=mix(bed*vec3(.86,.94,1.0),reflection,fresnel);
    wash+=vec3(.064,.050,.038)*smoothstep(.54,1.24,facets)*glint;
    float rim=exp(-abs(depth+.008)*39.0);
    return mix(bed,wash,under)+rim*(.018+.13*glint)*vec3(.94,.86,.74);
}

// Keep the photographed left edge outside the viewport at every tilt. Apply
// the trail's perspective shear only in front of the trees, where the path widens.
float bankOffset(float y) {
    float nearDepth=max(0.0,y-.41);
    return -.026-.62*nearDepth*nearDepth/(nearDepth+.052)
           +tilt.x*(.006+.048*nearDepth);
}

vec2 trailPoint(vec2 uv, float aspect, float horizon, out vec2 span) {
    span=vec2(clamp(.71/aspect,.46,1.04),(horizon+.115)/.59);
    float y=(horizon-uv.y+.004*tilt.y+.41*span.y-.019*.41*tilt.y)
            /(span.y-.019*tilt.y);
    return vec2(uv.x/span.x-bankOffset(y),y);
}

void lakesideVisitor(inout vec3 col, vec2 path, vec2 span, float t) {
    float visit=floor(t/78.0), kind=mod(visit,3.0);
    float delay=2.0+mod(visit*5.0,9.0);
    float lengthSec=kind<.5?21.0:(kind<1.5?16.5:12.0);
    float age=mod(t,78.0)-delay;
    // Keep the visit active past the last visible stride, including at full tilt.
    if(age<0.0 || age>=1.44*lengthSec || motion<.5) return;
    float pace=kind<.5?1.17:(kind<1.5?1.62:1.35);
    float strides=age*pace, beat=fract(strides);
    // The hare covers ground during its push and flight; a walking animal
    // shifts its weight twice per stride as alternate feet take the load.
    float advance=kind>1.5?smoothstep(.16,.87,beat):beat-.036*sin(beat*12.566);
    float travel=(floor(strides)+advance)/(pace*lengthSec);
    // Transfer forward travel into the leftward leg over a rounded corner.
    // The projected depth settles as the visitor crosses the bank at the trees.
    float beyond=max(0.0,travel-.74);
    float heading=1.0-exp(-beyond/.13);
    float leftward=beyond-.13*heading;
    float uphill=travel-leftward;
    float distance=(1.0-uphill)/(1.0+1.4*uphill);
    float footY=.375+.73*distance;
    float footX=.194+.465*max(0.0,footY-.49)-.61*leftward;
    footX+=.018*distance*sin(visit*3.8+uphill*5.1);
    float scale=(kind<.5?.32:(kind<1.5?.244:.151))*(.15+.85*distance);
    // Reproject feet and terrain with the same shear (and sensor response).
    vec2 diff=path-vec2(footX,footY);
    vec2 pixel=vec2((diff.x+bankOffset(path.y)-bankOffset(footY))*span.x*resolution.x,
                    diff.y*(span.y-.019*tilt.y)*resolution.y);
    vec2 local=pixel/(scale*min(resolution.x,resolution.y));
    float lift=kind>1.5?.105*sin(3.14159*smoothstep(.19,.83,beat)):.009*(1.0-cos(12.566*beat));
    if(shadowEnabled>.5 && abs(local.x)<.64 && abs(local.y)<.16){
        vec2 s=(local-vec2(.015,.0))/vec2(.38,.057);
        col*=1.0-.30*exp(-dot(s,s));
    }
    vec2 sprite=vec2(.5+local.x,.973+local.y+lift);
    if(min(sprite.x,sprite.y)<=0.0 || max(sprite.x,sprite.y)>=1.0) return;
    // Columns 4–7 approach the bend as viewed from behind. Columns 0–3
    // face across the trail. Widen the silhouette as the animal turns.
    float turn=smoothstep(.04,.86,heading);
    float pose=beat*4.0;
    vec2 texel=clamp(sprite,vec2(.004),vec2(.996));
    vec4 fur=vec4(0.0);
    for(int k=0;k<2;k++){
        float colIndex=mod(floor(pose)+float(k),4.0);
        vec4 rear=vec4(0.0),side=vec4(0.0);
        if(turn<1.0){
            vec2 rearUV=vec2(.5+(texel.x-.5)/(1.0+.50*turn),texel.y);
            rear=texture2D(lavaMaterial,(vec2(4.0+colIndex,kind)+rearUV)/vec2(8.0,4.0));
        }
        if(turn>0.0){
            float reach=.5-(texel.x-.5)/(.59+.41*turn);
            if(reach>0.0 && reach<1.0)
                side=texture2D(lavaMaterial,(vec2(colIndex,kind)+vec2(reach,texel.y))/vec2(8.0,4.0));
        }
        float blend=smoothstep(.54,1.0,fract(pose));
        fur+=mix(rear,side,turn)*(k==0?1.0-blend:blend);
    }
    vec3 lit=mix(fur.rgb/max(fur.a,.002)*vec3(.77,.78,.83),vec3(.32,.36,.37),.11*(1.0-distance));
    col=mix(col,lit,fur.a);
}

vec3 spatialScene(vec2 uv) {
    float aspect=resolution.x/resolution.y, t=clockTime*motion;
    vec2 q=photoCover(uv,1.5,.88)+tilt*.014;
    float horizon=.5+(.373-.5-tilt.y*.014)/(.88*min(1.0,1.5/aspect));
    vec2 span;
    vec2 path=trailPoint(uv,aspect,horizon,span);
    float crop=min(1.0,1.0/aspect);
    vec2 rock=vec2(.5+(uv.x-.5)*min(1.0,aspect)*.84,.72+.22*crop-uv.y*crop*.95)
             +vec2(tilt.x*.045,-tilt.y*.026);
    vec3 col=lakeSurface(q,rock,t);
    if(path.y<.235 && rock.y<.70) return col;
    vec2 levels=shoreLevels(t,rock.x);
    float facets=sin(uv.y*204.0+1.7*sin(uv.x*8.2+t*.28)+t*2.3)+.34*sin(uv.y*455.0-uv.x*21.0+t*2.9);
    vec3 reflected=lakePhoto(q+vec2(tilt.x*.015,.047+.007*facets));
    float glint=smoothstep(-.45,.9,sin(rock.x*101.0+rock.y*89.0-t*.31)+.5*sin(rock.x*153.0));
    if(path.y>.25 && path.y<1.0 && path.x>0.0 && path.x<1.0){
        vec2 coords=path;
        vec4 bank=texture2D(iceMaterial,coords);
        if(bank.a>.003){
            vec3 land=bank.rgb/bank.a*vec3(.72,.75,.80);
            float edge=texture2D(focusCity,coords).a*2.6-.8;
            if(edge<.6 && path.y>.47)
                land=wetPebbles(land,reflected,levels,edge,vec2(.04,.15),facets,glint);
            col=mix(col,land,bank.a);
        }
    }
    lakesideVisitor(col,path,span,t);
    if(rock.y>.70){
        vec4 shore=texture2D(jellyfish,rock);
        if(shore.a>.002){
            vec4 relief=texture2D(focusCity,rock);
            float elevation=relief.r*2.6-.8;
            float under=smoothstep(-.02,.065,levels.x-elevation);
            vec2 bend=vec2(.0008*cos(uv.y*255.0+t*1.8),.0013*sin(uv.y*207.0+t*2.2+uv.x*5.0));
            vec4 warped=texture2D(jellyfish,rock+bend*under);
            vec3 stone=mix(shore.rgb,warped.rgb,warped.a)*.77;
            col=mix(col,wetPebbles(stone,reflected,levels,elevation,relief.gb*2.0-1.0,facets,glint),shore.a);
        }
    }
    return col;
}
