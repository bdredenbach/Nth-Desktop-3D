precision highp float;
precision highp int;
uniform int layer;
uniform sampler2D garden, animal, elm;
uniform float pixels;
uniform vec2 size, tilt, stride;
varying vec2 uv;
varying float coverage, stretch;
void main(){
    if(layer>=3){
        vec2 point=gl_PointCoord-.5;
        float along=dot(point,uv);
        float side=dot(point,vec2(-uv.y,uv.x));
        float crossSection=1.0-smoothstep(0.0,stretch,abs(side));
        float exposure=smoothstep(-.49,-.19,along)*(1.0-smoothstep(.22,.49,along));
        float alpha=coverage*crossSection*exposure;
        if(layer==4){
            vec2 twigUV=(gl_FragCoord.xy/pixels-tilt*.032)/size;
            alpha*=1.0-texture2D(elm,clamp(vec2(twigUV.x,1.0-twigUV.y),.001,.999)).a;
        }
        vec3 light=mix(vec3(.72,.79,.76),vec3(.96,.97,.88),.5+along);
        gl_FragColor=vec4(light,alpha);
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
