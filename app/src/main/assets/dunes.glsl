uniform sampler2D duneCrests, farDesert, darkling;

// The red and green channels trace the two photographed silhouettes, in image rows.
vec2 duneEdges(float x){
    vec2 profile=texture2D(duneCrests,vec2(x,.5)).rg;
    return 1.0-(vec2(.33,.51)+profile*vec2(.15,.19));
}
float gustStrength(float x){
    float front=.55*sin(t*.53-8.2*x)+.28*sin(t*.29-4.3*x+1.9)+.17*sin(t*.89-9.6*x);
    return .12+.88*smoothstep(-.40,.72,front);
}

// Short overlapping streams are born at points on the real edge, rise and settle.
// Age is local to each stream, so steering the wind never resets a scrolling texture.
float crestSpray(vec2 q,float edge,float nearLayer,float wind,float gust){
    float height=q.y-edge;
    if(height<-.004 || height>.049)return 0.0;
    float spacing=mix(.042,.057,nearLayer),grid=q.x/spacing;
    float grains=0.0;
    for(int i=-1;i<=1;i++){
        float id=floor(grid)+float(i);
        float seed=hash(vec2(id,nearLayer+5.7));
        float source=(id+.18+.64*seed)*spacing;
        vec2 edges=duneEdges(source);
        float start=mix(edges.x,edges.y,nearLayer);
        float age=fract(t*(.38+.16*seed)+seed*7.2);
        float drift=wind*age*spacing*(.63+.35*seed);
        float lift=(.003+.007*gust)*4.0*age*(1.0-age);
        vec2 center=vec2(source+drift,start+lift);
        vec2 size=vec2(spacing*(.15+.50*age),(.0012+.0047*age)*(.8+.45*gust));
        vec2 local=(q-center)/size;
        local.y+=.47*sin(3.1*local.x+seed*TAU+age*2.4);
        float wisp=exp(-dot(local,local)*1.1);
        float fleck=noise(vec2(local.x*5.0-age*4.0+id,local.y*2.2));
        grains+=wisp*(.22+.78*fleck)*smoothstep(0.0,.16,age)*(1.0-smoothstep(.57,1.0,age));
    }
    return min(.42,grains*(.12+.55*gust)*(.3+.7*abs(wind)))*smoothstep(-.004,.0001,height);
}

// Near grains hop across small patches on the surface; their highlights and contact
// shadows travel together. The underlying wind-carved ridges never translate.
vec3 hoppingSand(vec3 col,vec2 q,float edge,float wind,float gust,float pixel){
    float below=edge-q.y;
    if(below<0.0 || below>.34)return col;
    vec2 pitch=vec2(.012,.009);
    vec2 grid=q/pitch,id=floor(grid),within=fract(grid);
    float seed=hash(id+7.8);
    if(seed<.62 || abs(wind)<.05)return col;
    float sheet=noise(q*vec2(15.0,42.0)+vec2(-t*.16,0.0));
    float activity=gust*smoothstep(.35,.77,sheet);
    float hop=fract(t*(.86+.61*seed)+seed*11.8);
    vec2 base=vec2(.50+wind*(hop-.5)*.72,.20+.35*hash(id.yx+2.3));
    vec2 grain=base+vec2(0,.28*4.0*hop*(1.0-hop));
    float radius=max(.00035,pixel*.52);
    vec2 offset=(within-grain)*pitch/radius;
    float light=exp(-dot(offset,offset));
    offset=(within-base-vec2(.048,-.032))*pitch/(radius*1.25);
    float shadow=exp(-dot(offset,offset));
    float strength=activity*sin(PI*hop);
    return col*(1.0-.17*shadow*strength)+vec3(.41,.34,.22)*light*strength;
}

