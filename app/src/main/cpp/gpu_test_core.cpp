// Original, deterministic Libretro hardware test core; no copyrighted assets or ROMs.
#include "libretro.h"
#include <GLES3/gl3.h>
#include <cmath>
#include <cstring>

namespace {
retro_environment_t environment;
retro_video_refresh_t video;
retro_hw_render_callback hw{};
GLuint program=0,vao=0,vbo=0;
unsigned frame=0;
bool ready=false;
GLuint shader(GLenum type,const char* source){
    GLuint s=glCreateShader(type);glShaderSource(s,1,&source,nullptr);glCompileShader(s);
    GLint ok=0;glGetShaderiv(s,GL_COMPILE_STATUS,&ok);
    if(!ok){glDeleteShader(s);return 0;}return s;
}
void destroy(){
    if(vbo)glDeleteBuffers(1,&vbo);
    if(vao)glDeleteVertexArrays(1,&vao);
    if(program)glDeleteProgram(program);
    program=vao=vbo=0;ready=false;
}
void reset(){
    // These resources belong to a new context. Never delete names from an old one.
    program=vao=vbo=0;ready=false;
    if(!hw.get_proc_address||!hw.get_current_framebuffer||
       !hw.get_proc_address("glDrawArrays")||!hw.get_current_framebuffer())return;
    const char* vs="#version 300 es\nlayout(location=0) in vec2 pos; layout(location=1) in vec3 rgb; uniform float angle; out vec3 col; void main(){float c=cos(angle),s=sin(angle);gl_Position=vec4(mat2(c,s,-s,c)*pos*vec2(0.75,1.0),0.0,1.0);col=rgb;}";
    const char* fs="#version 300 es\nprecision mediump float; in vec3 col; out vec4 color; void main(){color=vec4(col,1.0);}";
    GLuint v=shader(GL_VERTEX_SHADER,vs),f=shader(GL_FRAGMENT_SHADER,fs);
    if(!v||!f){if(v)glDeleteShader(v);if(f)glDeleteShader(f);return;}
    program=glCreateProgram();glAttachShader(program,v);glAttachShader(program,f);glLinkProgram(program);
    glDeleteShader(v);glDeleteShader(f);
    GLint ok=0;glGetProgramiv(program,GL_LINK_STATUS,&ok);
    if(!ok){destroy();return;}
    const GLfloat points[]={0.0f,0.77f,0.2f,0.9f,1.f, -0.67f,-0.38f,1.f,0.3f,0.45f, 0.67f,-0.38f,0.35f,1.f,0.4f};
    glGenVertexArrays(1,&vao);glBindVertexArray(vao);
    glGenBuffers(1,&vbo);glBindBuffer(GL_ARRAY_BUFFER,vbo);
    glBufferData(GL_ARRAY_BUFFER,sizeof(points),points,GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);glVertexAttribPointer(0,2,GL_FLOAT,GL_FALSE,5*sizeof(float),nullptr);
    glEnableVertexAttribArray(1);glVertexAttribPointer(1,3,GL_FLOAT,GL_FALSE,5*sizeof(float),reinterpret_cast<void*>(2*sizeof(float)));
    glBindVertexArray(0);
    ready=glGetError()==GL_NO_ERROR;
}
}
extern "C" {
unsigned retro_api_version(){return RETRO_API_VERSION;}
void retro_set_environment(retro_environment_t cb){environment=cb;}
void retro_set_video_refresh(retro_video_refresh_t cb){video=cb;}
void retro_set_audio_sample(retro_audio_sample_t){}
void retro_set_audio_sample_batch(retro_audio_sample_batch_t){}
void retro_set_input_poll(retro_input_poll_t){}
void retro_set_input_state(retro_input_state_t){}
void retro_set_controller_port_device(unsigned,unsigned){}
void retro_init(){}
void retro_deinit(){}
void retro_get_system_info(retro_system_info* info){
    *info={};info->library_name="Pocket GPU diagnostic";info->library_version="1";info->valid_extensions="";info->need_fullpath=false;
}
void retro_get_system_av_info(retro_system_av_info* info){*info={};info->geometry={640,480,640,480,4.f/3.f};info->timing={60.0,48000.0};}
bool retro_load_game(const retro_game_info*){
    frame=0;hw={};hw.context_type=RETRO_HW_CONTEXT_OPENGLES3;
    hw.version_major=3;hw.version_minor=0;hw.depth=true;hw.stencil=true;
    hw.bottom_left_origin=true;hw.context_reset=reset;hw.context_destroy=destroy;
    return environment(RETRO_ENVIRONMENT_SET_HW_RENDER,&hw);
}
void retro_unload_game(){}
void retro_run(){
    if(!ready){environment(RETRO_ENVIRONMENT_SHUTDOWN,nullptr);return;}
    glBindFramebuffer(GL_FRAMEBUFFER,static_cast<GLuint>(hw.get_current_framebuffer()));
    glViewport(0,0,640,480);glDisable(GL_SCISSOR_TEST);glEnable(GL_DEPTH_TEST);
    glClearColor(.045f,.065f,.105f,1.f);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT|GL_STENCIL_BUFFER_BIT);
    glUseProgram(program);glUniform1f(glGetUniformLocation(program,"angle"),static_cast<float>(frame%360)*.0174532925f);
    glBindVertexArray(vao);glDrawArrays(GL_TRIANGLES,0,3);glBindVertexArray(0);
    if(glGetError()!=GL_NO_ERROR){environment(RETRO_ENVIRONMENT_SHUTDOWN,nullptr);return;}
    ++frame;
    video(RETRO_HW_FRAME_BUFFER_VALID,640,480,0);
}
void* retro_get_memory_data(unsigned){return nullptr;}
size_t retro_get_memory_size(unsigned){return 0;}
size_t retro_serialize_size(){return 0;}
bool retro_serialize(void*,size_t){return false;}
bool retro_unserialize(const void*,size_t){return false;}
}
