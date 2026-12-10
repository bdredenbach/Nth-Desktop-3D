precision highp float;
precision highp int;
attribute vec4 geometry;
attribute float edge;
uniform int layer;
uniform vec2 size, tilt;
uniform float pixels, clock;
uniform vec3 impact;
uniform vec3 spider;
varying vec2 uv;
varying float coverage, stretch;
void main(){
    vec2 p=geometry.xy;
    if(layer>=3){
        bool nearPlane=layer==3;
        float grain=geometry.z, phase=geometry.w*6.2832;
        float depth=nearPlane?mix(.58,1.0,grain):mix(.06,.40,grain);
        float fall=(.15+.58*depth)*(.84+.32*geometry.w);
        // Terminal fall plus a shared lateral gust; use its derivative for the exposure trail.
        float gust=.43*clock+phase*.18;
        float wind=fall*(.19+.10*sin(gust));
        vec2 drift=vec2(fall*(.19*clock-.10/.43*cos(gust)),-fall*clock);
        vec2 span=size+.16;
        p=mod(geometry.xy*span+drift+tilt*(nearPlane?.024+.062*depth:.011+.031*depth),span)-.08;
        float trail=max(2.1,pixels*(.0018+.023*length(vec2(wind,fall))));
        gl_PointSize=trail;
        uv=normalize(vec2(wind,fall)); // gl_PointCoord increases downward
        stretch=max(.85,pixels*mix(.0010,.0028,depth))/trail;
        coverage=mix(.21,.52,geometry.w)*(.85+.15*sin(gust+p.y*3.1));
        gl_Position=vec4(p/size*2.0-1.0,0.0,1.0);
        return;
    }
    vec2 flex=max(vec2(0.0),1.0-2.0*abs(p/size-.5));
    float d=distance(p,impact.xy);
    vec2 sway=vec2(.0035*sin(clock*.73+p.y*4.0),.009*sin(impact.z*29.0-d*32.0)*exp(-impact.z*4.0-d*5.0));
    p+=tilt*.032+sway*flex.x*flex.y;
    coverage=edge;
    stretch=1.0;
    uv=p/size;
    if(layer==0){
        // A subpixel dark core and feathered silver edge keep individual threads continuous.
        p+=geometry.zw*max(1.0/pixels,.00084);
    }else if(layer==1){
        stretch=geometry.w;
        gl_PointSize=max(1.0,2.0*geometry.z*pixels*stretch);
    }else{
        uv=geometry.zw;
        vec2 local=(uv-.5)*vec2(1.0,-1.0)*.139;
        float c=cos(spider.z),s=sin(spider.z);
        p+=mat2(c,s,-s,c)*local;
    }
    gl_Position=vec4(p/size*2.0-1.0,0.0,1.0);
}
