#include "hardware_video.h"
#ifdef __ANDROID__
#include <android/log.h>
#include <EGL/eglext.h>
#include <algorithm>
#include <cmath>
#include <cstdio>
#include <dlfcn.h>

HardwareVideo* HardwareVideo::owner=nullptr;

bool HardwareVideo::fail(const char* stage) {
    error=std::string("GPU: ")+stage;
    __android_log_print(ANDROID_LOG_ERROR,"PocketGPU","%s",error.c_str());
    return false;
}
bool HardwareVideo::attach(ANativeWindow* value) {
    if(!value||window||owner) return false;
    window=value;
    ANativeWindow_acquire(window);
    error.clear();renderer.clear();count=0;scaleMode=1;linear=true;displayAspect=0.0f;
    return true;
}
uintptr_t HardwareVideo::framebuffer(){return owner?owner->fbo:0;}
retro_proc_address_t HardwareVideo::proc(const char* name){
    if(!name)return nullptr;
    auto address=eglGetProcAddress(name);
    if(address)return reinterpret_cast<retro_proc_address_t>(address);
    return reinterpret_cast<retro_proc_address_t>(dlsym(RTLD_DEFAULT,name));
}
bool HardwareVideo::negotiate(retro_hw_render_callback& request) {
    if(!window||negotiated||owner||!request.context_reset)return false;
    // PPSSPP requests ES2; ES3 is backwards-compatible and required for GPU-only blits.
    if(request.context_type!=RETRO_HW_CONTEXT_OPENGLES2 && request.context_type!=RETRO_HW_CONTEXT_OPENGLES3 &&
       (request.context_type!=RETRO_HW_CONTEXT_OPENGLES_VERSION || request.version_major!=3))
        return fail("unsupported hardware context (requires GLES 3.x)");
    display=eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if(display==EGL_NO_DISPLAY||!eglInitialize(display,nullptr,nullptr))return fail("EGL initialize failed");
    if(!eglBindAPI(EGL_OPENGL_ES_API))return fail("EGL API binding failed");
    const EGLint attributes[]={EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES3_BIT_KHR,
        EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_SAMPLE_BUFFERS,0,EGL_NONE};
    EGLConfig config=nullptr;EGLint matches=0;
    if(!eglChooseConfig(display,attributes,&config,1,&matches)||matches==0)return fail("no GLES3 window config");
    EGLint visual=0;
    if(!eglGetConfigAttrib(display,config,EGL_NATIVE_VISUAL_ID,&visual)||
       ANativeWindow_setBuffersGeometry(window,0,0,visual)!=0)return fail("window format");
    const EGLint contextAttrs[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE};
    context=eglCreateContext(display,config,EGL_NO_CONTEXT,contextAttrs);
    if(context==EGL_NO_CONTEXT)return fail("GLES3 context creation failed");
    surface=eglCreateWindowSurface(display,config,window,nullptr);
    if(surface==EGL_NO_SURFACE||!eglMakeCurrent(display,surface,surface,context))return fail("window context activation failed");
    GLint major=0,minor=0;
    glGetIntegerv(GL_MAJOR_VERSION,&major);glGetIntegerv(GL_MINOR_VERSION,&minor);
    if(major<3||(request.context_type==RETRO_HW_CONTEXT_OPENGLES_VERSION &&
       (major<static_cast<int>(request.version_major)||
       (major==static_cast<int>(request.version_major)&&minor<static_cast<int>(request.version_minor)))))
        return fail("requested GLES version unavailable");
    const auto* name=glGetString(GL_RENDERER);
    const auto* version=glGetString(GL_VERSION);
    renderer=std::string(name?reinterpret_cast<const char*>(name):"Unknown GPU")+" / "+
        (version?reinterpret_cast<const char*>(version):"Unknown GLES");
    eglSwapInterval(display,1);
    owner=this;
    request.get_current_framebuffer=framebuffer;
    request.get_proc_address=proc;
    callback=request;negotiated=true;
    return true;
}
bool HardwareVideo::start(const retro_game_geometry& geometry) {
    if(!negotiated||!callback.context_reset)return fail("core did not negotiate hardware rendering");
    GLint limit=0;glGetIntegerv(GL_MAX_TEXTURE_SIZE,&limit);
    targetWidth=std::max(geometry.max_width,geometry.base_width);
    targetHeight=std::max(geometry.max_height,geometry.base_height);
    // Bound GPU allocations and reject unsupported dimensions up front.
    if(!targetWidth||!targetHeight||limit<=0||targetWidth>4096||targetHeight>4096||
       targetWidth>static_cast<unsigned>(limit)||targetHeight>static_cast<unsigned>(limit))
        return fail("unsupported framebuffer size");
    glGenTextures(1,&color);glBindTexture(GL_TEXTURE_2D,color);
    glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
    glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,targetWidth,targetHeight,0,GL_RGBA,GL_UNSIGNED_BYTE,nullptr);
    glGenFramebuffers(1,&fbo);glBindFramebuffer(GL_FRAMEBUFFER,fbo);
    glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,color,0);
    if(callback.depth||callback.stencil){
        glGenRenderbuffers(1,&depthStencil);glBindRenderbuffer(GL_RENDERBUFFER,depthStencil);
        glRenderbufferStorage(GL_RENDERBUFFER,callback.stencil?GL_DEPTH24_STENCIL8:GL_DEPTH_COMPONENT16,targetWidth,targetHeight);
        if(callback.depth)glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,depthStencil);
        if(callback.stencil)glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_STENCIL_ATTACHMENT,GL_RENDERBUFFER,depthStencil);
    }
    if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE||glGetError()!=GL_NO_ERROR)
        return fail("incomplete render target");
    glViewport(0,0,targetWidth,targetHeight);
    glClearColor(0,0,0,1);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT|GL_STENCIL_BUFFER_BIT);
    running=true;
    callback.context_reset();
    __android_log_print(ANDROID_LOG_INFO,"PocketGPU","%s; %ux%u FBO",renderer.c_str(),targetWidth,targetHeight);
    return true;
}
bool HardwareVideo::present(unsigned w,unsigned h) {
    if(!running||!w||!h||w>targetWidth||h>targetHeight)return fail("invalid hardware frame");
    EGLint sw=0,sh=0;
    if(!eglQuerySurface(display,surface,EGL_WIDTH,&sw)||!eglQuerySurface(display,surface,EGL_HEIGHT,&sh)||sw<=0||sh<=0)
        return fail("surface size unavailable");
    // GPU-only presentation: preserve core GL state, no CPU pixels or texture upload.
    GLint read=0,draw=0;GLboolean scissor=glIsEnabled(GL_SCISSOR_TEST);
    GLboolean mask[4];GLfloat clear[4];
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&read);glGetIntegerv(GL_DRAW_FRAMEBUFFER_BINDING,&draw);
    glGetBooleanv(GL_COLOR_WRITEMASK,mask);glGetFloatv(GL_COLOR_CLEAR_VALUE,clear);
    // Cores (GLideN64 in particular) can leave GL errors queued. Clear them so that
    // only an error raised by this presentation is treated as a failure.
    for(int i=0;i<16&&glGetError()!=GL_NO_ERROR;++i){}
    glDisable(GL_SCISSOR_TEST);glColorMask(GL_TRUE,GL_TRUE,GL_TRUE,GL_TRUE);
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER,0);glClearColor(0,0,0,1);glClear(GL_COLOR_BUFFER_BIT);
    const double shownWidth=displayAspect>0.0f?h*static_cast<double>(displayAspect):static_cast<double>(w);
    const double sx=sw/shownWidth,sy=static_cast<double>(sh)/h;
    double scale=std::min(sx,sy);
    if(scaleMode==2)scale=std::max(sx,sy);
    if(scaleMode==3&&scale>=1)scale=std::floor(scale);
    const int dw=scaleMode==0?sw:std::max(1,static_cast<int>(std::lround(shownWidth*scale)));
    const int dh=scaleMode==0?sh:std::max(1,static_cast<int>(std::lround(h*scale)));
    const int x=(sw-dw)/2,y=(sh-dh)/2;
    glBindFramebuffer(GL_READ_FRAMEBUFFER,fbo);
    glBlitFramebuffer(0,callback.bottom_left_origin?0:h,w,callback.bottom_left_origin?h:0,
        x,y,x+dw,y+dh,GL_COLOR_BUFFER_BIT,linear?GL_LINEAR:GL_NEAREST);
    GLenum status=glGetError();
    glBindFramebuffer(GL_READ_FRAMEBUFFER,static_cast<GLuint>(read));glBindFramebuffer(GL_DRAW_FRAMEBUFFER,static_cast<GLuint>(draw));
    glColorMask(mask[0],mask[1],mask[2],mask[3]);glClearColor(clear[0],clear[1],clear[2],clear[3]);
    if(scissor)glEnable(GL_SCISSOR_TEST);
    if(status!=GL_NO_ERROR){
        char stage[48];std::snprintf(stage,sizeof(stage),"frame blit failed (GL 0x%04X)",static_cast<unsigned>(status));
        return fail(stage);
    }
    if(!eglSwapBuffers(display,surface))return fail("surface swap failed");
    ++count;return true;
}
void HardwareVideo::endCore() {
    if(running&&callback.context_destroy&&eglGetCurrentContext()==context)callback.context_destroy();
    running=false;
}
void HardwareVideo::close() {
    endCore();
    if(context!=EGL_NO_CONTEXT&&eglGetCurrentContext()==context){
        if(depthStencil)glDeleteRenderbuffers(1,&depthStencil);
        if(fbo)glDeleteFramebuffers(1,&fbo);
        if(color)glDeleteTextures(1,&color);
        eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
    }
    if(display!=EGL_NO_DISPLAY){
        if(surface!=EGL_NO_SURFACE)eglDestroySurface(display,surface);
        if(context!=EGL_NO_CONTEXT)eglDestroyContext(display,context);
        eglTerminate(display);eglReleaseThread();
    }
    if(window)ANativeWindow_release(window);
    if(owner==this)owner=nullptr;
    window=nullptr;display=EGL_NO_DISPLAY;context=EGL_NO_CONTEXT;surface=EGL_NO_SURFACE;
    fbo=color=depthStencil=0;targetWidth=targetHeight=count=0;callback={};negotiated=false;
}
#endif
