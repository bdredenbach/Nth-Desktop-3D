uniform sampler2D oilThickness;
uniform vec3 oilTouches[4]; // Screen UV and age in real seconds.

vec3 poolPlate(vec2 uv,float which){
    vec2 st=clamp(uv,.001,.999);
    return texture2D(backdrop,vec2((st.x+which)*.5,1.0-st.y)).rgb;
}

// The long swells pass through the slick. Short capillary waves are damped by the film.
vec2 swellSlope(vec2 q){
    float a=dot(q,vec2(16.0,43.0))-t*1.16+.88*sin(q.x*9.0+q.y*4.0);
    float b=dot(q,vec2(-37.0,23.0))-t*.85+.63*sin(q.y*13.0-.18*t);
    return vec2(.053,.121)*cos(a)+vec2(-.067,.048)*cos(b);
}
vec2 shortSlope(vec2 q){
    float a=dot(q,vec2(38.0,123.0))-t*2.5+1.4*sin(q.x*18.0-.32*t);
    float b=dot(q,vec2(-73.0,91.0))-t*1.84+1.7*sin(q.y*17.0+q.x*9.0);
    float patch=noise(q*vec2(11.0,14.0)-vec2(.11*t,.04*t));
    return (.29+.71*patch)*(vec2(.041,.106)*cos(a)+vec2(-.049,.062)*cos(b));
}

// Summing slopes bends both reflected branches and the film's specular color.
// The ring travels in short-screen-side units so it stays round on rotation.
vec2 touchSlope(vec2 uv){
    vec2 slope=vec2(0);
    for(int i=0;i<4;i++){
        vec3 tap=oilTouches[i];
        if(tap.z>=3.5)continue;
        vec2 d=(uv-tap.xy)*extent()*vec2(1.0,1.12);
        float radius=length(d), offset=radius-.37*tap.z;
        float width=.043+.016*tap.z;
        if(abs(offset)>3.0*width)continue;
        float wave=cos(offset*126.0)*exp(-offset*offset/(width*width));
        float energy=.34*exp(-tap.z*1.12)*smoothstep(0.0,.09,tap.z)*(1.0-smoothstep(2.7,3.5,tap.z));
        slope+=d/max(radius,.005)*wave*energy;
    }
    return slope;
}

vec2 oilFlow(vec2 q){
    // Backtrace different parts of the material through a shearing current.
    // The two eddies turn at different rates, stretching the edges and clear-water gaps.
    q+=vec2(.021*sin(t*.074+q.y*6.0),.011*sin(t*.10+q.x*9.0));
    vec2 a=q-vec2(.41,.63),b=q-vec2(.64,.28);
    q+=vec2(-a.y,a.x)*exp(-dot(a,a)*48.0)*(.50*sin(t*.12+.6));
    q+=vec2(-b.y,b.x)*exp(-dot(b,b)*65.0)*(.41*sin(t*.092+2.5));
    return q;
}

float filmAt(vec2 q){return texture2D(oilThickness,vec2(q.x,1.0-q.y)).r;}

// Transport a small cap of the existing film. The cutout, the travelling cap,
// and the thinning thread all live in the moving material's coordinates.
float driftingFilm(vec2 q){
    float base=filmAt(q);
    float cycle=floor(t/52.0);
    float age=mod(t,52.0)-3.0-8.0*hash(vec2(cycle,cycle));
    float duration=24.0+4.0*hash(vec2(cycle,7.2));
    if(age<=0.0 || age>=duration)return base;
    float phase=age/duration;
    // Source positions and outward normals measured on three edges of the film.
    float site=mod(cycle,3.0);
    vec2 lip=vec2(.526,.751),outward=normalize(vec2(-.45,1.0));
    if(site==1.0){lip=vec2(.492,.233);outward=normalize(vec2(.04,-1.0));}
    if(site==2.0){lip=vec2(.405,.214);outward=normalize(vec2(.19,-1.0));}
    if(resolution.x>resolution.y){
        if(site==0.0){lip=vec2(.720,.414);outward=normalize(vec2(.53,-1.0));}
        if(site==1.0){lip=vec2(.300,.604);outward=normalize(vec2(-.30,1.0));}
        if(site==2.0){lip=vec2(.780,.439);outward=normalize(vec2(.32,-1.0));}
    }
    vec2 tangent=vec2(-outward.y,outward.x);
    vec2 source=lip-outward*.006;
    vec2 delta=q-source;
    if(dot(delta,delta)>.15*.15)return base;
    float excursion=sin(PI*phase);
    vec2 travel=outward*(.095*excursion*excursion)+tangent*(.062*excursion*sin(TAU*phase));
    float gap=length(travel);
    float free=smoothstep(.025,.075,gap);
    vec2 radii=vec2(.026+.003*site,.016);
    vec2 local=vec2(dot(delta,tangent),dot(delta,outward))/radii;
    local.x+=.14*sin(local.y*2.8);
    float cut=1.0-smoothstep(.68,1.0,length(local));
    vec2 moved=delta-travel;
    float spin=.72*sin(TAU*phase)*excursion;
    vec2 coords=rot(spin)*vec2(dot(moved,tangent),dot(moved,outward));
    vec2 donor=source+tangent*coords.x+outward*(coords.y-.014*free);
    vec2 lens=coords/(radii*mix(vec2(1),vec2(.80,.76),free));
    lens.x+=.14*sin(lens.y*2.8);
    float piece=1.0-smoothstep(.68,1.0,length(lens));
    // Surface tension rounds the freed edge as adjacent oil flows into the notch.
    float feeding=free*exp(-dot(delta,delta)*620.0);
    float remaining=filmAt(q+outward*.006*feeding)*(1.0-cut*(1.0-.74*free));
    float material=remaining+piece*filmAt(donor);
    // A liquid neck narrows to a thread and pinches off. On approach it wets
    // the original edge again before the two thickness fields settle together.
    float neck=(1.0-smoothstep(.031,.056,gap))*smoothstep(.001,.014,gap);
    if(neck>0.0){
        vec2 root=source-.014*outward;
        float d=segment(q,root,source+travel);
        float width=mix(.0016,.007,neck);
        float thread=(1.0-smoothstep(.30*width,width,d))*neck;
        material=max(material,thread*filmAt(root));
    }
    return clamp(material,0.0,1.0);
}

