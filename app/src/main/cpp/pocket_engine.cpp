#include "pocket_engine.h"
#include "libretro.h"
#include "disc_vfs.h"
#include "state_file.h"
#ifdef __ANDROID__
#include "hardware_video.h"
#include <android/native_window_jni.h>
#endif
#include <android/log.h>
#include <dlfcn.h>
#include <sys/mman.h>
#include <algorithm>
#include <atomic>
#include <cstdarg>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <cmath>
#include <mutex>
#include <string>
#include <unordered_map>
#include <vector>
#include <cstdlib>
#include <memory>
#include <new>

namespace {
std::mutex mutex;
bool ready=false, initialized=false, loaded=false;
std::atomic<bool> stopRequested{false};
void* handle=nullptr;
std::string directory, saveDirectory, error, coreName, contentPath;
bool isPsx=false, isMgba=false, isPsp=false, isFlycast=false, isN64=false, isGc=false, isSaturn=false;
int gcResolution=1;
bool gcFastmem=true;
// Dolphin delivers audio from its emulation thread, not only from retro_run.
std::mutex audioMutex;
int16_t analogTriggers[2]={0,0}; // Dreamcast and GameCube
int pspResolution=1, n64Resolution=1;
// Owner-selectable N64 graphics switches; 0 keeps the core defaults.
constexpr int N64_ACCURATE_BLENDING=1, N64_NATIVE_2D=2, N64_SMOOTH_JOINS=4, N64_SYNC_COLOR=8;
int n64Graphics=0;
void (*flushSave)()=nullptr;
bool isNds=false, variablesChanged=false;
int ndsLayout=0;
int pointerX=0, pointerY=0; bool pointerDown=false;
// Cartridge images reach 512 MB, so they are mapped from the game's descriptor rather than copied.
constexpr size_t NDS_MAX_ROM_BYTES=512u*1024u*1024u;
void* mappedRom=nullptr; size_t mappedRomBytes=0;
int pendingRomDescriptor=-1;
int* n64StateResult=nullptr;
constexpr size_t N64_MAX_STATE_BYTES=32u*1024u*1024u;
constexpr size_t PSP_MAX_STATE_BYTES=128u*1024u*1024u;
constexpr size_t FLYCAST_MAX_STATE_BYTES=64u*1024u*1024u;
constexpr size_t RETRO_MAX_STATE_BYTES=16u*1024u*1024u;
using PspStateReady=bool (*)();
using PspSaveState=bool (*)(void**,size_t*);
PspStateReady pspStateReady=nullptr;
PspSaveState pspSaveState=nullptr;
retro_disk_control_callback disk{};
int16_t analogAxes[4]={};
bool needFullpath=false;
#ifdef __ANDROID__
HardwareVideo hardware;
#endif
std::unordered_map<std::string,std::string> variables;
std::vector<uint8_t> rom;
std::vector<jint> pixels;
std::vector<int16_t> audio;
unsigned width=0,height=0;
uint16_t pad=0;
uint64_t runs=0,videoCalls=0,audioFrames=0,inputPolls=0,inputReads=0,activeReads=0;
retro_pixel_format format=RETRO_PIXEL_FORMAT_0RGB1555;
retro_system_av_info av{};
#define API_LIST(X) X(retro_api_version) X(retro_set_environment) X(retro_set_video_refresh) X(retro_set_audio_sample) X(retro_set_audio_sample_batch) X(retro_set_input_poll) X(retro_set_input_state) X(retro_set_controller_port_device) X(retro_init) X(retro_deinit) X(retro_get_system_info) X(retro_get_system_av_info) X(retro_load_game) X(retro_unload_game) X(retro_run) X(retro_get_memory_data) X(retro_get_memory_size) X(retro_serialize_size) X(retro_serialize) X(retro_unserialize)
#define DECL(name) decltype(&name) fn_##name=nullptr;
API_LIST(DECL)
#undef DECL
// The newest core messages, shown in the tester report so problems can be read without a computer.
std::mutex logMutex;
std::vector<std::string> coreLog;
// The same messages are also appended to a file, so they survive a crash.
std::string trailPath;
unsigned trailLines=0;
bool saturnInterpreter=false;
unsigned saturnFrames=0;
void remember(const char* text){
    std::string line;
    for(const char* c=text;*c;++c)if(*c>=32&&*c<127)line+=*c;
    if(line.empty())return;
    std::lock_guard<std::mutex> l(logMutex);
    if(!coreLog.empty()&&coreLog.back()==line)return;
    // Keep the start of a session, where loading errors appear, plus the latest lines.
    if(coreLog.size()>=80)coreLog.erase(coreLog.begin()+30);
    coreLog.push_back(line);
    if(!trailPath.empty()&&trailLines<300){
        if(FILE* trail=std::fopen(trailPath.c_str(),"a")){
            ++trailLines;std::fputs(line.c_str(),trail);std::fputc('\n',trail);std::fclose(trail);
        }
    }
}
void logger(enum retro_log_level level,const char* fmt,...){
    va_list args;va_start(args,fmt);
    char line[240];
    std::vsnprintf(line,sizeof(line),fmt,args);
    va_end(args);
    __android_log_print(level>=RETRO_LOG_ERROR?ANDROID_LOG_ERROR:ANDROID_LOG_INFO,"PocketLibretro","%s",line);
    remember(line);
}
bool environment(unsigned cmd,void* data){
#ifdef __ANDROID__
    if((cmd & ~RETRO_ENVIRONMENT_EXPERIMENTAL)==(RETRO_ENVIRONMENT_SET_HW_RENDER & ~RETRO_ENVIRONMENT_EXPERIMENTAL))
        return data&&hardware.negotiate(*static_cast<retro_hw_render_callback*>(data));
#ifdef RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER
    if(cmd==RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER&&hardware.available()&&data){
        *static_cast<retro_hw_context_type*>(data)=RETRO_HW_CONTEXT_OPENGLES3;return true;
    }
#endif
#endif
    if(cmd==RETRO_ENVIRONMENT_GET_VFS_INTERFACE&&data&&isGc&&!DiscVfs::files.empty()){
        auto* info=static_cast<retro_vfs_interface_info*>(data);
        if(info->required_interface_version>4)return false;
        info->required_interface_version=4;info->iface=&DiscVfs::ifaceV4.base;DiscVfs::requested=true;return true;
    }
    if(cmd==RETRO_ENVIRONMENT_GET_VFS_INTERFACE&&data&&(isFlycast||(!DiscVfs::files.empty()&&(isPsp||isPsx)))){
        auto* info=static_cast<retro_vfs_interface_info*>(data);
        if(info->required_interface_version>3)return false;
        info->required_interface_version=3;info->iface=&DiscVfs::iface;DiscVfs::requested=true;return true;
    }
    switch(cmd){
    case RETRO_ENVIRONMENT_GET_CAN_DUPE: if(data)*static_cast<bool*>(data)=true;return data!=nullptr;
    case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
        if(!data)return false;
        format=*static_cast<retro_pixel_format*>(data);
        return format==RETRO_PIXEL_FORMAT_RGB565||format==RETRO_PIXEL_FORMAT_XRGB8888||format==RETRO_PIXEL_FORMAT_0RGB1555;
    case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        if(data)*static_cast<const char**>(data)=directory.c_str();return data!=nullptr;
    case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
        if(data)*static_cast<const char**>(data)=saveDirectory.c_str();return data!=nullptr;
    case RETRO_ENVIRONMENT_GET_DISK_CONTROL_INTERFACE_VERSION:
        if(data)*static_cast<unsigned*>(data)=0;return data!=nullptr;
    case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
        if(!data)return false;disk=*static_cast<const retro_disk_control_callback*>(data);return true;
    case RETRO_ENVIRONMENT_SET_GEOMETRY:
        if(!data)return false;av.geometry=*static_cast<const retro_game_geometry*>(data);return true;
    case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
        if(data)static_cast<retro_log_callback*>(data)->log=logger;return data!=nullptr;
    case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
        if(data)*static_cast<unsigned*>(data)=0;return data!=nullptr;
    case RETRO_ENVIRONMENT_SET_VARIABLES:
        if(!data)return false;
        for(auto* v=static_cast<const retro_variable*>(data);v->key;++v){
            std::string val=v->value?v->value:"";auto sep=val.find("; ");
            if(sep!=std::string::npos){val=val.substr(sep+2);val=val.substr(0,val.find('|'));variables[v->key]=val;}
        }
        return true;
    case RETRO_ENVIRONMENT_GET_VARIABLE:{
        if(!data)return false;
        auto* v=static_cast<retro_variable*>(data);
        // The pinned mGBA libretro core defaults to displaying Super Game Boy
        // decorative borders. Leave model/colour handling alone; only disable the border.
        if(isMgba && v->key && !strcmp(v->key,"mgba_sgb_borders")){
            v->value="OFF";return true;
        }
        if(isPsx && v->key){
            if(!strcmp(v->key,"pcsx_rearmed_memcard1")){v->value="libretro";return true;}
            if(!strcmp(v->key,"pcsx_rearmed_memcard2")){v->value="shared";return true;}
            if(!strcmp(v->key,"pcsx_rearmed_drc")){v->value="enabled";return true;}
        }
        if(isFlycast&&v->key){
            if(!strcmp(v->key,"reicast_internal_resolution")){v->value="640x480";return true;}
            if(!strcmp(v->key,"reicast_alpha_sorting")){v->value="per-triangle (normal)";return true;}
            if(!strcmp(v->key,"reicast_vblank_pacing")||!strcmp(v->key,"reicast_threaded_rendering")){v->value="enabled";return true;}
            if(!strcmp(v->key,"reicast_hle_bios")||!strcmp(v->key,"reicast_emulate_bba")||
               !strcmp(v->key,"reicast_upnp")||!strcmp(v->key,"reicast_dcnet")||!strcmp(v->key,"reicast_per_content_vmus")){
                v->value="disabled";return true;
            }
        }
        if(isSaturn&&v->key){
            if(!strcmp(v->key,"yabasanshiro_force_hle_bios")){v->value="disabled";return true;}
            if(!strcmp(v->key,"yabasanshiro_resolution_mode")){v->value="original";return true;}
            if(!strcmp(v->key,"yabasanshiro_frameskip")){v->value="enabled";return true;}
            if(!strcmp(v->key,"yabasanshiro_sh2coretype")){v->value=saturnInterpreter?"interpreter":"dynarec";return true;}
            if(!strcmp(v->key,"yabasanshiro_addon_cart")){v->value="4M_extended_ram";return true;}
        }
        if(isNds&&v->key){
            static const char* layouts[]={"top-bottom","bottom-top","left-right","right-left","hybrid-top","hybrid-bottom","top","bottom"};
            if(!strcmp(v->key,"melonds_screen_layout1")){v->value=layouts[ndsLayout];return true;}
            if(!strcmp(v->key,"melonds_hybrid_small_screen")){v->value="one";return true;}
            if(!strcmp(v->key,"melonds_number_of_screen_layouts")){v->value="1";return true;}
            if(!strcmp(v->key,"melonds_console_mode")){v->value="ds";return true;}
            if(!strcmp(v->key,"melonds_sysfile_mode")){v->value="builtin";return true;}
            if(!strcmp(v->key,"melonds_boot_mode")){v->value="direct";return true;}
            if(!strcmp(v->key,"melonds_touch_mode")){v->value="touch";return true;}
            if(!strcmp(v->key,"melonds_show_cursor")){v->value="disabled";return true;}
            if(!strcmp(v->key,"melonds_network_mode")){v->value="disabled";return true;}
            if(!strcmp(v->key,"melonds_threaded_renderer")){v->value="enabled";return true;}
        }
        if(isN64&&v->key){
            if(!strcmp(v->key,"mupen64plus-rdp-plugin")){v->value="gliden64";return true;}
            if(!strcmp(v->key,"mupen64plus-rsp-plugin")){v->value="hle";return true;}
            if(!strcmp(v->key,"mupen64plus-cpucore")){v->value="dynamic_recompiler";return true;}
            if(!strcmp(v->key,"mupen64plus-ThreadedRenderer")||!strcmp(v->key,"mupen64plus-alt-map")){v->value="False";return true;}
            if(!strcmp(v->key,"mupen64plus-EnableLegacyBlending")){v->value=(n64Graphics&N64_ACCURATE_BLENDING)?"False":"True";return true;}
            if(!strcmp(v->key,"mupen64plus-EnableNativeResTexrects")){v->value=(n64Graphics&N64_NATIVE_2D)?"Optimized":"Disabled";return true;}
            if((n64Graphics&N64_SMOOTH_JOINS)&&!strcmp(v->key,"mupen64plus-CorrectTexrectCoords")){v->value="Force";return true;}
            if((n64Graphics&N64_SYNC_COLOR)&&!strcmp(v->key,"mupen64plus-EnableCopyColorToRDRAM")){v->value="Sync";return true;}
            if(!strcmp(v->key,"mupen64plus-aspect")){v->value="4:3";return true;}
            if(!strcmp(v->key,"mupen64plus-43screensize")){static const char* values[]={"320x240","640x480","960x720","1280x960"};v->value=values[n64Resolution-1];return true;}
            if(!strcmp(v->key,"mupen64plus-pak1")){v->value="memory";return true;}
            if(!strcmp(v->key,"mupen64plus-pak2")||!strcmp(v->key,"mupen64plus-pak3")||!strcmp(v->key,"mupen64plus-pak4")){v->value="none";return true;}
        }
        if(isGc&&v->key){
            if(!strcmp(v->key,"dolphin_renderer")){v->value="Hardware";return true;}
            // "0" pushes samples; no frontend audio callback is offered.
            if(!strcmp(v->key,"dolphin_call_back_audio_method")){v->value="0";return true;}
            if(!strcmp(v->key,"dolphin_efb_scale")){v->value=gcResolution==2?"2":"1";return true;}
            if(!strcmp(v->key,"dolphin_fastmem")||!strcmp(v->key,"dolphin_fastmem_arena")){v->value=gcFastmem?"enabled":"disabled";return true;}
            if(!strcmp(v->key,"dolphin_skip_gc_bios")){v->value="enabled";return true;}
            if(!strcmp(v->key,"dolphin_cheats_enabled")){v->value="disabled";return true;}
        }
        if(isPsp&&v->key){
            if(!strcmp(v->key,"ppsspp_backend")){v->value="opengl";return true;}
            if(!strcmp(v->key,"ppsspp_internal_resolution")){static const char* values[]={"480x272","960x544","1440x816","1920x1088"};v->value=values[pspResolution-1];return true;}
            if(!strcmp(v->key,"ppsspp_cpu_core")){v->value="JIT";return true;}
            if(!strcmp(v->key,"ppsspp_software_rendering")||!strcmp(v->key,"ppsspp_cache_iso")||
               !strcmp(v->key,"ppsspp_detect_vsync_swap_interval")||!strcmp(v->key,"ppsspp_enable_wlan")||
               !strcmp(v->key,"ppsspp_cropto16x9")||!strcmp(v->key,"ppsspp_cheats")){
                v->value="disabled";return true;
            }
        }
        auto it=variables.find(v->key?v->key:"");
        v->value=it==variables.end()?nullptr:it->second.c_str();return it!=variables.end();
    }
    case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:if(data){*static_cast<bool*>(data)=variablesChanged;variablesChanged=false;}return data!=nullptr;
    case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:return false; // Poll each joypad button independently.
    case RETRO_ENVIRONMENT_GET_LANGUAGE:if(data)*static_cast<unsigned*>(data)=RETRO_LANGUAGE_ENGLISH;return data!=nullptr;
    case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
    case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
    case RETRO_ENVIRONMENT_SET_SUPPORT_ACHIEVEMENTS:
    case RETRO_ENVIRONMENT_SET_MEMORY_MAPS:return true;
    case RETRO_ENVIRONMENT_SHUTDOWN:stopRequested=true;return true;
    default:return false;
    }
}
void video(const void* data,unsigned w,unsigned h,size_t pitch){
    ++videoCalls;
    // The hardware marker is not a CPU address. Never dereference it.
    if(data==RETRO_HW_FRAME_BUFFER_VALID){
#ifdef __ANDROID__
        // Dolphin's framebuffer pixels are not square; present at the aspect it reports.
        if(isGc)hardware.aspect(av.geometry.aspect_ratio);
        if(!hardware.active()){stopRequested=true;return;}
        if(isSaturn){
            // Records whether the core itself is drawing black, or the picture is lost afterwards.
            static const unsigned marks[]={1,60,300,900};
            const unsigned frame=++saturnFrames;
            for(unsigned mark:marks)if(frame==mark)
                remember(("Frame "+std::to_string(frame)+": "+std::to_string(w)+"x"+std::to_string(h)+" "+hardware.sample(w,h)).c_str());
        }
        if(!hardware.present(w,h))stopRequested=true;
#else
        stopRequested=true;
#endif
        return;
    }
    if(!data)return;
    // A PPSSPP session must not silently substitute CPU frames for negotiated GPU output.
    if(isPsp||isFlycast||isN64||isGc||isSaturn){stopRequested=true;return;}
    if(w==0||h==0||w>1024||h>1024)return;
    const size_t bpp=format==RETRO_PIXEL_FORMAT_XRGB8888?4:2;
    if(pitch<w*bpp||pitch>65536)return;
    width=w;height=h;pixels.resize(static_cast<size_t>(w)*h);
    auto* base=static_cast<const uint8_t*>(data);
    for(unsigned y=0;y<h;++y)for(unsigned x=0;x<w;++x){
        const auto* src=base+y*pitch+x*bpp;
        uint32_t rgb=0;
        if(bpp==4){std::memcpy(&rgb,src,4);rgb&=0xFFFFFF;}
        else {
            uint16_t v;std::memcpy(&v,src,2);
            unsigned r,g,b=v&31;
            if(format==RETRO_PIXEL_FORMAT_RGB565){r=(v>>11)&31;g=(v>>5)&63;g=(g<<2)|(g>>4);}
            else{r=(v>>10)&31;g=(v>>5)&31;g=(g<<3)|(g>>2);}
            r=(r<<3)|(r>>2);b=(b<<3)|(b>>2);rgb=(r<<16)|(g<<8)|b;
        }
        pixels[y*w+x]=static_cast<jint>(0xFF000000u|rgb);
    }
}
size_t batch(const int16_t* samples,size_t frames){
    if(!samples||frames>65536)return 0;
    std::lock_guard<std::mutex> a(audioMutex);
    audioFrames+=frames;
    const size_t maxSamples=32768;
    const size_t count=std::min(frames*2,maxSamples-audio.size());
    audio.insert(audio.end(),samples,samples+count);
    return frames;
}
void sample(int16_t l,int16_t r){const int16_t samples[]={l,r};batch(samples,1);}
void poll(){++inputPolls;}
int16_t input(unsigned port,unsigned device,unsigned index,unsigned id){
    ++inputReads;
    if(port)return 0;
    if(isNds&&device==RETRO_DEVICE_POINTER){
        if(index)return 0;
        if(id==RETRO_DEVICE_ID_POINTER_PRESSED)return pointerDown?1:0;
        if(id==RETRO_DEVICE_ID_POINTER_X)return static_cast<int16_t>(pointerX);
        if(id==RETRO_DEVICE_ID_POINTER_Y)return static_cast<int16_t>(pointerY);
        return 0;
    }
    if(device==RETRO_DEVICE_ANALOG&&(isPsx||isPsp||isFlycast||isN64||isGc)&&index<=1&&id<=1)return analogAxes[index*2+id];
    if((isFlycast||isGc)&&device==RETRO_DEVICE_ANALOG&&index==RETRO_DEVICE_INDEX_ANALOG_BUTTON&&
       (id==RETRO_DEVICE_ID_JOYPAD_L2||id==RETRO_DEVICE_ID_JOYPAD_R2))
        return analogTriggers[id==RETRO_DEVICE_ID_JOYPAD_L2?0:1]>0?analogTriggers[id==RETRO_DEVICE_ID_JOYPAD_L2?0:1]:(pad&(1u<<id))?32767:0;
    if(index||device!=RETRO_DEVICE_JOYPAD)return 0;
    int16_t value=id==RETRO_DEVICE_ID_JOYPAD_MASK?static_cast<int16_t>(pad):(id<16?((pad>>id)&1):0);
    if(value)++activeReads;
    return value;
}
void closeCore(){
#ifdef __ANDROID__
    if(!isFlycast&&!isN64&&!isGc&&!isSaturn)hardware.endCore();
#endif
    if(loaded&&fn_retro_unload_game)fn_retro_unload_game();
#ifdef __ANDROID__
    if(isFlycast||isGc||isSaturn)hardware.endCore();
#endif
    loaded=false;
    if(initialized&&fn_retro_deinit)fn_retro_deinit();
    initialized=false;
#ifdef __ANDROID__
    if(isN64)hardware.endCore(); // GLideN64 requires its context through retro_deinit.
    hardware.close();
#endif
    if(handle)dlclose(handle);
    handle=nullptr;
#define CLEAR(name) fn_##name=nullptr;
    API_LIST(CLEAR)
#undef CLEAR
    rom.clear();pixels.clear();{std::lock_guard<std::mutex> a(audioMutex);audio.clear();}variables.clear();contentPath.clear();coreName.clear();needFullpath=false;pad=0;width=height=0;
    disk={};isPsx=false;isMgba=false;isPsp=false;isFlycast=false;isN64=false;isGc=false;isSaturn=false;n64StateResult=nullptr;flushSave=nullptr;isNds=false;pointerDown=false;
    if(mappedRom){munmap(mappedRom,mappedRomBytes);mappedRom=nullptr;mappedRomBytes=0;}
    analogTriggers[0]=analogTriggers[1]=0;pspStateReady=nullptr;pspSaveState=nullptr;std::fill(analogAxes,analogAxes+4,0);
}
bool openCore(const std::string& dir,const std::string& saves,const std::string& id){
    {std::lock_guard<std::mutex> a(logMutex);coreLog.clear();}
    saturnFrames=0;
    DiscVfs::requested=false;
    directory=dir;saveDirectory=saves.empty()?dir:saves;isPsx=(id=="pcsx");isMgba=(id=="mgba");isPsp=(id=="ppsspp");isFlycast=(id=="flycast");isN64=(id=="mupen64");isGc=(id=="dolphin");isNds=(id=="melondsds");isSaturn=(id=="yabasanshiro");pointerDown=false;variablesChanged=false;error.clear();stopRequested=false;
    runs=videoCalls=audioFrames=inputPolls=inputReads=activeReads=0;
    format=RETRO_PIXEL_FORMAT_0RGB1555;av={};
    const char* library=nullptr;
    if(id=="mgba")library="libmgba_libretro.so";
    else if(id=="fceumm")library="libfceumm_libretro.so";
    else if(id=="bsnesmercury")library="libbsnesmercury_libretro.so";
    else if(id=="blastem")library="libblastem_libretro.so";
    else if(id=="gearsystem")library="libgearsystem_libretro.so";
    else if(id=="pcsx")library="libpcsx_libretro.so";
    else if(id=="beetlepce")library="libbeetlepce_libretro.so";
    else if(id=="beetlengp")library="libbeetlengp_libretro.so";
    else if(id=="beetlewswan")library="libbeetlewswan_libretro.so";
    else if(id=="melondsds")library="libmelondsds_libretro.so";
#ifdef __ANDROID__
    else if(id=="gpu_test"&&hardware.available())library="libpocket_gpu_test_libretro.so";
    else if(id=="ppsspp"&&hardware.available())library="libppsspp_libretro.so";
    else if(id=="flycast"&&hardware.available())library="libflycast_libretro.so";
    else if(id=="mupen64"&&hardware.available())library="libmupen64_libretro.so";
    else if(id=="dolphin"&&hardware.available())library="libdolphin_libretro.so";
    else if(id=="yabasanshiro"&&hardware.available())library="libyabasanshiro_libretro.so";
#endif
    else{error="Unsupported core";return false;}
    handle=dlopen(library,RTLD_NOW|RTLD_LOCAL);
    if(!handle){const char* why=dlerror();error=why?why:"dlopen failed";return false;}
#define LOAD(name) fn_##name=reinterpret_cast<decltype(fn_##name)>(dlsym(handle,#name));if(!fn_##name){error="Missing symbol " #name;closeCore();return false;}
    API_LIST(LOAD)
#undef LOAD
    if(isN64){
        n64StateResult=reinterpret_cast<int*>(dlsym(handle,"retro_savestate_result"));
        if(!n64StateResult){error="Missing N64 state status";closeCore();return false;}
    }
    // Optional: cores that keep their own save file expose a way to write it out early.
    flushSave=reinterpret_cast<void(*)()>(dlsym(handle,"retro_pocket_flush_save"));
    if(isPsp){
        pspStateReady=reinterpret_cast<PspStateReady>(dlsym(handle,"retro_pocket_state_ready"));
        pspSaveState=reinterpret_cast<PspSaveState>(dlsym(handle,"retro_pocket_save_state"));
        if(!pspStateReady||!pspSaveState){error="Missing PPSSPP state bridge";closeCore();return false;}
    }
    if(fn_retro_api_version()!=RETRO_API_VERSION){error="Unsupported Libretro API version";closeCore();return false;}
    retro_system_info info{};fn_retro_get_system_info(&info);
    coreName=std::string(info.library_name?info.library_name:"Unknown")+" "+(info.library_version?info.library_version:"");
    needFullpath=info.need_fullpath;
    fn_retro_set_environment(environment);
    fn_retro_set_video_refresh(video);fn_retro_set_audio_sample(sample);fn_retro_set_audio_sample_batch(batch);
    fn_retro_set_input_poll(poll);fn_retro_set_input_state(input);
    fn_retro_init();initialized=true;
    if(!DiscVfs::files.empty()&&!DiscVfs::requested){error="Core did not accept direct disc access";closeCore();return false;}
    return true;
}
std::string str(JNIEnv* env,jstring value){
    if(!value)return {};
    const char* p=env->GetStringUTFChars(value,nullptr);if(!p)return {};
    std::string s(p);env->ReleaseStringUTFChars(value,p);return s;
}
}
#define JNI_METHOD(name) Java_com_example_pocketlauncher_engine_PocketEngine_##name
extern "C" {
JNIEXPORT jboolean JNICALL JNI_METHOD(nativeSetDiscFiles)(JNIEnv* env,jobject,jobjectArray paths,jintArray descriptors){
    std::lock_guard<std::mutex> l(mutex);
    if(loaded||handle||!paths||!descriptors)return JNI_FALSE;
    const jsize n=env->GetArrayLength(paths);
    if(n!=env->GetArrayLength(descriptors)||n>128)return JNI_FALSE;
    std::vector<jint> fds(n);if(n)env->GetIntArrayRegion(descriptors,0,n,fds.data());
    std::unordered_map<std::string,int> next;
    for(jsize i=0;i<n;++i){
        auto value=static_cast<jstring>(env->GetObjectArrayElement(paths,i));
        auto path=str(env,value);if(value)env->DeleteLocalRef(value);
        struct stat st{};
        if(path.empty()||fds[i]<0||fstat(fds[i],&st)!=0||!S_ISREG(st.st_mode)||st.st_size<=0||
           (fcntl(fds[i],F_GETFL)&O_ACCMODE)!=O_RDONLY||
           !next.emplace(path,fds[i]).second)return JNI_FALSE;
    }
    DiscVfs::files=std::move(next);return JNI_TRUE;
}
// The caller owns the descriptor and keeps it open until nativeOpen returns.
JNIEXPORT void JNICALL JNI_METHOD(nativeSetRomDescriptor)(JNIEnv*,jobject,jint descriptor){
    std::lock_guard<std::mutex> l(mutex);pendingRomDescriptor=descriptor;
}
// Coordinates span -32767..32767 across the whole picture.
JNIEXPORT void JNICALL JNI_METHOD(nativePointer)(JNIEnv*,jobject,jint x,jint y,jboolean down){
    std::lock_guard<std::mutex> l(mutex);
    pointerX=std::clamp(static_cast<int>(x),-32767,32767);pointerY=std::clamp(static_cast<int>(y),-32767,32767);
    pointerDown=down==JNI_TRUE;
}
JNIEXPORT void JNICALL JNI_METHOD(nativeSetNdsLayout)(JNIEnv*,jobject,jint layout){
    std::lock_guard<std::mutex> l(mutex);
    ndsLayout=std::clamp(static_cast<int>(layout),0,7);variablesChanged=true;
}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeInit)(JNIEnv* env,jobject){std::lock_guard<std::mutex> l(mutex);ready=true;return env->NewStringUTF("0.16.0-libretro");}
JNIEXPORT void JNICALL JNI_METHOD(nativeShutdown)(JNIEnv*,jobject){std::lock_guard<std::mutex> l(mutex);closeCore();ready=false;}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeGetStatus)(JNIEnv* env,jobject){std::lock_guard<std::mutex> l(mutex);return env->NewStringUTF(ready?"READY":"NOT_INIT");}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeOpen)(JNIEnv* env,jobject,jstring dir,jbyteArray bytes,jstring coreId,jstring path,jstring saves){
    std::lock_guard<std::mutex> l(mutex);
    if(!ready)return env->NewStringUTF("Engine not initialized");
    if(!bytes)return env->NewStringUTF("Missing ROM");
    const std::string id=str(env,coreId);
    jsize n=env->GetArrayLength(bytes);
    const bool mapped=id=="melondsds"&&n==0&&pendingRomDescriptor>=0;
    if(n>64*1024*1024||(n<=0&&id!="pcsx"&&!mapped))return env->NewStringUTF("ROM size invalid");
    closeCore();
    if(!openCore(str(env,dir),str(env,saves),id))return env->NewStringUTF(error.c_str());
    contentPath=str(env,path);
    retro_game_info info{};
    // Gearsystem uses the suffix even with an in-memory ROM to distinguish SMS/GG.
    if(!contentPath.empty())info.path=contentPath.c_str();
    if(needFullpath){
        if(contentPath.empty()){closeCore();return env->NewStringUTF("Core requires a ROM file");}
        info.path=contentPath.c_str();
    }else if(mapped){
        struct stat st{};
        if(fstat(pendingRomDescriptor,&st)!=0||!S_ISREG(st.st_mode)||st.st_size<0x200||
           static_cast<uint64_t>(st.st_size)>NDS_MAX_ROM_BYTES){closeCore();return env->NewStringUTF("Invalid Nintendo DS ROM file");}
        void* view=mmap(nullptr,static_cast<size_t>(st.st_size),PROT_READ,MAP_PRIVATE,pendingRomDescriptor,0);
        if(view==MAP_FAILED){closeCore();return env->NewStringUTF("Unable to read the ROM file");}
        mappedRom=view;mappedRomBytes=static_cast<size_t>(st.st_size);
        info.data=mappedRom;info.size=mappedRomBytes;
    }else{
        rom.resize(n);env->GetByteArrayRegion(bytes,0,n,reinterpret_cast<jbyte*>(rom.data()));
        if(env->ExceptionCheck()){closeCore();return nullptr;}
        info.data=rom.data();info.size=rom.size();
    }
    if(!fn_retro_load_game(&info)){closeCore();return env->NewStringUTF("Core rejected ROM");}
    loaded=true;
    // Explicit player 1 joypad; preserve mGBA's previously tested controller setup.
    if(id!="mgba")fn_retro_set_controller_port_device(0,RETRO_DEVICE_JOYPAD);
    fn_retro_get_system_av_info(&av);
    if(!std::isfinite(av.timing.fps)||av.timing.fps<10||av.timing.fps>240||
       !std::isfinite(av.timing.sample_rate)||av.timing.sample_rate<8000||av.timing.sample_rate>192000){
        closeCore();return env->NewStringUTF("Invalid core timing");
    }
    __android_log_print(ANDROID_LOG_INFO,"PocketLibretro","Loaded %s at %.3f fps / %.0f Hz",coreName.c_str(),av.timing.fps,av.timing.sample_rate);
    return env->NewStringUTF("");
}
#ifdef __ANDROID__
JNIEXPORT jstring JNICALL JNI_METHOD(nativeOpenPsp)(JNIEnv* env,jobject,jstring dir,jstring path,jstring saves,jobject surface,jint resolution){
    std::lock_guard<std::mutex> l(mutex);
    if(!ready||loaded||handle)return env->NewStringUTF("Engine busy or unavailable");
    const std::string file=str(env,path);
    if(file.empty())return env->NewStringUTF("PSP image missing");
    ANativeWindow* window=surface?ANativeWindow_fromSurface(env,surface):nullptr;
    if(!window)return env->NewStringUTF("No GPU surface");
    const bool attached=hardware.attach(window);ANativeWindow_release(window);
    if(!attached)return env->NewStringUTF("Unable to attach PSP surface");
    pspResolution=std::clamp(static_cast<int>(resolution),1,4);
    if(!openCore(str(env,dir),str(env,saves),"ppsspp")){
        const std::string why=error;closeCore();return env->NewStringUTF(why.c_str());
    }
    contentPath=file;
    retro_game_info info{};info.path=contentPath.c_str();
    if(!fn_retro_load_game(&info)){
        const std::string why=hardware.failure().empty()?"PPSSPP rejected the image":hardware.failure();
        closeCore();return env->NewStringUTF(why.c_str());
    }
    loaded=true;
    fn_retro_set_controller_port_device(0,RETRO_DEVICE_JOYPAD);
    fn_retro_get_system_av_info(&av);
    if(!std::isfinite(av.timing.fps)||av.timing.fps<10||av.timing.fps>240||
       !std::isfinite(av.timing.sample_rate)||av.timing.sample_rate<8000||av.timing.sample_rate>192000){
        closeCore();return env->NewStringUTF("Invalid PPSSPP timing");
    }
    if(!hardware.start(av.geometry)){
        const std::string why=hardware.failure();closeCore();return env->NewStringUTF(why.c_str());
    }
    return env->NewStringUTF("");
}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeOpenFlycast)(JNIEnv* env,jobject,jstring dir,jstring path,jstring saves,jobject surface){
    std::lock_guard<std::mutex> l(mutex);
    if(!ready||loaded||handle)return env->NewStringUTF("Engine busy or unavailable");
    const std::string file=str(env,path);
    if(file.empty())return env->NewStringUTF("Dreamcast image missing");
    ANativeWindow* window=surface?ANativeWindow_fromSurface(env,surface):nullptr;
    if(!window)return env->NewStringUTF("No GPU surface");
    const bool attached=hardware.attach(window);ANativeWindow_release(window);
    if(!attached)return env->NewStringUTF("Unable to attach Dreamcast surface");
    if(!openCore(str(env,dir),str(env,saves),"flycast")){
        const std::string why=error;closeCore();return env->NewStringUTF(why.c_str());
    }
    contentPath=file;
    retro_game_info info{};info.path=contentPath.c_str();
    if(!fn_retro_load_game(&info)){
        const std::string why=hardware.failure().empty()?"Flycast rejected the image":hardware.failure();
        closeCore();return env->NewStringUTF(why.c_str());
    }
    loaded=true;
    fn_retro_set_controller_port_device(0,RETRO_DEVICE_JOYPAD);
    fn_retro_get_system_av_info(&av);
    if(!std::isfinite(av.timing.fps)||av.timing.fps<10||av.timing.fps>240||
       !std::isfinite(av.timing.sample_rate)||av.timing.sample_rate<8000||av.timing.sample_rate>192000){
        closeCore();return env->NewStringUTF("Invalid Flycast timing");
    }
    if(!hardware.start(av.geometry)){
        const std::string why=hardware.failure();closeCore();return env->NewStringUTF(why.c_str());
    }
    return env->NewStringUTF("");
}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeOpenSaturn)(JNIEnv* env,jobject,jstring dir,jstring path,jstring saves,jobject surface){
    std::lock_guard<std::mutex> l(mutex);
    if(!ready||loaded||handle)return env->NewStringUTF("Engine busy or unavailable");
    const std::string file=str(env,path);
    if(file.empty())return env->NewStringUTF("Saturn disc missing");
    ANativeWindow* window=surface?ANativeWindow_fromSurface(env,surface):nullptr;
    if(!window)return env->NewStringUTF("No GPU surface");
    const bool attached=hardware.attach(window);ANativeWindow_release(window);
    if(!attached)return env->NewStringUTF("Unable to attach Saturn surface");
    if(!openCore(str(env,dir),str(env,saves),"yabasanshiro")){
        const std::string why=error;closeCore();return env->NewStringUTF(why.c_str());
    }
    contentPath=file;
    retro_game_info info{};info.path=contentPath.c_str();
    if(!fn_retro_load_game(&info)){
        const std::string why=hardware.failure().empty()?"Saturn game could not start. Check the BIOS and the disc files":hardware.failure();
        closeCore();return env->NewStringUTF(why.c_str());
    }
    loaded=true;
    fn_retro_set_controller_port_device(0,RETRO_DEVICE_JOYPAD);
    fn_retro_get_system_av_info(&av);
    if(!std::isfinite(av.timing.fps)||av.timing.fps<10||av.timing.fps>240||
       !std::isfinite(av.timing.sample_rate)||av.timing.sample_rate<8000||av.timing.sample_rate>192000){
        closeCore();return env->NewStringUTF("Invalid Saturn timing");
    }
    if(!hardware.start(av.geometry)){
        const std::string why=hardware.failure();closeCore();return env->NewStringUTF(why.c_str());
    }
    return env->NewStringUTF("");
}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeOpenN64)(JNIEnv* env,jobject,jstring dir,jbyteArray bytes,jstring saves,jobject surface,jint resolution,jint graphics){
    std::lock_guard<std::mutex> l(mutex);
    if(!ready||loaded||handle)return env->NewStringUTF("Engine busy or unavailable");
    const jsize size=bytes?env->GetArrayLength(bytes):0;
    if(size<4096||size>64*1024*1024||size%4)return env->NewStringUTF("Invalid N64 ROM size");
    jbyte magic[4];env->GetByteArrayRegion(bytes,0,4,magic);
    if(env->ExceptionCheck())return env->NewStringUTF("Cannot read N64 ROM");
    if(static_cast<uint8_t>(magic[0])!=0x80||magic[1]!=0x37||magic[2]!=0x12||magic[3]!=0x40)
        return env->NewStringUTF("Invalid canonical N64 ROM header");
    ANativeWindow* window=surface?ANativeWindow_fromSurface(env,surface):nullptr;
    if(!window)return env->NewStringUTF("No GPU surface");
    const bool attached=hardware.attach(window);ANativeWindow_release(window);
    if(!attached)return env->NewStringUTF("Unable to attach N64 surface");
    n64Resolution=std::clamp(static_cast<int>(resolution),1,4);
    n64Graphics=static_cast<int>(graphics)&(N64_ACCURATE_BLENDING|N64_NATIVE_2D|N64_SMOOTH_JOINS|N64_SYNC_COLOR);
    if(!openCore(str(env,dir),str(env,saves),"mupen64")){
        const std::string why=error;closeCore();return env->NewStringUTF(why.c_str());
    }
    try{rom.resize(static_cast<size_t>(size));}catch(const std::bad_alloc&){closeCore();return env->NewStringUTF("Not enough memory for N64 ROM");}
    env->GetByteArrayRegion(bytes,0,size,reinterpret_cast<jbyte*>(rom.data()));
    if(env->ExceptionCheck()){closeCore();return env->NewStringUTF("Cannot read N64 ROM");}
    // Null path deliberately prevents auto-discovery of 64DD / Transfer Pak sidecar files.
    retro_game_info info{};info.data=rom.data();info.size=rom.size();
    if(!fn_retro_load_game(&info)){
        const std::string why=hardware.failure().empty()?"Mupen64Plus-Next rejected the ROM":hardware.failure();
        closeCore();return env->NewStringUTF(why.c_str());
    }
    loaded=true;
    fn_retro_set_controller_port_device(0,RETRO_DEVICE_JOYPAD);
    for(unsigned port=1;port<4;++port)fn_retro_set_controller_port_device(port,RETRO_DEVICE_NONE);
    fn_retro_get_system_av_info(&av);
    if(!std::isfinite(av.timing.fps)||av.timing.fps<10||av.timing.fps>240||
       !std::isfinite(av.timing.sample_rate)||av.timing.sample_rate<8000||av.timing.sample_rate>192000){
        closeCore();return env->NewStringUTF("Invalid N64 timing");
    }
    if(!hardware.start(av.geometry)){
        const std::string why=hardware.failure();closeCore();return env->NewStringUTF(why.c_str());
    }
    return env->NewStringUTF("");
}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeOpenGameCube)(JNIEnv* env,jobject,jstring dir,jstring path,jstring saves,jobject surface,jint resolution,jboolean fastmem){
    std::lock_guard<std::mutex> l(mutex);
    if(!ready||loaded||handle)return env->NewStringUTF("Engine busy or unavailable");
    const std::string file=str(env,path);
    if(file.empty())return env->NewStringUTF("GameCube image missing");
    ANativeWindow* window=surface?ANativeWindow_fromSurface(env,surface):nullptr;
    if(!window)return env->NewStringUTF("No GPU surface");
    const bool attached=hardware.attach(window);ANativeWindow_release(window);
    if(!attached)return env->NewStringUTF("Unable to attach GameCube surface");
    gcResolution=std::clamp(static_cast<int>(resolution),1,2);gcFastmem=fastmem==JNI_TRUE;
    if(!openCore(str(env,dir),str(env,saves),"dolphin")){
        const std::string why=error;closeCore();return env->NewStringUTF(why.c_str());
    }
    contentPath=file;
    retro_game_info info{};info.path=contentPath.c_str();
    if(!fn_retro_load_game(&info)){
        const std::string why=hardware.failure().empty()?"Dolphin rejected the image":hardware.failure();
        closeCore();return env->NewStringUTF(why.c_str());
    }
    loaded=true;
    fn_retro_set_controller_port_device(0,RETRO_DEVICE_JOYPAD);
    for(unsigned port=1;port<4;++port)fn_retro_set_controller_port_device(port,RETRO_DEVICE_NONE);
    fn_retro_get_system_av_info(&av);
    if(!std::isfinite(av.timing.fps)||av.timing.fps<10||av.timing.fps>240||
       !std::isfinite(av.timing.sample_rate)||av.timing.sample_rate<8000||av.timing.sample_rate>192000){
        closeCore();return env->NewStringUTF("Invalid Dolphin timing");
    }
    if(!hardware.start(av.geometry)){
        const std::string why=hardware.failure();closeCore();return env->NewStringUTF(why.c_str());
    }
    return env->NewStringUTF("");
}
JNIEXPORT void JNICALL JNI_METHOD(nativeSetFlycastTriggers)(JNIEnv*,jobject,jint left,jint right){
    std::lock_guard<std::mutex> l(mutex);
    if(isFlycast||isGc){analogTriggers[0]=static_cast<int16_t>(std::clamp(left,0,32767));analogTriggers[1]=static_cast<int16_t>(std::clamp(right,0,32767));}
}
JNIEXPORT jlong JNICALL JNI_METHOD(nativeHardwareFrames)(JNIEnv*,jobject){
    std::lock_guard<std::mutex> l(mutex);return static_cast<jlong>(hardware.frames());
}
JNIEXPORT void JNICALL JNI_METHOD(nativeHardwareOptions)(JNIEnv*,jobject,jint scale,jboolean smooth,jint effect,jint intensity){
    std::lock_guard<std::mutex> l(mutex);
    if(hardware.active()){hardware.options(std::clamp(scale,0,3),smooth==JNI_TRUE);hardware.shader(std::clamp(effect,0,6),std::clamp(intensity,0,100));}
}
JNIEXPORT void JNICALL JNI_METHOD(nativeHardwareFast)(JNIEnv*,jobject,jboolean fast){
    std::lock_guard<std::mutex> l(mutex);hardware.fast(fast==JNI_TRUE);
}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeHardwareFailure)(JNIEnv* env,jobject){
    std::lock_guard<std::mutex> l(mutex);
    return env->NewStringUTF(!error.empty()?error.c_str():hardware.failure().empty()?"Hardware core stopped unexpectedly":hardware.failure().c_str());
}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeGpuTestOpen)(JNIEnv* env,jobject,jobject surface){
    std::lock_guard<std::mutex> l(mutex);
    if(!ready||loaded||handle)return env->NewStringUTF("Engine busy or unavailable");
    ANativeWindow* window=surface?ANativeWindow_fromSurface(env,surface):nullptr;
    if(!window)return env->NewStringUTF("No GPU surface");
    const bool attached=hardware.attach(window);ANativeWindow_release(window);
    if(!attached)return env->NewStringUTF("Unable to attach GPU surface");
    if(!openCore("","","gpu_test")){
        const std::string why=error;closeCore();return env->NewStringUTF(why.c_str());
    }
    retro_game_info test{};
    if(!fn_retro_load_game(&test)){
        const std::string why=hardware.failure().empty()?"GPU core rejected context":hardware.failure();
        closeCore();return env->NewStringUTF(why.c_str());
    }
    loaded=true;
    fn_retro_get_system_av_info(&av);
    if(!hardware.start(av.geometry)){
        const std::string why=hardware.failure();closeCore();return env->NewStringUTF(why.c_str());
    }
    return env->NewStringUTF("");
}
JNIEXPORT jstring JNICALL JNI_METHOD(nativeGpuTestDevice)(JNIEnv* env,jobject){
    std::lock_guard<std::mutex> l(mutex);return env->NewStringUTF(hardware.device().c_str());
}
JNIEXPORT jboolean JNICALL JNI_METHOD(nativeGpuTestStep)(JNIEnv*,jobject){
    std::lock_guard<std::mutex> l(mutex);
    if(!loaded||!hardware.active()||stopRequested)return JNI_FALSE;
    const unsigned before=hardware.frames();
    fn_retro_run();++runs;
    return !stopRequested&&hardware.frames()>before?JNI_TRUE:JNI_FALSE;
}
#endif
JNIEXPORT jstring JNICALL JNI_METHOD(nativeCoreName)(JNIEnv* env,jobject){std::lock_guard<std::mutex> l(mutex);return env->NewStringUTF(coreName.c_str());}
JNIEXPORT jfloat JNICALL JNI_METHOD(nativeAspect)(JNIEnv*,jobject){
    std::lock_guard<std::mutex> l(mutex);return av.geometry.aspect_ratio;
}
JNIEXPORT jdoubleArray JNICALL JNI_METHOD(nativeTiming)(JNIEnv* env,jobject){
    std::lock_guard<std::mutex> l(mutex);jdouble v[]={av.timing.fps,av.timing.sample_rate};
    auto result=env->NewDoubleArray(2);if(result)env->SetDoubleArrayRegion(result,0,2,v);return result;
}
JNIEXPORT jintArray JNICALL JNI_METHOD(nativeStep)(JNIEnv* env,jobject,jint mask,jint lx,jint ly,jint rx,jint ry){
    std::lock_guard<std::mutex> l(mutex);if(!loaded||stopRequested)return nullptr;
    pad=static_cast<uint16_t>(mask);
    const jint axes[]={lx,ly,rx,ry};for(int i=0;i<4;i++)analogAxes[i]=static_cast<int16_t>(std::clamp(axes[i],-32767,32767));
    {std::lock_guard<std::mutex> a(audioMutex);audio.clear();}fn_retro_run();++runs;
    if(stopRequested){std::lock_guard<std::mutex> a(audioMutex);audio.clear();return nullptr;}
    if(pixels.empty())return env->NewIntArray(0);
    auto arr=env->NewIntArray(static_cast<jsize>(pixels.size()+2));if(!arr)return nullptr;
    jint dims[]={static_cast<jint>(width),static_cast<jint>(height)};
    env->SetIntArrayRegion(arr,0,2,dims);env->SetIntArrayRegion(arr,2,static_cast<jsize>(pixels.size()),pixels.data());return arr;
}
JNIEXPORT jshortArray JNICALL JNI_METHOD(nativeAudio)(JNIEnv* env,jobject){
    std::lock_guard<std::mutex> l(mutex);std::lock_guard<std::mutex> a(audioMutex);auto result=env->NewShortArray(static_cast<jsize>(audio.size()));
    if(result&&!audio.empty())env->SetShortArrayRegion(result,0,static_cast<jsize>(audio.size()),audio.data());audio.clear();return result;
}
JNIEXPORT jlongArray JNICALL JNI_METHOD(nativeStats)(JNIEnv* env,jobject){
    std::lock_guard<std::mutex> l(mutex);jlong v[]={static_cast<jlong>(runs),static_cast<jlong>(videoCalls),static_cast<jlong>(audioFrames),static_cast<jlong>(inputPolls),static_cast<jlong>(inputReads),static_cast<jlong>(activeReads)};
    auto result=env->NewLongArray(6);if(result)env->SetLongArrayRegion(result,0,6,v);return result;
}
JNIEXPORT jbyteArray JNICALL JNI_METHOD(nativeReadMemory)(JNIEnv* env,jobject,jint id){
    std::lock_guard<std::mutex> l(mutex);
    if(!loaded || (id!=RETRO_MEMORY_SAVE_RAM && id!=RETRO_MEMORY_RTC))return nullptr;
    if(flushSave&&id==RETRO_MEMORY_SAVE_RAM){flushSave();return nullptr;}
    size_t size=fn_retro_get_memory_size(id);void* data=fn_retro_get_memory_data(id);
    if(!data||size==0||size>(isNds?16u:1u)*1024*1024)return nullptr;
    auto result=env->NewByteArray(static_cast<jsize>(size));
    if(result)env->SetByteArrayRegion(result,0,static_cast<jsize>(size),static_cast<const jbyte*>(data));
    return result;
}
JNIEXPORT jboolean JNICALL JNI_METHOD(nativeRestoreMemory)(JNIEnv* env,jobject,jint id,jbyteArray bytes){
    std::lock_guard<std::mutex> l(mutex);
    if(!loaded||runs!=0||!bytes||(id!=RETRO_MEMORY_SAVE_RAM&&id!=RETRO_MEMORY_RTC))return JNI_FALSE;
    size_t size=fn_retro_get_memory_size(id);void* data=fn_retro_get_memory_data(id);
    size_t count=static_cast<size_t>(env->GetArrayLength(bytes));
    if(!data||count==0||count>size||size>(isNds?16u:1u)*1024*1024||((id==RETRO_MEMORY_RTC||isN64)&&count!=size))return JNI_FALSE;
    env->GetByteArrayRegion(bytes,0,static_cast<jsize>(count),static_cast<jbyte*>(data));
    return env->ExceptionCheck()?JNI_FALSE:JNI_TRUE;
}
JNIEXPORT jboolean JNICALL JNI_METHOD(nativePspStateReady)(JNIEnv*,jobject){
    std::lock_guard<std::mutex> l(mutex);
    return loaded&&isPsp&&!stopRequested&&runs>0&&pspStateReady&&pspStateReady()?JNI_TRUE:JNI_FALSE;
}
JNIEXPORT jbyteArray JNICALL JNI_METHOD(nativeSaveState)(JNIEnv* env,jobject){
    std::lock_guard<std::mutex> l(mutex);
    if(!loaded||stopRequested||runs==0)return nullptr;
    if(isPsp){
        if(!pspStateReady||!pspStateReady()||!pspSaveState)return nullptr;
        void* raw=nullptr;size_t size=0;
        const bool saved=pspSaveState(&raw,&size);
        std::unique_ptr<void,decltype(&std::free)> bytes(raw,&std::free);
        if(!saved||!raw||!size||size>PSP_MAX_STATE_BYTES||stopRequested)return nullptr;
        auto arr=env->NewByteArray(static_cast<jsize>(size));
        if(arr)env->SetByteArrayRegion(arr,0,static_cast<jsize>(size),static_cast<const jbyte*>(raw));
        __android_log_print(ANDROID_LOG_INFO,"PocketLibretro","PSP state saved (%zu bytes)",size);
        return arr;
    }
    size_t size=fn_retro_serialize_size();
    if(!size||size>(isFlycast?FLYCAST_MAX_STATE_BYTES:isN64?N64_MAX_STATE_BYTES:RETRO_MAX_STATE_BYTES))return nullptr;
    std::vector<uint8_t> bytes;
    try{bytes.resize(size);}catch(const std::bad_alloc&){return nullptr;}
    if(!fn_retro_serialize(bytes.data(),size))return nullptr;
    auto arr=env->NewByteArray(static_cast<jsize>(size));
    if(arr)env->SetByteArrayRegion(arr,0,static_cast<jsize>(size),reinterpret_cast<const jbyte*>(bytes.data()));
    return arr;
}
JNIEXPORT void JNICALL JNI_METHOD(nativeSetSaturnInterpreter)(JNIEnv*,jobject,jboolean value){
    std::lock_guard<std::mutex> l(mutex);saturnInterpreter=value==JNI_TRUE;
}
JNIEXPORT void JNICALL JNI_METHOD(nativeSetTrail)(JNIEnv* env,jobject,jstring path){
    const char* chars=env->GetStringUTFChars(path,nullptr);
    if(!chars)return;
    {std::lock_guard<std::mutex> l(logMutex);trailPath=chars;trailLines=0;}
    env->ReleaseStringUTFChars(path,chars);
}
JNIEXPORT jboolean JNICALL JNI_METHOD(nativeSaveStateFile)(JNIEnv* env,jobject,jstring path){
    std::lock_guard<std::mutex> l(mutex);
    if(!(isGc||isNds||isSaturn)||!loaded||stopRequested||runs==0||!path)return JNI_FALSE;
    const std::string file=str(env,path);
    const size_t size=fn_retro_serialize_size();
    if(file.empty()||!size||size>StateFile::MAX_RAW_BYTES)return JNI_FALSE;
    std::vector<uint8_t> bytes;
    try{bytes.resize(size);}catch(const std::bad_alloc&){return JNI_FALSE;}
    if(!fn_retro_serialize(bytes.data(),size)||stopRequested)return JNI_FALSE;
    const bool written=StateFile::write(file,bytes);
    __android_log_print(written?ANDROID_LOG_INFO:ANDROID_LOG_ERROR,"PocketLibretro","State file %s (%zu bytes)",written?"saved":"not written",size);
    return written?JNI_TRUE:JNI_FALSE;
}
// 0 loaded, 1 unreadable file (game untouched), 2 rejected by the core (restart needed).
JNIEXPORT jint JNICALL JNI_METHOD(nativeLoadStateFile)(JNIEnv* env,jobject,jstring path){
    std::lock_guard<std::mutex> l(mutex);
    if(!(isGc||isNds||isSaturn)||!loaded||stopRequested||runs==0||!path)return 1;
    std::vector<uint8_t> bytes;
    if(!StateFile::read(str(env,path),bytes))return 1;
    const bool restored=fn_retro_unserialize(bytes.data(),bytes.size())&&!stopRequested;
    {std::lock_guard<std::mutex> a(audioMutex);audio.clear();}
    __android_log_print(restored?ANDROID_LOG_INFO:ANDROID_LOG_ERROR,"PocketLibretro","GameCube state %s (%zu bytes)",restored?"loaded":"rejected",bytes.size());
    if(!restored){error="Dolphin rejected the state. Restart the game from Retro.";stopRequested=true;return 2;}
    return 0;
}
JNIEXPORT jboolean JNICALL JNI_METHOD(nativeLoadState)(JNIEnv* env,jobject,jbyteArray state){
    std::lock_guard<std::mutex> l(mutex);
    if(!loaded||stopRequested||!state)return JNI_FALSE;
    // PSP must already have completed boot on its owner/GL thread.
    if(isPsp&&(!runs||!pspStateReady||!pspStateReady()))return JNI_FALSE;
    jsize size=env->GetArrayLength(state);
    if(size<=0||static_cast<size_t>(size)>(isPsp?PSP_MAX_STATE_BYTES:isFlycast?FLYCAST_MAX_STATE_BYTES:isN64?N64_MAX_STATE_BYTES:RETRO_MAX_STATE_BYTES))return JNI_FALSE;
    if(isN64&&static_cast<size_t>(size)!=fn_retro_serialize_size())return JNI_FALSE;
    std::vector<uint8_t> bytes;
    try{bytes.resize(static_cast<size_t>(size));}catch(const std::bad_alloc&){return JNI_FALSE;}
    env->GetByteArrayRegion(state,0,size,reinterpret_cast<jbyte*>(bytes.data()));
    if(env->ExceptionCheck())return JNI_FALSE;
    // A cold resume used to hit the runs==0 guard above and was rejected
    // before the core ever saw the state. Some cores defer setup until retro_run.
    // Warm up once using neutral input; no frame/audio is delivered to the UI.
    const bool cold=(runs==0);
    if(cold){
        pad=0;std::fill(analogAxes,analogAxes+4,0);
        audio.clear();
        fn_retro_run();++runs;
        if(stopRequested){audio.clear();pixels.clear();return JNI_FALSE;}
    }
    const bool restored=fn_retro_unserialize(bytes.data(),bytes.size())&&!stopRequested&&(!isN64||(n64StateResult&&*n64StateResult));
    audio.clear();
    if((isPsp||isFlycast||isN64)&&!restored){error="Hardware core rejected the state. Restart normally from Retro.";stopRequested=true;}
    if(cold){pixels.clear();width=height=0;}
    __android_log_print(restored?ANDROID_LOG_INFO:ANDROID_LOG_ERROR,"PocketLibretro",
        "%s state load (%s, %d bytes)",restored?"Successful":"Rejected",cold?"cold resume":"in-game",size);
    return restored?JNI_TRUE:JNI_FALSE;
}
JNIEXPORT jboolean JNICALL JNI_METHOD(nativeSetPsxController)(JNIEnv*,jobject,jboolean dualshock){
    std::lock_guard<std::mutex> l(mutex);
    if(!loaded||!isPsx)return JNI_FALSE;
    fn_retro_set_controller_port_device(0,dualshock?RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_ANALOG,1):RETRO_DEVICE_JOYPAD);
    return JNI_TRUE;
}
JNIEXPORT jintArray JNICALL JNI_METHOD(nativeDiskInfo)(JNIEnv* env,jobject){
    std::lock_guard<std::mutex> l(mutex);
    jint info[]={0,-1};
    if(loaded&&isPsx&&disk.get_num_images&&disk.get_image_index){
        info[0]=static_cast<jint>(disk.get_num_images());info[1]=static_cast<jint>(disk.get_image_index());
    }
    auto arr=env->NewIntArray(2);if(arr)env->SetIntArrayRegion(arr,0,2,info);return arr;
}
JNIEXPORT jboolean JNICALL JNI_METHOD(nativeSwitchDisk)(JNIEnv*,jobject,jint index){
    std::lock_guard<std::mutex> l(mutex);
    if(!loaded||!isPsx||!disk.set_eject_state||!disk.set_image_index||!disk.get_num_images||
       !disk.get_image_index||index<0||static_cast<unsigned>(index)>=disk.get_num_images())return JNI_FALSE;
    unsigned old=disk.get_image_index();
    if(old==static_cast<unsigned>(index))return JNI_TRUE;
    if(!disk.set_eject_state(true))return JNI_FALSE;
    bool ok=disk.set_image_index(static_cast<unsigned>(index));
    if(!ok)disk.set_image_index(old);
    bool closed=disk.set_eject_state(false);
    return ok&&closed?JNI_TRUE:JNI_FALSE;
}
JNIEXPORT void JNICALL JNI_METHOD(nativeClose)(JNIEnv*,jobject){std::lock_guard<std::mutex> l(mutex);closeCore();}
}
