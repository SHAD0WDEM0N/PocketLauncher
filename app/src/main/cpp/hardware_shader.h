#pragma once
// Fragment effects match GpuVideoRenderer; keep the two in step.
namespace HardwareShader {
constexpr const char* VERTEX=R"(
    attribute vec2 aPosition;
    varying mediump vec2 vUv;
    void main(){vUv=vec2(aPosition.x*0.5+0.5,0.5-aPosition.y*0.5);gl_Position=vec4(aPosition,0.0,1.0);}
)";
constexpr const char* FRAGMENT=R"(
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexture;
            uniform vec2 uSource;
            uniform vec2 uTarget;
            uniform int uEffect;
            uniform float uIntensity;
            uniform vec4 uRegion;
            uniform float uFlip;
            varying mediump vec2 vUv;
            void main(){
                vec2 uv=vUv;
                float strength=clamp(uIntensity,0.0,1.0);
                if(uEffect==6){
                    vec2 p=uv*2.0-1.0;
                    p*=1.0+0.075*strength*vec2(p.y*p.y,p.x*p.x);
                    uv=p*0.5+0.5;
                    if(uv.x<0.0||uv.x>1.0||uv.y<0.0||uv.y>1.0){gl_FragColor=vec4(0.0,0.0,0.0,1.0);return;}
                }
                // The frame occupies part of a larger render target, possibly bottom-up.
                vec2 at=vec2(uv.x,mix(uv.y,1.0-uv.y,uFlip))*uRegion.xy;
                vec3 c=texture2D(uTexture,clamp(at,uRegion.zw,uRegion.xy-uRegion.zw)).rgb;
                vec2 cell=fract(uv*uSource);
                vec2 pixels=uTarget/uSource;
                if(uEffect==1){
                    float x=smoothstep(0.76,1.0,cell.x)*step(2.0,pixels.x);
                    float y=smoothstep(0.76,1.0,cell.y)*step(2.0,pixels.y);
                    c*=1.0-strength*0.28*max(x,y);
                }else if(uEffect==2||uEffect==6){
                    float line=0.5+0.5*cos(6.2831853*cell.y);
                    float edge=clamp(dot((uv-0.5)*1.45,(uv-0.5)*1.45),0.0,1.0);
                    c*=1.0-strength*(0.24*line*step(2.0,pixels.y)+(uEffect==6?0.18*edge:0.0));
                }else if(uEffect==3){
                    float l=dot(c,vec3(0.299,0.587,0.114));
                    vec3 green=mix(vec3(0.06,0.16,0.10),vec3(0.73,0.80,0.38),l);
                    c=mix(c,green,strength);
                }else if(uEffect==4){
                    vec3 lcd=vec3(dot(c,vec3(0.79,0.13,0.08)),dot(c,vec3(0.12,0.80,0.08)),dot(c,vec3(0.10,0.21,0.69)));
                    lcd=pow(clamp(lcd,0.0,1.0),vec3(1.12))*0.94+0.025;
                    c=mix(c,lcd,strength);
                }else if(uEffect==5){
                    float band=floor(cell.x*3.0);
                    vec3 mask=band<1.0?vec3(1.0,0.76,0.76):(band<2.0?vec3(0.76,1.0,0.76):vec3(0.76,0.76,1.0));
                    c*=mix(vec3(1.0),mask,strength*step(3.0,pixels.x));
                    c*=1.0-strength*0.15*smoothstep(0.8,1.0,cell.y)*step(2.0,pixels.y);
                }
                gl_FragColor=vec4(clamp(c,0.0,1.0),1.0);
            }
        )";
}
