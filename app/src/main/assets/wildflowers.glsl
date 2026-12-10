uniform sampler2D sprigs, grasses, pollinators, portraitField;

// Ground coordinates use the short screen side, so the flowers retain their proportions on rotation.
struct Stem {
    vec2 root;
    float height, lean, kind, mirror;
};

float bedSpacing(float bed) { return .15+.071*bed+.039*bed*bed; }
float bedShift(float bed) { return .024+.020*bed+.009*bed*bed; }
float breeze(float x,float bed) {
    float front=mod(t-.88*x-1.25*bed+7.0,34.0);
    return smoothstep(6.0,9.8,front)*(1.0-smoothstep(10.0,16.2,front));
}
Stem meadowStem(float cell,float bed) {
    vec2 key=vec2(cell+40.0,bed+3.0);
    float seed=hash(key), variety=hash(key+12.3), span=bedSpacing(bed);
    float x=(cell+(seed-.5)*.63)*span;
    float depth=(.40-.117*bed-.022*bed*bed)*extent().y;
    float h=(.19+.131*bed+.060*bed*bed)*mix(.77,1.20,variety);
    float wave=sin(t*(.70+.16*seed)+x*5.4+bed*1.62);
    float stemBeat=sin(t*(1.05+.62*variety)+seed*TAU);
    float gust=breeze(x,bed);
    Stem s;
    s.root=vec2(x,depth+(.046*sin(2.8*x+bed)+.065*(seed-.5))*extent().y)
                 +tilt*bedShift(bed)*vec2(1.0,.56);
    s.height=h;
    s.lean=h*((seed-.5)*.25+.031*wave+.016*stemBeat+
                  gust*(.102+.037*sin(1.9*t-x*4.0+seed)));
    // Each run of eight includes each species once. Neighboring beds have different phases.
    float block=floor((cell+4.0)/8.0);
    float cluster=bed<.5?7.0:(bed<1.5?5.0:1.0);
    s.kind=mod(3.0*cell+cluster+block*5.0,8.0);
    s.mirror=variety>.5?1.0:-1.0;
    return s;
}
float bow(float y) { return y*(.28+.72*y); }
vec2 bloomCenter(Stem s) {
    // Botanical centers in the photographed 4x2 sheet (from the bottom of each cell).
    vec2 head=vec2(.51,.76);
    if(s.kind==1.0)head=vec2(.48,.76);
    if(s.kind==2.0)head=vec2(.47,.81);
    if(s.kind==3.0)head=vec2(.51,.85);
    if(s.kind==4.0)head=vec2(.48,.87);
    if(s.kind==5.0)head=vec2(.53,.79);
    if(s.kind==6.0)head=vec2(.53,.87);
    if(s.kind==7.0)head=vec2(.52,.84);
    return s.root+vec2((head.x-.5)*s.height*.75*s.mirror+s.lean*bow(head.y),head.y*s.height);
}
vec4 stemLayer(vec2 ground,float bed,float cell) {
    Stem s=meadowStem(cell,bed);
    float y=(ground.y-s.root.y)/s.height;
    float x=.5+s.mirror*(ground.x-s.root.x-s.lean*bow(clamp(y,0.0,1.0)))/(.75*s.height);
    vec2 tile=vec2(mod(s.kind,4.0),floor(s.kind*.25));
    vec2 uv=clamp(vec2(x,1.0-y),.003,.997);
    vec4 leaf=texture2D(sprigs,(tile+uv)/vec2(4,2));
    // Mask after sampling so neighboring pixels can calculate a consistent mip level.
    if(y<=0.0 || y>=1.0 || x<=0.0 || x>=1.0)return vec4(0);
    float cover=smoothstep(.04,.38-.043*bed,y);
    vec3 light=mix(vec3(.82,.83,.71),vec3(1.06,1.01,.90),y);
    return vec4(leaf.rgb*light,leaf.a)*cover;
}
vec4 overStem(vec4 front,vec4 back) {
    return front+(1.0-front.a)*back;
}
void flowerBed(inout vec3 rgb,vec2 ground,float bed) {
    if(ground.y>(.47-.117*bed-.022*bed*bed)*extent().y+
            1.22*(.19+.131*bed+.06*bed*bed)+.11)return;
    float center=floor((ground.x-tilt.x*bedShift(bed))/bedSpacing(bed)+.5);
    float left=center-1.0;
    // A given stem always uses the same texture lookup across neighboring pixels.
    // Its lookup switches to another stem only on the far side of its cell.
    vec4 a=stemLayer(ground,bed,left+mod(-left,3.0));
    vec4 b=stemLayer(ground,bed,left+mod(1.0-left,3.0));
    vec4 c=stemLayer(ground,bed,left+mod(2.0-left,3.0));
    // Composite in the original left-to-right order, including across cell boundaries.
    float first=mod(left,3.0);
    vec4 row=first==0.0?overStem(c,overStem(b,a)):
             (first==1.0?overStem(a,overStem(c,b)):overStem(b,overStem(a,c)));
    rgb=row.rgb+rgb*(1.0-row.a);
}
float shafts(vec2 uv) {
    float cycle=mod(t+3.0,57.0);
    float sunbreak=smoothstep(7.0,13.0,cycle)*(1.0-smoothstep(19.0,28.0,cycle));
    vec2 p=(uv-.5)*extent();
    float axis=p.x+.38*p.y+.025*sin(.14*t)-.018*tilt.x;
    float spread=.75+.38*(1.0-uv.y);
    float band=(axis+.26)/spread;
    float streak=.65*exp(-38.0*band*band)+.60*exp(-780.0*(band+.14)*(band+.14))
                +.49*exp(-310.0*(band-.18)*(band-.18));
    float air=.54+.46*noise(vec2(axis*5.0,.9*uv.y+t*.07));
    return sunbreak*streak*air*(.32+.68*uv.y);
}
// Ease to rest on the actual moving bloom. Flight is free only between contacts.
vec2 flight(vec2 a,vec2 b,float age,float arch,float phase,out vec2 heading) {
    float u=clamp(age,0.0,1.0), f=u*u*(3.0-2.0*u);
    float wing=sin(PI*f), side=sin(TAU*f+phase), lift=arch+.025*side;
    vec2 line=b-a, normal=vec2(-line.y,line.x)/max(.001,length(line));
    vec2 flutter=vec2(.032*sin(TAU*f*1.4+phase),lift)+normal*.035*side;
    vec2 slope=line+PI*cos(PI*f)*flutter+wing*vec2(.28*cos(TAU*f*1.4+phase),.157*cos(TAU*f+phase));
    heading=normalize(slope+vec2(.0001,0));
    return mix(a,b,f)+wing*flutter;
}
void fieldVisitor(inout vec3 col,vec2 ground,float offset,float bed) {
    float clock=t+offset, visit=floor(clock/31.0), age=mod(clock,31.0)-2.7;
    if(t<=0.0 || age<0.0 || age>18.5)return;
    vec2 id=vec2(visit,bed);
    float species=mod(visit+(bed-1.0)*2.0,3.0);
    float dir=hash(id+5.2)>.5?1.0:-1.0;
    float span=extent().x, spacing=bedSpacing(bed);
    float cell=floor((hash(id+3.6)-.5)*.60*span/spacing+.5);
    Stem first=meadowStem(cell,bed);
    if(first.kind==6.0){
        cell+=cell>0.0?-1.0:1.0;
        first=meadowStem(cell,bed);
    }
    float stepDir=abs((cell+dir)*spacing)>.43*span?-dir:dir;
    Stem next=meadowStem(cell+stepDir,bed);
    if(next.kind==6.0)next=meadowStem(cell-stepDir,bed);
    vec2 a=bloomCenter(first), b=bloomCenter(next), direction, pos;
    float settled=0.0,phase=visit*2.4+bed;
    if(age<4.5){
        pos=flight(vec2(-dir*(span*.5+.16),a.y+.24),a,age/4.5,.12,phase,direction);
    }else if(age<8.6){
        pos=a;direction=normalize(vec2(dir,.66));settled=1.0;
    }else if(age<12.8){
        pos=flight(a,b,(age-8.6)/4.2,.12+.055*species,phase,direction);
    }else if(age<15.9){
        pos=b;direction=normalize(vec2(dir,.82));settled=1.0;
    }else{
        pos=flight(b,vec2(dir*(span*.5+.18),b.y+.23),(age-15.9)/2.6,.13,phase,direction);
    }
    float rest=smoothstep(4.05,4.50,age)*(1.0-smoothstep(8.6,9.05,age))
              +smoothstep(12.35,12.8,age)*(1.0-smoothstep(15.9,16.35,age));
    vec2 feeding=normalize(vec2(dir,.65+.17*sin(age*1.3+phase)));
    // Rotate along the shortest arc so touchdown never flips the specimen.
    float angle=atan(direction.y,direction.x);
    float delta=atan(feeding.y,feeding.x)-angle;
    angle+=atan(sin(delta),cos(delta))*rest;
    direction=vec2(cos(angle),sin(angle));
    pos+=feeding*settled*.0018*sin(5.1*age);
    float size=(species==2.0?.097:(species==1.0?.051:.071))*(.78+.13*bed);
    vec2 d=(ground-pos)/size;
    if(dot(d,d)>.57)return;
    vec2 q=vec2(dot(d,vec2(direction.y,-direction.x)),-dot(d,direction));
    float beat=.5+.5*cos(t*(species==2.0?16.0:40.0)+phase);
    float reach=mix(species==2.0?.48:.74,1.0,beat);
    float outer=smoothstep(.09,.34,abs(q.x));
    vec2 flyUV=.5+vec2(q.x/mix(1.0,reach,outer),q.y);
    vec2 restUV=.5+q;
    vec4 insect=mix(texture2D(pollinators,(vec2(species,0)+clamp(flyUV,.003,.997))/vec2(4,2)),
                    texture2D(pollinators,(vec2(species,1)+clamp(restUV,.003,.997))/vec2(4,2)),rest);
    col=col*(1.0-insect.a)+insect.rgb*vec3(1.02,.98,.90);
}

