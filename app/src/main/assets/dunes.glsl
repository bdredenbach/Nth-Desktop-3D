uniform sampler2D duneCrests, farDesert, darkling, dryGrass;
uniform float duneDusk;

// The red and green channels trace the two photographed silhouettes, in image rows.
vec2 duneEdges(float x){
    vec2 profile=texture2D(duneCrests,vec2(x,.5)).rg;
    return 1.0-(vec2(.33,.51)+profile*vec2(.15,.19));
}
float gustStrength(float x){
    float front=.55*sin(t*.53-8.2*x)+.28*sin(t*.29-4.3*x+1.9)+.17*sin(t*.89-9.6*x);
    return .12+.88*smoothstep(-.40,.72,front);
}

float gaussian(float x){return exp(-x*x);}

// Each crest emits a low sheet and a higher, longer stream of grains. Trace the
// high stream upstream to its photographed launch point so steering works both ways.
float crestSpray(vec2 q,float edge,float nearLayer,float wind,float gust){
    float h=q.y-edge;
    if(h<-.004 || h>.114)return 0.0;
    float speed=abs(wind);
    float field=noise(vec2(q.x*39.0-wind*t*.82,q.y*125.0-t*.14));
    float saltation=exp(-abs(h)/(.002+.004*gust))*(.20+.80*field);
    float stream=0.0;
    float summit=mix(.505,.62,nearLayer)+.022*sin(t*.31+nearLayer*3.0);
    // Integrate grains of different ages. Their source is a continuous stretch of
    // the upwind lip, so the tail stays connected as the current changes direction.
    for(int i=0;i<6;i++){
        float age=(float(i)+.34)/6.0;
        float source=q.x-wind*age*mix(.24,.19,nearLayer);
        vec2 edges=duneEdges(source);
        float launch=mix(edges.x,edges.y,nearLayer);
        float focus=gaussian((source-summit)/mix(.048,.081,nearLayer));
        float emission=.07+.16*noise(vec2(source*21.0,t*.24-age))+1.25*focus;
        float lift=(1.0-exp(-2.4*age))*(.018+.029*gust)-.007*age*age;
        float curl=noise(vec2(q.x*18.0-wind*t*.38,age*2.1+t*.19));
        float center=launch+lift+(curl-.5)*.034*age;
        float radius=.0028+age*(.009+.009*gust);
        float z=(q.y-center)/radius;
        float grains=noise(vec2(q.x*43.0-wind*t*.91+3.1*age,q.y*186.0-t*.14));
        float filament=.32+.68*grains;
        stream+=exp(-z*z*.77)*emission*filament*(1.0-.82*age);
    }
    float opacity=saltation*(.20+.25*gust)+stream*(.29+.26*gust)*(.30+.70*speed);
    return min(.78,opacity)*smoothstep(-.004,.0008,h);
}

float cirrus(vec2 q){
    // Broad gaps and finer wind-combed fibres advance slowly across the distant sky.
    vec2 drift=q-vec2(t*.0015,0.0);
    drift.y+=.073*drift.x+.012*sin(drift.x*10.0)+.008*noise(drift*8.0);
    float mass=noise(drift*vec2(6.6,51.0));
    float fibers=.60*noise(drift*vec2(15.0,137.0))+.40*noise(drift*vec2(24.0,285.0));
    return .55*smoothstep(.51,.87,mass*.67+fibers*.33)*smoothstep(.75,.815,q.y);
}

float soaringBird(vec2 q,float pixel,float wide){
    float pass=floor((t+7.0)/105.0),age=mod(t+7.0,105.0);
    if(age>64.0)return 0.0;
    float x=.095+age*.0143+.017*sin(age*.21);
    if(mod(pass,2.0)>.5)x=1.0-x;
    vec2 center=vec2(x,mix(.851,.803,wide)+.012*sin(age*.17+pass)+.005*cos(age*.38));
    vec2 d=q-center;
    if(abs(d.x)>.018 || abs(d.y)>.011)return 0.0;
    d=rot(.19*sin(age*.38)+.12)*d;
    // A banking bird seen edge-on: foreshortened upper wing, swept tips, tapered body.
    float bank=.5+.5*sin(age*.43+pass);
    float wing=abs(d.x)/mix(.009+.004*bank,.016-.004*bank,step(0.0,d.x));
    float arch=.0034*sin(PI*wing)-.0017*wing+(.0012*bank-.0006)*sign(d.x)*wing;
    float feather=(1.0-smoothstep(.74,1.0,wing))*(1.0-smoothstep(.00045,.0012+pixel,abs(d.y-arch)));
    float body=1.0-smoothstep(.5,1.0,length(d/vec2(.0020+pixel,.0021+pixel)));
    return .72*max(feather,body);
}

