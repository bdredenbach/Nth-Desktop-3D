precision highp float;
precision highp int;
uniform int layer;
uniform sampler2D garden, animal;
uniform vec2 size, tilt, stride;
varying vec2 uv;
varying float coverage, stretch;
void main(){
    if(layer==3){
        vec2 n=gl_PointCoord*2.0-1.0;
        float blur=1.0-smoothstep(.02,1.0,dot(n,n));
        float glint=1.0-smoothstep(0.0,.35,length(n+vec2(.21,.24)));
        gl_FragColor=vec4(mix(vec3(.81,.86,.82),vec3(1.0,.98,.88),glint),
                           coverage*blur*(.63+.37*glint*(1.0-stretch)));
    }else if(layer==0){
        float feather=1.0-smoothstep(.15,1.0,abs(coverage));
        float sheen=.43+.17*sin(uv.x*13.0+uv.y*6.0+tilt.x);
        gl_FragColor=vec4(vec3(.85,.87,.79),feather*sheen);
    }else if(layer==1){
        vec2 n=(gl_PointCoord-.5)*2.0;
        n.x*=stretch;
        float d=dot(n,n);
        if(d>=1.0)discard;
        float z=sqrt(1.0-d);
        vec2 lens=.5+(uv-.5)*size/max(size.x,size.y)*.45-vec2(n.x,n.y)*.32;
        vec3 transmitted=texture2D(garden,vec2(lens.x,1.0-lens.y)).rgb;
        float rim=pow(1.0-z,1.7);
        vec3 color=transmitted*(.54+.41*z)+vec3(.39,.47,.45)*rim;
        float glint=1.0-smoothstep(.08,.44,distance(n,vec2(-.32,-.43)+tilt*.07));
        color+=vec3(1.15,1.15,1.08)*glint+vec3(.17,.20,.17)*max(n.y,0.0)*z;
        gl_FragColor=vec4(color+vec3(.24,.25,.22)*pow(z,6.0),(1.0-smoothstep(.78,1.0,d))*coverage);
    }else{
        vec2 q=uv;
        float reach=smoothstep(.10,.37,abs(q.x-.5));
        float pair=floor(clamp(q.y,0.0,.999)*4.0);
        float beat=sin(stride.x+3.1416*(pair+step(.5,q.x)));
        q.y+=stride.y*reach*.028*beat;
        q.x+=stride.y*reach*.012*cos(stride.x+pair*3.1416)*sign(q.x-.5);
        vec4 body=texture2D(animal,clamp(q,.001,.999));
        gl_FragColor=vec4(body.rgb*vec3(.91,.88,.81),body.a);
    }
}
