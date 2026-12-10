uniform sampler2D marshReeds, frogPerch;

vec2 bayouUV(vec2 uv){
    return vec2(.515,.48)+(uv-.5)*.91*resolution/max(resolution.x,resolution.y);
}
// Follow the inlet behind the knees, leaving bark and bank vegetation still.
float openWater(vec2 q){
    float left=smoothstep(.29,.49,q.x),right=smoothstep(.65,.90,q.x);
    float shore=.378+.075*left-.047*right-.012*cos(q.x*19.0);
    return 1.0-smoothstep(shore-.018,shore,q.y);
}
vec2 surfaceWave(vec2 q){
    float a=sin(128.0*q.y+5.3*q.x-.82*t+.72*sin(17.0*q.x+.21*t));
    float b=sin(223.0*q.y-13.0*q.x+1.13*t+.9*a);
    return vec2(.00165*a+.00068*b,.00076*b+.00042*a);
}

// Each depth band visits only the insect cell covering this pixel. A flight and
// its soft halo stay inside the cell, including during an evasive turn.
vec3 lanterns(vec2 q,vec2 touch,float layer,float water){
    float level=.433-.061*layer;
    float reflected=q.y<level?1.0:0.0;
    if(reflected>.5){
        if(water<.005)return vec3(0);
        q.y=2.0*level-q.y;
        q.x+=.0016*sin(q.y*281.0-.89*t+layer);
    }
    vec2 cellSize=vec2(.080+.028*layer,.067+.028*layer);
    vec2 grid=vec2(q.x+.037*layer,q.y-level)/cellSize;
    vec2 id=floor(grid);
    if(id.y<0.0 || id.y>2.0)return vec3(0);
    vec2 seed=id+vec2(31.8,8.2)*layer;
    float inhabitant=hash(seed+1.3);
    if(inhabitant<.19+.09*id.y)return vec3(0);
    float turn=hash(seed+7.2),tempo=hash(seed+19.7);
    float phase=t*(.43+.28*turn)+turn*TAU;
    vec2 pos=.30+.40*vec2(hash(seed+3.1),hash(seed+5.7));
    pos+=vec2(.106*sin(phase)+.043*sin(2.3*phase+tempo),
              .105*cos(.81*phase+turn)+.050*sin(1.93*phase));
    vec2 home=(id+pos)*cellSize+vec2(-.037*layer,level);
    vec2 delta=home-touch;
    float evade=(1.0-smoothstep(.012,.17,length(delta)))*smoothstep(0.0,.15,touchAge)*exp(-touchAge*1.32);
    pos=clamp(pos+delta/max(.002,length(delta))*.37*evade,.12,.88);
    // A bright abdomen briefly appears, then the insect goes dark between signals.
    float cycle=fract(t*(.24+.19*tempo)+inhabitant*3.9);
    float flash=(cycle-.22)/(.060+.049*turn),echo=(cycle-.44)/.054;
    float pulse=exp(-flash*flash);
    if(tempo>.68)pulse+=.50*exp(-echo*echo);
    if(pulse<.005)return vec3(0);
    vec2 d=(fract(grid)-pos)*cellSize;
    if(reflected>.5)d*=vec2(1.35,.67);
    float px=.91/max(resolution.x,resolution.y);
    float core=max(.00074+.00056*layer,px*.80);
    float r=length(d)/core;
    float glow=exp(-r*r*.83)+.33*exp(-r*r*.094)+.070*exp(-r*r*.014);
    vec3 color=mix(vec3(.82,1.0,.32),vec3(1.0,.72,.23),turn);
    if(reflected>.5)glow*=water*(.10+.22*smoothstep(-.7,.7,sin(q.y*1150.0+t*1.3)));
    return mix(color,vec3(1.0,.98,.72),.34*exp(-r*r))*pulse*glow;
}

