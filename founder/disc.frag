#version 300 es
precision highp float;
precision highp int;


uniform vec4 motion;
uniform float backdropFade;
uniform vec4 viewInfo;
uniform sampler2D stamp;
uniform sampler2D room;
uniform highp sampler2D shadowTex;
in vec3 pos;
in vec3 norm;
in vec3 tangent;
in vec2 xy;
in float radius;
in vec2 mote;
out vec4 color;
const float PI=3.14159265;
const vec3 L=vec3(-.5367,.6485,.5397);
float sat(float f){return clamp(f,0.,1.);}
float grain(vec2 p){
    vec3 v=fract(p.xyx*vec3(.1031,.0973,.1099));v+=dot(v,v.yzx+33.33);
    return fract((v.x+v.y)*v.z);
}
vec3 lightCoord(vec3 p){
    vec3 l=normalize(L), side=normalize(cross(vec3(0,1,0),l));
    return .5+.5*vec3(dot(side,p)/2.2,dot(cross(l,side),p)/2.2,-dot(l,p)/3.);
}
float lit(vec3 coord){
    return step(coord.z-.0038,texture(shadowTex,coord.xy).r);
}
float shadow(vec3 p){
    vec3 c=lightCoord(p);
    float value=0.;
    for(int i=0;i<8;i++){
        float a=float(i)*2.4;
        value+=lit(c+vec3(vec2(cos(a),sin(a))*(.002+float(i)*.0015),0.));
    }
    return value*.125;
}
// A panoramic studio light probe baked once into a linear mipmapped texture.
vec3 studio(vec2 uv){
    vec2 q=(uv-.5)*vec2(2.*PI,PI);
    vec3 d=vec3(cos(q.y)*sin(q.x),sin(q.y),cos(q.y)*cos(q.x));
    float left=exp(-pow(abs(d.x+.46)*6.,4.)-pow(abs(d.y-.4)*1.3,4.))*smoothstep(-.2,.45,d.z);
    float rim=exp(-pow(abs(d.y+.63)*9.,2.))*smoothstep(-.12,.5,d.x);
    float edge=pow(sat(dot(d,normalize(vec3(1.,.5,.12)))),24.);
    return vec3(.009,.0095,.011)+vec3(1.,.87,.68)*left*.77+vec3(.54,.68,1.)*rim*.62+
        vec3(1.,.95,.87)*edge*.72+vec3(.28,.24,.2)*pow(sat(d.y),4.);
}
vec3 ibl(vec3 d,float roughness){
    vec2 uv=vec2(atan(d.x,d.z)*(.5/PI)+.5,asin(clamp(d.y,-1.,1.))/PI+.5);
    return textureLod(room,uv,roughness*5.).rgb*3.2;
}
// GGX normal distribution, Smith visibility and Schlick Fresnel.
vec3 brdf(vec3 n,vec3 v,vec3 l,vec3 base,float metal,float rough){
    vec3 h=normalize(l+v);
    float nv=max(.001,dot(n,v)),nl=max(.0,dot(n,l)),nh=sat(dot(n,h));
    float a2=rough*rough*rough*rough;
    float d=nh*nh*(a2-1.)+1.;
    float D=a2/(PI*d*d+.00001);
    float k=(rough+1.)*(rough+1.)*.125;
    float vis=.25/((nv*(1.-k)+k)*(nl*(1.-k)+k));
    vec3 f0=mix(vec3(.04),base,metal);
    vec3 f=mix(f0,vec3(1.),pow(1.-sat(dot(v,h)),5.));
    return nl*(D*vis*f+(1.-f)*(1.-metal)*base/PI);
}
float shaft(vec3 q,vec3 eye){
    // Low sample count, jittered in screen space, clipped by the actual shadow map.
    float sum=0.;
    float jit=grain(gl_FragCoord.xy);
    for(int i=0;i<8;i++){
        vec3 p=q+eye*((float(i)+jit)*.16);
        float width=dot(p.xy,vec2(.76,.65))+.21+.11*p.z;
        sum+=lit(lightCoord(p))*exp(-width*width*14.)*exp(-2.*abs(p.z));
    }
    return sum*.125*smoothstep(-.38,1.0,q.y);
}
vec3 finish(vec3 c){
    c=max(c,vec3(0.));
    vec3 film=(c*(2.51*c+.03))/(c*(2.43*c+.59)+.14);
    return pow(clamp(film,0.,1.),vec3(.45455));
}
float ring(float r,float a,float w){return 1.-smoothstep(w,w+.0017,abs(r-a));}
void main(){
#ifdef ROOM_PASS
 color=vec4(studio(xy),1.);
#endif
#ifdef DEPTH_PASS
color=vec4(1.);
#endif
#ifdef FLOOR_PASS

    vec3 eye=normalize(vec3(.0,.0,5.8)-pos),n=normalize(norm);
    float t=motion.x;
    float fine=grain(floor(xy*825.));
    vec3 c;

        float slope=smoothstep(.15,.58,1.-n.z);
        float lee=smoothstep(.25,.93,dot(n,L));
        float flecks=smoothstep(.94,1.,fine)*slope*lee;
        float s=shadow(pos);
        float pool=exp(-dot(pos.xy+vec2(.45,-.35),pos.xy+vec2(.45,-.35))*.86);
        vec3 stone=vec3(.018,.016,.015)*(.48+fine*.83)+vec3(.30,.165,.06)*flecks;
        c=stone*.16+s*pool*(.17*stone*lee+brdf(n,eye,L,stone,.22,.74)*1.42);
        c+=vec3(.25,.158,.082)*shaft(pos,eye);
        c*=1.-.76*sat(length(pos.xy)*.58);
    vec3 rgb=finish(c);
    rgb+=vec3((grain(gl_FragCoord.xy)-.5)*.012);
    color=vec4(rgb*backdropFade,backdropFade);

#endif
#ifdef WAX_PASS

    vec3 eye=normalize(vec3(.0,.0,5.8)-pos),n=normalize(norm);
    float t=motion.x;
    float fine=grain(floor(xy*825.));
    vec3 c;
        float r=radius;
        vec3 gold=vec3(1.,.561,.168);
        vec3 sun=normalize(vec3(-.49+.22*sin(t*.68),.68,.74));
        bool paper=r<.30 && r>.037;
        float ink=texture(stamp,vec2(xy.x,-xy.y)/.6+.5).r;
        if(paper){
            ink=max(ink,max(ring(r,.284,.0012),ring(r,.048,.001)));
            vec3 base=mix((viewInfo.y>1.5?vec3(.03,.004,.004):vec3(.007,.006,.005))*(.65+.65*fine),gold,ink);
            c=base*(.74+.22*n.y)+brdf(n,eye,sun,base,ink*.87,.49)*.21;
            c+=ibl(reflect(-eye,n),.36)*(.008+ink*.36)*mix(vec3(1.),gold,ink);
        }else{
            vec3 tanAxis=normalize(tangent);
            bool groove=r>.372 && r<.955;
            float cut=.5+.5*cos(r*942.);
            float ridges=.5+.5*cos(r*284.);
            float track=max(max(ring(r,.462,.003),ring(r,.579,.002)),max(ring(r,.713,.002),ring(r,.839,.002)));
            track=max(track,max(ring(r,.941,.002),ring(r,.36,.002)));
            float rough=groove?.34:.24;
            vec3 blade=normalize(vec3(.37+.26*cos(.84*t),-.41,.66));
            vec3 axle=normalize(cross(tanAxis,n));
            vec3 basis=normalize(vec3(.57+.29*sin(t*.61),.75+.36*cos(t*.47),.12));
            float a=abs(dot(tanAxis,basis));
            float b=abs(dot(tanAxis,normalize(vec3(.69,.72*sin(t*.54+.85)-.74,.14))));
            float arc=exp(-a*a*6.);
            float second=exp(-b*b*12.);
            float sheen=exp(-a*a*85.)+.6*exp(-b*b*175.);
            float glow=.039+.93*arc+.49*second+.84*sheen;
            vec3 reflectDir=reflect(-eye,n);
            vec3 env=ibl(normalize(reflectDir+.23*tanAxis*sin(r*51.)),rough);
            vec3 spec=brdf(n,eye,sun,gold,.985,rough)*.48+brdf(n,eye,blade,gold,.96,rough)*.24;
            float band=groove?(.71+.17*cut+.10*ridges+.12*fine):.94;
            if(groove) band*=.74+.26*(.5+.5*cos(90.*r+sin(24.*r)));
            c=gold*glow*band*(groove?.79:.57)+min(spec,vec3(.34,.17,.04))*(.015+.115*glow)+gold*env*.082;
            c*=.71+.29*pow(abs(dot(axle,eye)),2.);
            if(!groove) c+=gold*env*.30;
            c+=vec3(.51,.4,.28)*sheen*sheen*.66;
            c*=1.-.64*track;
            c+=gold*1.5*(ring(r,.988,.002)+ring(r,.306,.002)+ring(r,.038,.001));
            if(r<.035 || r>.996)c*=.26;
            c*=.72+.27*smoothstep(-.6,.78,pos.y-pos.x);
            float glint=exp(-pow(abs(dot(xy,vec2(.89,.46))-(motion.w*3.55-1.76))*5.,2.));
            c+=vec3(1.,.83,.57)*glint*1.5;
        }
        c*=.18+.82*smoothstep(0.,.68,motion.w);
    vec3 rgb=finish(c);
    rgb+=vec3((grain(gl_FragCoord.xy)-.5)*.012);
    color=vec4(rgb,1.);

#endif
#ifdef DUST_PASS


        float g=exp(-dot(xy,xy)*4.4);
        color=vec4(vec3(1.,.77,.39)*g*mote.x*(.54+1.1*mote.y)*backdropFade,0.);

#endif
}