vec3 farLandscape(vec2 q,float pixel,float wide){
    float skyline=1.0-(.18+.20*texture2D(duneCrests,vec2(q.x,.5)).b);
    float rock=1.0-smoothstep(-.002,.003,q.y-skyline);
    float heat=gaussian((q.y-.707)/.058)*rock*(1.0-.85*duneDusk);
    vec2 refraction=vec2(.00135*sin(q.y*213.0+t*1.3+q.x*14.0),
                         .00087*sin(q.x*101.0-t*1.15+q.y*21.0));
    vec3 col=texture2D(farDesert,vec2(q.x,1.0-q.y)+heat*refraction).rgb;
    if(rock<1.0){
        float cloud=cirrus(q)*(1.0-rock);
        col=mix(col,vec3(1.0,.86,.77),cloud);
        col=mix(col,vec3(.22,.23,.29),soaringBird(q,pixel,wide)*(1.0-rock));
    }
    float air=q.y-.687-.010*sin(q.x*9.0-t*.072);
    float density=noise(vec2(q.x*9.0-t*.075,q.y*44.0));
    float haze=exp(-air*air/.00057)*(.10+.25*density)*rock;
    col=mix(col,vec3(.89,.70,.62),haze);
    float lum=dot(col,vec3(.26,.53,.21));
    vec3 night=mix(vec3(.065,.105,.19)+lum*vec3(.52,.62,.82),col*vec3(.53,.64,.86),.38);
    return mix(col,night,duneDusk);
}

float sandLuma(vec3 c){return dot(c,vec3(.30,.54,.16));}

vec3 slipFaceLight(vec3 col,vec2 q,float edge,float nearLayer,float pixel){
    float depth=max(0.0,edge-q.y);
    float irregular=.018*sin(q.x*9.3)+.010*sin(q.x*21.0+.9);
    // The crest's shadow moves partway down the leeward slope as the sun sinks.
    float reach=mix(.003,.18+.055*nearLayer,duneDusk);
    float lee=(1.0-smoothstep(reach-.035,reach+.035,depth+irregular))*duneDusk;
    float lum=sandLuma(col);
    vec3 dusk=mix(col*vec3(.65,.75,.99),vec3(.030,.056,.100)+lum*vec3(.52,.62,.86),.65);
    col=mix(col,dusk,duneDusk);
    col*=1.0-.33*lee;
    float view=clamp(dot(tilt,vec2(.78,.44)),-1.0,1.0);
    float hotspot=.47+.145*view;
    float rim=exp(-depth/(.0021+.0026*(.5+.5*view)))*gaussian((q.x-hotspot)/.20);
    col+=vec3(.51,.32,.13)*rim*(1.0-.81*duneDusk);
    if(nearLayer<.5)return col;
    // Texture gradients keep the changing highlights attached to individual ripple faces.
    vec2 delta=vec2(.0020,.0028);
    float dx=sandLuma(photo(q+vec2(delta.x,0)))-sandLuma(photo(q-vec2(delta.x,0)));
    float dy=sandLuma(photo(q+vec2(0,delta.y)))-sandLuma(photo(q-vec2(0,delta.y)));
    vec3 normal=normalize(vec3(-2.9*dx,-3.6*dy,1.0));
    vec3 eye=normalize(vec3(tilt*.80,1.0));
    vec3 halfVec=normalize(eye+normalize(vec3(-.58,.67,.38)));
    float sheen=pow(max(0.0,dot(normal,halfVec)),18.0);
    float brightness=smoothstep(.11,.49,lum);
    col+=vec3(.25,.17,.085)*sheen*(.22+.78*brightness)*(1.0-.87*duneDusk);
    // Fixed mineral facets blink briefly inside the moving cone of reflection.
    vec2 grid=q/.0075,cell=floor(grid);
    float seed=hash(cell+3.9);
    if(seed>.81 && sheen>.04){
        vec2 spot=.19+.62*vec2(hash(cell+9.1),hash(cell.yx+17.5));
        vec2 d=(fract(grid)-spot)*.0075/max(pixel*.62,.00032);
        float alignment=.5+.5*cos(t*(1.1+seed*.9)+seed*374.0+dot(tilt,vec2(8.5,4.2)));
        col+=vec3(.73,.60,.39)*exp(-dot(d,d))*smoothstep(.965,.998,alignment)
             *smoothstep(.04,.47,sheen)*(.35+.65*brightness)*(1.0-.95*duneDusk);
    }
    return col;
}