vec2 striderStop(float stepId){
    return vec2(.40+.23*hash(vec2(stepId,8.7)),.23+.086*hash(vec2(stepId,2.1)));
}
vec3 waterStrider(vec3 col,vec2 uv,float water){
    if(water<.5 || uv.y<.14 || uv.y>.40)return col;
    float time=t*.18+1.54,stepId=floor(time);
    vec2 a=striderStop(stepId),b=striderStop(stepId+1.0);
    float progress=smoothstep(.08,.53,fract(time));
    vec2 p=(uv-mix(a,b,progress))*extent()+tilt*.018;
    float sincePush=(fract(time)-.08)/.18;
    if(sincePush>0.0 && sincePush<1.55){
        vec2 wake=(uv-a)*extent()+tilt*.018;
        float ring=length(wake*vec2(1.0,2.4))-(.005+.046*sincePush);
        float relief=sin(ring*1550.0)*exp(-abs(ring)*470.0);
        col+=vec3(.060,.067,.072)*relief*exp(-1.9*sincePush)*smoothstep(0.0,.12,sincePush);
    }
    if(dot(p,p)>.0025)return col;
    vec2 previous=(a-striderStop(stepId-1.0))*extent(),next=(b-a)*extent();
    float oldAngle=atan(previous.y,previous.x),turn=atan(next.y,next.x)-oldAngle;
    float angle=oldAngle+smoothstep(.0,.16,fract(time))*atan(sin(turn),cos(turn));
    vec2 heading=vec2(cos(angle),sin(angle)),side=vec2(-heading.y,heading.x);
    vec2 local=vec2(dot(p,heading),dot(p,side));
    float pixel=1.0/min(resolution.x,resolution.y);
    float kick=sin(PI*progress);
    float d=length(local/vec2(.0075,.0022));
    float ink=1.0-smoothstep(.65,1.0+.25*pixel/.0022,d);
    float glint=0.0;
    local.y=abs(local.y);
    for(int i=0;i<3;i++){
        float leg=float(i);
        vec2 hip=vec2(.004-leg*.003,.0012);
        vec2 foot=vec2(.009-leg*.009-kick*.004,.009+.009*sin(leg*1.75));
        vec2 joint=mix(hip,foot,.56)+vec2(.002,.0018);
        float wire=min(segment(local,hip,joint),segment(local,joint,foot));
        ink=max(ink,.80*(1.0-smoothstep(.00045,.00045+pixel,wire)));
        float pit=length((local-foot)*vec2(.88,1.48));
        glint+=.10*(1.0-smoothstep(.0003,.0015+pixel,abs(pit-.0024)));
    }
    return mix(col,vec3(.096,.10,.074),ink*.86)+vec3(glint)*water;
}

vec4 treefrog(vec2 uv){
    if(min(uv.x,uv.y)<0.0 || max(uv.x,uv.y)>1.0)return vec4(0);
    // Inflate the pale throat and flank locally. Feet, eye and limb stay anchored.
    vec2 throat=(uv-vec2(.29,.448))/vec2(.090,.080);
    vec2 flank=(uv-vec2(.40,.435))/vec2(.102,.100);
    float breath=sin(2.4*t+.23*sin(.7*t));
    uv.y+=breath*(.004*exp(-dot(flank,flank))-.014*exp(-dot(throat,throat)));
    vec4 frog=texture2D(frogPerch,uv);
    frog.rgb*=vec3(.79,.81,.79);
    return frog;
}

vec3 environment(vec2 uv,vec2 p){
    vec2 q=bayouUV(uv)+tilt*.008;
    vec2 tap=bayouUV(touchPoint)+tilt*.008;
    float water=openWater(q);
    vec2 offset=surfaceWave(q)*water*smoothstep(.0,.32,.46-q.y);
    if(touchAge<2.4 && openWater(tap)>.75 && water>.01){
        vec2 d=(q-tap)*vec2(1.0,2.8);
        float ring=length(d)-touchAge*.085;
        offset+=normalize(d+vec2(.00001))*water*.0025*cos(402.0*ring)*
                exp(-abs(ring)*83.0-1.45*touchAge)*smoothstep(.0,.08,touchAge);
    }
    vec3 col=photo(q+offset)*vec3(.89,.92,.98);
    col=waterStrider(col,uv,water);

    // Keep the perch tied to the right bank in either orientation.
    vec2 shortSpace=uv*extent();
    float perchWidth=.64;
    vec2 perchSize=vec2(perchWidth,perchWidth*802.0/1960.0);
    vec2 perchBase=vec2(extent().x-.48,.23*extent().y);
    vec2 local=shortSpace+tilt*.040-perchBase;
    vec2 perchUV=vec2(local.x/perchSize.x,.5-local.y/perchSize.y);
    if(water>.01 && perchUV.y>.76 && perchUV.y<2.05){
        vec2 reflection=vec2(perchUV.x+offset.x*.84,1.84-perchUV.y+offset.y*5.0);
        vec4 echo=treefrog(reflection);
        col=mix(col,echo.rgb*vec3(.64,.71,.77),echo.a*.22*water);
    }
    for(int i=0;i<3;i++){
        float layer=float(i);
        vec2 shift=tilt*(.011+.009*layer);
        col+=lanterns(q+shift,tap+shift,layer,water);
    }
    vec4 frog=treefrog(perchUV);
    col=mix(col,frog.rgb,frog.a);

    // Close sedges enter from outside the frame. Wind bends the tips, leaving their roots fixed.
    float height=min(.60*extent().y,1.13);
    vec2 reedSize=vec2(height*2.0/3.0,height);
    vec2 reed=(shortSpace+tilt*.054+vec2(reedSize.x*.37,.09))/reedSize;
    float reach=clamp(reed.y,0.0,1.0);
    reed.x+=reach*reach*(.020*sin(.71*t+reed.y*2.6)+.009*sin(1.53*t+reed.x*4.1));
    if(min(reed.x,reed.y)>=0.0 && max(reed.x,reed.y)<=1.0){
        vec4 grass=texture2D(marshReeds,vec2(reed.x,1.0-reed.y));
        col=mix(col,grass.rgb*vec3(.66,.74,.75),grass.a);
    }
    return col;
}
