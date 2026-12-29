#version 300 es
precision highp float;
precision highp int;


uniform vec4 motion; // seconds, angular offset, tilt response, opening
uniform vec4 viewInfo; // aspect, pressing, angular subdivisions, relief subdivisions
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
// Each adjacent pair in this profile is swept into one ring.
// Keep the control points explicit. The ES 3 software driver on Android 15
// miscompiled the dynamically indexed constant array and lost the entire mesh.
vec2 prof(int id) {
             if (id<=0)return vec2(.032,-.030);
             if (id==1)return vec2(.032,.012);
             if (id==2)return vec2(.038,.023);
             if (id==3)return vec2(.295,.023);
             if (id==4)return vec2(.309,.017);
             if (id==5)return vec2(.321,.009);
             if (id==6)return vec2(.365,.009);
             if (id==7)return vec2(.374,.005);
             if (id==8)return vec2(.946,.005);
             if (id==9)return vec2(.969,.011);
             if (id==10)return vec2(.987,.017);
             if (id==11)return vec2(.997,.011);
             if (id==12)return vec2(1.,.002);
             if (id==13)return vec2(.999,-.020);
             return vec2(.990,-.029);
        }
void main(){

    int id=gl_VertexID,i=gl_InstanceID;
    vec2 corner=vec2(float(id%2),float((id/2)%2));
    xy=corner; norm=vec3(0,0,1); tangent=vec3(1,0,0); radius=0.; mote=vec2(0.);
    pos=vec3(0.);
#ifdef ROOM_PASS
    gl_Position=vec4(corner*2.-1.,0.,1.);

#endif
#ifdef DEPTH_PASS

        vec2 section=prof(i+id%2),line=prof(i+1)-prof(i);
        float angle=float(id/2)*(TAU/viewInfo.z);
        vec2 d=vec2(cos(angle),sin(angle));
        radius=section.x;
        xy=d*radius;
        vec2 spun=rot(motion.y-.86*((1.-motion.w)*(1.-motion.w)))*d;
        float lift=.80-.22*(1.-motion.w);
        pos=tilt(vec3(spun*radius,section.y))*lift+vec3(0.,.015-.095*(1.-motion.w),.105);
        norm=tilt(normalize(vec3(-spun*line.y,line.x)));
        tangent=tilt(vec3(-spun.y,spun.x,0.));
    gl_Position=vec4(projectLight(pos),1.);

#endif
#ifdef FLOOR_PASS

        vec2 v=vec2(float(id/2),float(i+id%2))/viewInfo.w*2.-1.;
        vec2 q=v*vec2(1.23,1.23/viewInfo.x);
        float h=terrain(q);
        pos=vec3(q,h);
        norm=normalize(vec3(h-terrain(q+vec2(.011,0)),h-terrain(q+vec2(0,.011)),.011));
        xy=q;
    gl_Position=vec4(pos.x,pos.y*viewInfo.x,-pos.z*.27,(1.-pos.z/5.8)*1.);

#endif
#ifdef WAX_PASS

        vec2 section=prof(i+id%2),line=prof(i+1)-prof(i);
        float angle=float(id/2)*(TAU/viewInfo.z);
        vec2 d=vec2(cos(angle),sin(angle));
        radius=section.x;
        xy=d*radius;
        vec2 spun=rot(motion.y-.86*((1.-motion.w)*(1.-motion.w)))*d;
        float lift=.80-.22*(1.-motion.w);
        pos=tilt(vec3(spun*radius,section.y))*lift+vec3(0.,.015-.095*(1.-motion.w),.105);
        norm=tilt(normalize(vec3(-spun*line.y,line.x)));
        tangent=tilt(vec3(-spun.y,spun.x,0.));
    gl_Position=vec4(pos.x,pos.y*viewInfo.x,-pos.z*.27,(1.-pos.z/5.8)*max(1.,viewInfo.x));

#endif
#ifdef DUST_PASS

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
    gl_Position=vec4(pos.x,pos.y*viewInfo.x,-pos.z*.27,(1.-pos.z/5.8)*max(1.,viewInfo.x));

#endif
}
