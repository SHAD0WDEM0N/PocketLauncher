#pragma once
#ifdef __ANDROID__
#include "libretro.h"
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <android/native_window.h>
#include <string>

// EGL, FBO and window belong exclusively to the core owner thread.
class HardwareVideo {
public:
    ~HardwareVideo() = default; // Explicit close before unloading the core.
    bool attach(ANativeWindow* window);
    bool negotiate(retro_hw_render_callback& request);
    bool start(const retro_game_geometry& geometry);
    /** Brightest colour and alpha found across a grid of points in the core's frame. */
    std::string sample(unsigned w,unsigned h);
    bool present(unsigned width, unsigned height);
    void options(int scale, bool smooth){scaleMode=scale;linear=smooth;}
    void shader(int id,int strength){effect=id;intensity=strength;}
    // Display aspect for cores with non-square pixels; 0 keeps square pixels.
    void aspect(float value){displayAspect=value>0.1f&&value<10.0f?value:0.0f;}
    void fast(bool enabled){if(running)eglSwapInterval(display,enabled?0:1);}
    void endCore();
    void close();
    bool active() const { return running; }
    bool requested() const { return negotiated; }
    bool available() const { return window != nullptr; }
    const std::string& failure() const { return error; }
    const std::string& device() const { return renderer; }
    unsigned frames() const { return count; }
private:
    static uintptr_t framebuffer();
    static retro_proc_address_t proc(const char* name);
    bool fail(const char* stage);
    bool buildProgram();
    bool drawEffect(unsigned width,unsigned height,int x,int y,int dw,int dh);
    GLuint program=0,vertices=0,vertexArray=0,sampler=0;
    GLint uSource=-1,uTarget=-1,uEffect=-1,uIntensity=-1,uRegion=-1,uFlip=-1,uTexture=-1;
    int effect=0,intensity=100;
    bool programFailed=false;
    ANativeWindow* window=nullptr;
    EGLDisplay display=EGL_NO_DISPLAY;
    EGLContext context=EGL_NO_CONTEXT;
    EGLSurface surface=EGL_NO_SURFACE;
    GLuint fbo=0, color=0, depthStencil=0;
    unsigned targetWidth=0,targetHeight=0,count=0;
    retro_hw_render_callback callback{};
    bool negotiated=false,running=false;
    int scaleMode=1;bool linear=true;
    float displayAspect=0.0f;
    std::string error,renderer;
    static HardwareVideo* owner;
};
#endif
