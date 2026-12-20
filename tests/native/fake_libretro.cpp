/* Small deterministic test double for the real host JNI bridge. No game data. */
#include "libretro.h"
#include <cstdint>
#include <cstring>

static retro_environment_t env_cb;
static retro_video_refresh_t video_cb;
static retro_audio_sample_t audio_cb;
static retro_input_poll_t poll_cb;
static retro_input_state_t input_cb;
static unsigned frame;
static bool ready_to_restore;
static uint8_t ram[8];

extern "C" {
unsigned retro_api_version(){return RETRO_API_VERSION;}
void retro_set_environment(retro_environment_t cb){
    env_cb=cb;
    static const retro_variable vars[]={{"mgba_sgb_borders","Border; ON|OFF"},{nullptr,nullptr}};
    env_cb(RETRO_ENVIRONMENT_SET_VARIABLES,(void*)vars);
}
void retro_set_video_refresh(retro_video_refresh_t cb){video_cb=cb;}
void retro_set_audio_sample(retro_audio_sample_t cb){audio_cb=cb;}
void retro_set_audio_sample_batch(retro_audio_sample_batch_t){}
void retro_set_input_poll(retro_input_poll_t cb){poll_cb=cb;}
void retro_set_input_state(retro_input_state_t cb){input_cb=cb;}
void retro_set_controller_port_device(unsigned,unsigned){}
void retro_init(){}
void retro_deinit(){}
void retro_get_system_info(retro_system_info* info){
    *info={};info->library_name="PocketLauncher regression core";info->library_version="1";
    info->valid_extensions="gb";info->need_fullpath=false;
}
void retro_get_system_av_info(retro_system_av_info* info){
    *info={};info->geometry={1,1,1,1,1.0f};info->timing={60.0,44100.0};
}
bool retro_load_game(const retro_game_info*){
    frame=0;ready_to_restore=false;std::memset(ram,0,sizeof(ram));
    retro_variable border={"mgba_sgb_borders",nullptr};
    if(!env_cb(RETRO_ENVIRONMENT_GET_VARIABLE,&border)||!border.value||std::strcmp(border.value,"OFF"))return false;
    retro_pixel_format fmt=RETRO_PIXEL_FORMAT_XRGB8888;
    return env_cb(RETRO_ENVIRONMENT_SET_PIXEL_FORMAT,&fmt);
}
void retro_unload_game(){}
void retro_run(){
    poll_cb();
    // The cold frame must not inject any gamepad input.
    if(frame==0&&input_cb(0,RETRO_DEVICE_JOYPAD,0,RETRO_DEVICE_ID_JOYPAD_A)!=0)return;
    if(frame>0&&input_cb(0,RETRO_DEVICE_JOYPAD,0,RETRO_DEVICE_ID_JOYPAD_A)){
        // Invalid HW frame on software-only session must stop, not dereference -1.
        video_cb(RETRO_HW_FRAME_BUFFER_VALID,1,1,0);return;
    }
    ready_to_restore=true;
    ++frame;uint32_t pixel=frame;
    video_cb(&pixel,1,1,sizeof(pixel));audio_cb(1,2);
}
void* retro_get_memory_data(unsigned id){return id==RETRO_MEMORY_SAVE_RAM?ram:nullptr;}
size_t retro_get_memory_size(unsigned id){return id==RETRO_MEMORY_SAVE_RAM?sizeof(ram):0;}
size_t retro_serialize_size(){return sizeof(frame);}
bool retro_serialize(void* data,size_t size){
    if(!ready_to_restore||size!=sizeof(frame))return false;
    std::memcpy(data,&frame,size);return true;
}
bool retro_unserialize(const void* data,size_t size){
    if(!ready_to_restore||size!=sizeof(frame))return false;
    std::memcpy(&frame,data,size);return true;
}
}