vec3 foregroundGrass(vec3 col,vec2 nearQ,float wind){
    // Place the tuft in the photograph's near-sand coordinates, not screen space.
    // Its root shares the sand's clamped camera motion and fixed world scale.
    const vec2 origin=vec2(.460,.085), size=vec2(.260,.130);
    vec2 st=(nearQ-origin)/size;
    if(st.x<-.07 || st.x>1.10 || st.y<-.12 || st.y>1.05)return col;
    // Soft contact shadow at the root; fade the bottom stems into the sand.
    vec2 contact=(st-vec2(.88,.045))/vec2(.13,.045);
    col*=1.0-.27*exp(-dot(contact,contact));
    if(st.x>1.02 || st.y<0.0)return col;
    float bend=smoothstep(.07,.85,st.y)*(1.0-clamp(st.x,0.0,1.0));
    st.x-=bend*(.014*sin(t*1.1+st.y*1.8)+.024*wind);
    st.y-=bend*(.015*sin(t*1.35+st.x*2.9));
    vec4 grass=texture2D(dryGrass,clamp(vec2(st.x,1.0-st.y),0.0,1.0));
    float straw=smoothstep(.20,.81,sandLuma(grass.rgb));
    vec3 sunlit=mix(vec3(.13,.085,.052),vec3(.97,.81,.56),straw);
    grass.rgb=mix(sunlit,sunlit*vec3(.47,.54,.69),duneDusk);
    grass.a=1.0-(1.0-grass.a)*(1.0-.52*grass.a);
    return mix(col,grass.rgb,grass.a*smoothstep(0.0,.035,st.y));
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
    float wind=clamp(.52+1.65*tilt.x,-1.0,1.0);
    float gust=gustStrength(frame.x);

    vec3 sunlight=mix(vec3(1.0,.79,.47),vec3(.63,.60,.65),duneDusk);
    float nearEdge=duneEdges(nearQ.x).y;
    float nearCover=1.0-smoothstep(-pixel,pixel,nearQ.y-nearEdge);
    vec3 col=vec3(0);
    if(nearCover<1.0){
        vec2 midEdges=duneEdges(middle.x);
        float midCover=1.0-smoothstep(-pixel,pixel,middle.y-midEdges.x);
        if(midCover<1.0)col=farLandscape(farQ,pixel,wide);
        if(midCover>0.0){
            // Continue the same slip-face under the near lip when tilt uncovers a narrow strip.
            float floorY=midEdges.y+.002;
            vec2 midSample=vec2(middle.x,floorY+abs(middle.y-floorY));
            col=mix(col,slipFaceLight(photo(midSample),midSample,midEdges.x,0.0,pixel),midCover);
        }
        float midSpray=crestSpray(middle,midEdges.x,0.0,wind,gust);
        col=mix(col,sunlight,midSpray*(1.0-.30*duneDusk));
    }
    if(nearCover>0.0){
        vec3 sand=slipFaceLight(photo(nearQ),nearQ,nearEdge,1.0,pixel);
        sand=beetleTrail(sand,nearQ,pixel);
        sand=hoppingSand(sand,nearQ,nearEdge,wind,gust,pixel);
        sand=foregroundGrass(sand,nearQ,wind);
        col=mix(col,sand,nearCover);
    }
    float nearSpray=crestSpray(nearQ,nearEdge,1.0,wind,gust);
    col=mix(col,sunlight,nearSpray*(1.0-.30*duneDusk));
    return col;
}