float trailHeight(float x,float journey){
    float undulation=.023*sin(12.0*x+journey*1.4)+.008*sin(27.0*x+journey*.9);
    return duneEdges(x).y-.104+undulation;
}
vec3 beetleTrail(vec3 col,vec2 q,float pixel){
    const float period=91.0,speed=.022,stride=.0058;
    float clock=t+10.0,journey=floor(clock/period),age=mod(clock,period);
    float dir=mod(journey,2.0)<1.0?1.0:-1.0;
    float tip=-.036+age*speed;
    float along=dir>0.0?q.x:1.0-q.x;
    float behind=tip-along;
    if(behind<-.014 || behind>.40)return col;
    float path=trailHeight(q.x,journey);
    if(abs(q.y-path)>.016)return col;

    // Alternating dimples appear only after the insect has planted its feet.
    float index=floor(along/stride),stepX=(index+.5)*stride;
    float since=(tip-stepX)/speed;
    if(since>.23 && since<18.0){
        float x=dir>0.0?stepX:1.0-stepX;
        float footY=trailHeight(x,journey)+(.0025+.0008*hash(vec2(index,journey)))*(2.0*mod(index,2.0)-1.0);
        vec2 d=q-vec2(x,footY);
        vec2 width=max(vec2(.00115,.00072),vec2(pixel*.65));
        float hollow=exp(-dot(d/width,d/width));
        vec2 rim=(d-vec2(.00062,-.00037))/width;
        float relief=.16*exp(-dot(rim,rim))-.34*hollow;
        col*=1.0+relief*(1.0-smoothstep(4.0,18.0,since))*smoothstep(.23,.40,since);
    }
    if(abs(behind)>.014)return col;
    float cx=dir>0.0?tip:1.0-tip;
    vec2 center=vec2(cx,trailHeight(cx,journey));
    float slope=(trailHeight(cx+.002,journey)-center.y)/.002;
    vec2 heading=dir*normalize(vec2(1.0,slope)),right=vec2(heading.y,-heading.x);
    vec2 delta=q-center;
    vec2 bodySize=vec2(.0126,.0168);
    vec2 shadow=delta-vec2(.0022,-.00125);
    vec2 shade=vec2(dot(shadow,right)/.0045,dot(shadow,heading)/.0068);
    col*=1.0-.38*exp(-dot(shade,shade));
    vec2 bug=.5+vec2(dot(delta,right),-dot(delta,heading))/bodySize;
    if(min(bug.x,bug.y)<0.0 || max(bug.x,bug.y)>1.0)return col;
    float side=bug.x<.5?-1.0:1.0;
    float toes=smoothstep(.16,.34,abs(bug.x-.5));
    bug.y+=.050*toes*side*sin(TAU*tip/stride+floor(bug.y*3.0)*PI);
    vec4 insect=texture2D(darkling,clamp(bug,0.0,1.0));
    return mix(col,insect.rgb*vec3(1.06,.89,.79),insect.a);
}

vec3 environment(vec2 uv,vec2 p){
    vec2 span=.90*resolution/max(resolution.x,resolution.y);
    float wide=smoothstep(1.0,1.85,resolution.x/resolution.y);
    vec2 center=vec2(.518,.50+.045*wide);
    vec2 frame=center+(uv-.5)*span;
    vec2 farQ=frame+tilt*.0038;
    farQ.y+=wide*max(.044,.805-(.545+.5*span.y));
    vec2 middle=frame+tilt*.020;
    vec2 nearCenter=center-vec2(0,.058*wide);
    vec2 room=.5*span+vec2(.001);
    vec2 nearShift=tilt*(.043+.014*(1.0-smoothstep(.06,.44,frame.y)));
    // Limit camera travel at the photograph's edges, including wide landscape screens.
    nearShift=clamp(nearShift,room-nearCenter,1.0-room-nearCenter);
    vec2 nearQ=nearCenter+(uv-.5)*span+nearShift;
    float pixel=.90/max(resolution.x,resolution.y);
    float wind=clamp(.64+.98*tilt.x,-1.0,1.0);
    float gust=gustStrength(frame.x);

    // Only the distant, heated air refracts; the sky, nearby sand and rock tower stay sharp.
    float refraction=smoothstep(.54,.61,farQ.y)*(1.0-smoothstep(.65,.70,farQ.y));
    farQ+=refraction*vec2(.00065*sin(205.0*farQ.y+1.1*t+11.0*farQ.x),
                           .00032*sin(73.0*farQ.x-.74*t+18.0*farQ.y));
    vec3 col=texture2D(farDesert,vec2(farQ.x,1.0-farQ.y)).rgb;
    vec2 midEdges=duneEdges(middle.x);
    float midCover=1.0-smoothstep(-pixel,pixel,middle.y-midEdges.x);
    if(midCover>0.0){
        // Continue the same slip-face under the near lip when tilt uncovers a narrow strip.
        float floorY=midEdges.y+.002;
        vec2 midSample=vec2(middle.x,floorY+abs(middle.y-floorY));
        col=mix(col,photo(midSample),midCover);
    }
    float midSpray=crestSpray(middle,midEdges.x,0.0,wind,gust);
    col=mix(col,vec3(1.0,.76,.47),midSpray);
    float nearEdge=duneEdges(nearQ.x).y;
    float nearCover=1.0-smoothstep(-pixel,pixel,nearQ.y-nearEdge);
    if(nearCover>0.0){
        vec3 sand=photo(nearQ);
        sand=beetleTrail(sand,nearQ,pixel);
        sand=hoppingSand(sand,nearQ,nearEdge,wind,gust,pixel);
        col=mix(col,sand,nearCover);
    }
    float nearSpray=crestSpray(nearQ,nearEdge,1.0,wind,gust);
    return mix(col,vec3(1.0,.81,.53),nearSpray);
}