vec3 interference(float thickness,float incidence){
    float cosOil=sqrt(1.0-(1.0-incidence*incidence)/(1.46*1.46));
    float path=TAU*2.0*1.46*thickness*cosOil;
    // Finite wavelength bands soften high-order fringes. The two reflected paths
    // have opposite phase at zero thickness (air/oil versus oil/water).
    vec3 fringe=.25*cos(path/vec3(610.0,514.0,435.0))
               +.50*cos(path/vec3(646.0,542.0,465.0))
               +.25*cos(path/vec3(681.0,576.0,487.0));
    vec3 bands=.5-.5*fringe;
    float pearl=dot(bands,vec3(.26,.57,.17));
    return mix(bands,vec3(pearl),.12+.32*smoothstep(360.0,850.0,thickness));
}

vec3 environment(vec2 uv,vec2 p){
    vec2 span=resolution/max(resolution.x,resolution.y);
    vec2 frame=(uv-.5)*span;
    vec2 plane=.5+frame*.91+tilt*.014;
    vec2 longWave=swellSlope(plane);
    vec2 ring=touchSlope(uv);
    vec2 flow=oilFlow(plane)+(longWave+ring)*.016;
    float material=driftingFilm(flow);
    float cover=smoothstep(.009,.062,material);
    vec2 slope=longWave+shortSlope(plane)*mix(1.0,.22,cover)+ring;
    vec3 n=normalize(vec3(-slope,1.0));
    vec3 eye=normalize(vec3(vec2(.42,-.67)+tilt*.81-frame*.45,.82));
    float incidence=clamp(dot(n,eye),.02,1.0);
    float grazing=1.0-incidence;
    float fresnel=.046+.954*grazing*grazing*grazing*grazing*grazing;

    // The submerged bed and the reflected sky move differently with the viewer.
    vec2 bedUV=.5+frame*.79+tilt*.052+slope*.026;
    vec2 skyCenter=vec2(.50,.52)+frame*.84;
    vec2 offset=-tilt*.088-slope*.31;
    // Reserve room at the edge of the photograph, even at full landscape tilt.
    vec2 room=mix(skyCenter,1.0-skyCenter,step(vec2(0),offset));
    vec2 skyUV=skyCenter+offset/(1.0+abs(offset)/room);
    vec3 sky=poolPlate(skyUV,0.0);
    vec3 bed=poolPlate(bedUV,1.0)*vec3(.50,.58,.60);
    vec3 reflected=sky*sky;
    vec3 water=mix(bed,vec3(.035,.071,.088),.33);
    water+=reflected*(.29+1.40*fresnel);
    float thickness=48.0+material*760.0;
    vec3 bands=interference(thickness,incidence);
    float skyLight=dot(sky,vec3(.25,.55,.20));
    float illumination=.09+.94*smoothstep(.06,.90,skyLight);
    // Iridescence is reflected light. A branch eclipsing the bright sky dims the
    // fringe even where the oil thickness and its underlying hue stay the same.
    float strength=illumination*(.66+.37*grazing);
    vec3 slick=water*mix(.88,.43,smoothstep(.06,.65,material))
               +bands*strength*mix(vec3(.86,.87,.93),sky,.24);
    // Near a vanishingly thin rim the neighboring fringes blend into a silver veil.
    float silver=(1.0-smoothstep(.038,.14,material))*.29;
    slick=mix(slick,water+reflected*.23,silver);
    // A pale glancing sky highlight rides the same moving slope on oil and bare water.
    vec3 halfVec=normalize(eye+normalize(vec3(-.46,.72,.62)));
    float highlight=pow(max(dot(n,halfVec),0.0),82.0);
    vec3 col=mix(water,slick,cover);
    return col+reflected*highlight*(.11+.12*cover);
}