vec3 environment(vec2 uv,vec2 physical) {
    vec2 e=extent(),ground=vec2(physical.x,uv.y*e.y);
    float aspect=resolution.x/resolution.y;
    float photoAspect=aspect<1.0?2.0/3.0:1.5;
    vec2 plate=.5+(uv-.5)*vec2(min(1.0,aspect/photoAspect),min(1.0,photoAspect/aspect))*.94-tilt*.007;
    float near=1.0-smoothstep(.10,.72,plate.y);
    float gust=breeze(ground.x,0.0);
    plate.x+=near*near*(.0016*sin(plate.x*23.0+t*.87)+.0046*gust*sin(.6*t+plate.y*15.0));
    vec3 col=aspect<1.0?texture2D(portraitField,vec2(plate.x,1.0-plate.y)).rgb:photo(plate);
    flowerBed(col,ground,0.0);
    flowerBed(col,ground,1.0);
    fieldVisitor(col,ground,0.0,1.0);
    // The grass strip hides the lower parts of middle stems and shifts in front of them.
    float grassWidth=max(1.9,e.x*1.22),grassHeight=grassWidth/1.5;
    float base=.52+.34*min(1.0,e.y/grassHeight);
    vec2 grassUV=vec2(.52+physical.x/grassWidth,base-ground.y/grassHeight)-tilt*vec2(.044,-.016);
    float tip=1.0-grassUV.y;
    grassUV.x-=tip*tip*(.011*sin(4.1*ground.x+1.3*t)+.020*breeze(ground.x,1.4));
    if(grassUV.y>0.0 && grassUV.y<1.0){
        vec4 blades=texture2D(grasses,grassUV);
        col=mix(col,blades.rgb,blades.a);
    }
    flowerBed(col,ground,2.0);
    fieldVisitor(col,ground,17.0,2.0);
    float rays=shafts(uv);
    return col+(1.0-col)*vec3(.31,.23,.12)*rays;
}
