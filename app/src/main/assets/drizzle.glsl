// Shared terminal fall, crosswind and exposure shape for the outdoor rain in both scenes.
vec2 drizzleDrift(float fall,float gust,float clock){
    return vec2(fall*(.19*clock-.10/.43*cos(gust)),-fall*clock);
}
vec2 drizzleVelocity(float fall,float gust){
    return vec2(fall*(.19+.10*sin(gust)),-fall);
}
float drizzleExposure(vec2 point,vec2 axis,float width){
    float along=dot(point,axis);
    float side=dot(point,vec2(-axis.y,axis.x));
    return (1.0-smoothstep(0.0,width,abs(side)))
        *smoothstep(-.49,-.19,along)*(1.0-smoothstep(.22,.49,along));
}
