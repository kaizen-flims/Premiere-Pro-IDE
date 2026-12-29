#version 300 es
precision highp float;
precision highp int;
uniform int kind;
uniform int stage;
uniform vec4 motion; // seconds, angular offset, tilt response, opening
uniform vec4 viewInfo; // aspect, pressing, spin speed, spare
out vec3 pos;
out vec3 norm;
out vec3 tangent;
out vec2 xy;
out float radius;
out vec2 mote;
const float TAU=6.2831853;
const vec3 lightDir=vec3(-.5367,.6485,.5397);
vec3 projectLight(vec3 p){
    vec3 l=normalize(lightDir), side=normalize(cross(vec3(0,1,0),l));
    return vec3(dot(side,p)/2.2,dot(cross(l,side),p)/2.2,-dot(l,p)/3.);
}
float hash(vec2 p){
    vec3 x=fract(vec3(p.xyx)*vec3(.1031,.1030,.0973));
    x+=dot(x,x.yzx+33.33);
    return fract((x.x+x.y)*x.z);
}
float noise(vec2 v){
    vec2 i=floor(v),w=fract(v); w=w*w*(3.-2.*w);
    return mix(mix(hash(i),hash(i+vec2(1,0)),w.x),mix(hash(i+vec2(0,1)),hash(i+1.),w.x),w.y);
}
// Displaced basalt relief. The slopes are used for the dusting of metal.
float terrain(vec2 q){
    q=mat2(.82,.57,-.57,.82)*q;
    float r=noise(q*2.6);
    return -.68+.088*r+.056*noise(q*vec2(4.,10.)+r)+.025*noise(q*24.)+.014*noise(q*58.);
}
mat2 rot(float a){float c=cos(a),s=sin(a); return mat2(c,s,-s,c);}
vec3 tilt(vec3 q){
    q.yz=rot(.335+.072*sin(motion.x*.65)+motion.z*.23+1.13*(1.-motion.w))*q.yz;
    q.xz=rot(-.195-.074*cos(motion.x*.51)+.29*(1.-motion.w))*q.xz;
    return q;
}
// Lathe cross section. Each adjacent pair is swept into a separate ring.
const vec2 profile[15]=vec2[](
 vec2(.032,-.030),vec2(.032,.012),vec2(.038,.023),
 vec2(.295,.023),vec2(.309,.017),vec2(.321,.009),vec2(.365,.009),
 vec2(.374,.005),vec2(.946,.005),vec2(.969,.011),
 vec2(.987,.017),vec2(.997,.011),vec2(1.,.002),vec2(.999,-.020),vec2(.990,-.029));
void main(){
    int id=gl_VertexID,i=gl_InstanceID;
    vec2 corner=vec2(float(id%2),float((id/2)%2));
    xy=corner; norm=vec3(0,0,1); tangent=vec3(1,0,0); radius=0.; mote=vec2(0.);
    pos=vec3(0.);
    if(kind==3){gl_Position=vec4(corner*2.-1.,0.,1.);return;}
    if(kind==1){
        vec2 v=vec2(float(id/2),float(i+id%2))/128.*2.-1.;
        vec2 q=v*vec2(1.23,1.23/viewInfo.x);
        float h=terrain(q);
        pos=vec3(q,h);
        norm=normalize(vec3(h-terrain(q+vec2(.011,0)),h-terrain(q+vec2(0,.011)),.011));
        xy=q;
    }else if(kind==0){
        vec2 section=profile[i+id%2],line=profile[i+1]-profile[i];
        float angle=float(id/2)*(TAU/384.);
        vec2 d=vec2(cos(angle),sin(angle));
        radius=section.x;
        xy=d*radius;
        vec2 spun=rot(motion.y-.86*pow(1.-motion.w,2.))*d;
        float lift=.80-.22*(1.-motion.w);
        pos=tilt(vec3(spun*radius,section.y))*lift+vec3(0.,.015-.095*(1.-motion.w),.105);
        norm=tilt(normalize(vec3(-spun*line.y,line.x)));
        tangent=tilt(vec3(-spun.y,spun.x,0.));
    }else{
        float index=float(i);
        vec3 seed=vec3(hash(vec2(index,17.)),hash(vec2(2.,index)),hash(vec2(index,97.)));
        float phase=fract(seed.z+motion.x*(.035+.047*seed.y));
        float burst=motion.w*(2.-motion.w);
        float a=seed.x*TAU;
        vec2 p=(.52+seed.y*.92)*vec2(cos(a),sin(a))*burst;
        p+=vec2(.094*sin(13.*seed.x+motion.x*.52),phase*.56-.28);
        vec2 off=corner*2.-1.;
        pos=vec3(p+off*(.003+.010*pow(seed.y,5.)),.75*seed.x);
        xy=off;
        mote=vec2(sin(phase*3.14159)*(.44+.56*pow(.5+.5*sin(a*4.+motion.x*2.4),7.)),seed.y);
    }
    gl_Position=stage==1 ? vec4(projectLight(pos),1.) :
        vec4(pos.x,pos.y*viewInfo.x,-pos.z*.27,(1.-pos.z/5.8)*(kind==1 ? 1. : max(1.,viewInfo.x)));
}