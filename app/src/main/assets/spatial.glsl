// Slot 3 is the pebble photograph, 4 the lake, 5 the relief map, 6 the
// left bank and 7 the wildlife poses. All shore measurements move with the land.
vec3 lakePhoto(vec2 q) {
    return texture2D(glassSky, vec2(q.x,1.0-q.y)).rgb;
}

float wavePulse(float age, float drain) {
    return smoothstep(0.0,1.55,age)*(1.0-smoothstep(1.70,drain,age));
}

// Water elevation and the highest remaining wet mark. The delayed crest
// arrives before the first one has finished draining on occasional sets.
vec2 shoreLevels(float t, float x) {
    float elapsed=t+.55*sin(t*.16)+x*.87+.25*sin(x*6.2+t*.17);
    float group=floor(elapsed/10.5), age=mod(elapsed,10.5);
    float second=step(5.0,mod(group*3.0+3.0,7.0));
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

// Invert a tapered, sheared projection of the photographed trail. Its distant
// curve follows the lake horizon. Camera travel increases toward the viewer.
vec2 trailPoint(vec2 uv, float aspect, float horizon, out vec2 span) {
    span=vec2(clamp(.71/aspect,.46,1.04),(horizon+.115)/.59);
    float y=(horizon-uv.y+.004*tilt.y+.41*span.y-.019*.41*tilt.y)
            /(span.y-.019*tilt.y);
    float d=y-.41;
    return vec2(uv.x/span.x-.015+.62*d-tilt.x*(.006+.048*d),y);
}

void lakesideVisitor(inout vec3 col, vec2 path, vec2 span, float t) {
    float visit=floor(t/78.0), kind=mod(visit,3.0);
    float delay=2.0+mod(visit*5.0,9.0);
    float lengthSec=kind<.5?21.0:(kind<1.5?16.5:12.0);
    float progress=(mod(t,78.0)-delay)/lengthSec;
    if(progress<0.0 || progress>=1.0 || motion<.5) return;
    float u=1.0-progress;
    float distance=u/(1.0+1.4*progress);
    float footY=.375+.73*distance;
    // The path bends around the alder at its far end.
    float footX=.194+.465*max(0.0,footY-.49)+.125*(1.0-smoothstep(.399,.505,footY));
    footX+=.018*distance*sin(visit*3.8+progress*5.1);
    float stride=(t-delay)*(kind<.5?1.24:(kind<1.5?1.73:1.42));
    float beat=fract(stride+.055*sin(stride*1.55));
    float scale=(kind<.5?.32:(kind<1.5?.244:.151))*(.15+.85*distance);
    // Reproject feet and terrain with the same shear (and sensor response).
    vec2 diff=path-vec2(footX,footY);
    vec2 pixel=vec2((diff.x+(-.62+.048*tilt.x)*diff.y)*span.x*resolution.x,
                    diff.y*(span.y-.019*tilt.y)*resolution.y);
    vec2 local=pixel/(scale*min(resolution.x,resolution.y));
    float lift=kind>1.5?.13*max(0.0,sin(beat*6.283-1.5)):.008*sin(beat*12.566);
    float behind=smoothstep(.394,.408,footY);
    if(shadowEnabled>.5 && abs(local.x)<.64 && abs(local.y)<.16){
        vec2 s=(local-vec2(.015,.0))/vec2(.38,.057);
        col*=1.0-.30*exp(-dot(s,s))*behind;
    }
    vec2 sprite=vec2(.5+local.x,.973+local.y+lift);
    if(min(sprite.x,sprite.y)<=0.0 || max(sprite.x,sprite.y)>=1.0) return;
    float pose=floor(beat*4.0);
    vec2 texel=clamp(sprite,vec2(.004),vec2(.996));
    vec4 fur=texture2D(lavaMaterial,(vec2(pose,kind)+texel)/vec2(4.0,3.0));
    // The last strides pass behind leaves at the bend, from the feet upwards.
    float cover=mix(behind,smoothstep(.392,.414,path.y+.004*sin(path.x*117.0)),
                    1.0-smoothstep(.394,.425,footY));
    vec3 lit=mix(fur.rgb*vec3(.77,.78,.83),vec3(.32,.36,.37),.11*(1.0-distance));
    col=mix(col,lit,fur.a*cover);
}

vec3 spatialScene(vec2 uv) {
    float aspect=resolution.x/resolution.y, t=clockTime*motion;
    vec2 q=photoCover(uv,1.5,.88)+tilt*.014;
    float water=1.0-smoothstep(.34,.415,q.y);
    vec2 flow=vec2(sin(q.y*74.0+t*.42+sin(q.x*13.0))*.0010,
                   cos(q.x*39.0-t*.31+q.y*27.0)*.00065)*water*motion;
    vec3 col=lakePhoto(q+flow)*vec3(.88,.94,.97);
    col+=vec3(.018,.022,.023)*sin(q.y*220.0+sin(q.x*29.0-t*.24)*1.7+t*.48)*water*motion;
    float horizon=.5+(.373-.5-tilt.y*.014)/(.88*min(1.0,1.5/aspect));
    vec2 span;
    vec2 path=trailPoint(uv,aspect,horizon,span);
    float crop=min(1.0,1.0/aspect);
    vec2 rock=vec2(.5+(uv.x-.5)*min(1.0,aspect)*.84,.72+.22*crop-uv.y*crop*.95)
             +vec2(tilt.x*.045,-tilt.y*.026);
    if(path.y<.235 && rock.y<.70) return col;
    vec2 levels=shoreLevels(t,rock.x);
    float facets=sin(uv.y*204.0+1.7*sin(uv.x*8.2+t*.28)+t*2.3)+.34*sin(uv.y*455.0-uv.x*21.0+t*2.9);
    vec3 reflected=lakePhoto(q+vec2(tilt.x*.015,.047+.007*facets));
    float glint=smoothstep(-.45,.9,sin(rock.x*101.0+rock.y*89.0-t*.31)+.5*sin(rock.x*153.0));
    float ripple=rock.y-(.85+.035*(levels.x+.28)+.004*sin(rock.x*18.0+t*.3));
    col+=vec3(.043,.038,.032)*(1.0-smoothstep(.014,.083,abs(ripple)))*sin(ripple*218.0+t*.38)*water;

    if(path.y>.25 && path.y<1.0 && path.x<1.0){
        vec2 coords=clamp(path,vec2(.001),vec2(.999));
        vec4 bank=texture2D(iceMaterial,coords);
        if(bank.a>.003){
            vec3 land=bank.rgb*vec3(.72,.75,.80);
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
