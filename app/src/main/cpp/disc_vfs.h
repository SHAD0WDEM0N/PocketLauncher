#pragma once
#include "libretro.h"
#include <algorithm>
#include <cerrno>
#include <climits>
#include <cstdint>
#include <cstdio>
#include <dirent.h>
#include <fcntl.h>
#include <limits>
#include <string>
#include <sys/stat.h>
#include <unistd.h>
#include <unordered_map>

// The frontend owns read-only SAF descriptors for the entire core session.
// Each VFS open has an independent logical cursor, even when dup() shares an
// underlying open-file description. pread() never changes the provider offset.
struct retro_vfs_file_handle {
    int fd;
    std::string path;
    int64_t pos=0;
    bool mapped=false, writable=false;
};
struct retro_vfs_dir_handle {
    DIR* dir;
    std::string path;
    dirent* entry=nullptr;
    bool hidden=false;
};
namespace DiscVfs {
inline std::unordered_map<std::string,int> files;
inline bool requested=false;
inline bool alias(const char* p){return p&&files.find(p)!=files.end();}
inline const char* getPath(retro_vfs_file_handle* f){return f?f->path.c_str():nullptr;}
inline retro_vfs_file_handle* openFile(const char* p,unsigned mode,unsigned){
    if(!p||!*p)return nullptr;
    const bool writable=(mode&RETRO_VFS_FILE_ACCESS_WRITE)!=0;
    auto i=files.find(p);
    if(i!=files.end()){
        if(writable)return nullptr;
        int fd=fcntl(i->second,F_DUPFD_CLOEXEC,0);
        return fd<0?nullptr:new retro_vfs_file_handle{fd,p,0,true,false};
    }
    int flags=writable?((mode&RETRO_VFS_FILE_ACCESS_READ)?O_RDWR:O_WRONLY):O_RDONLY;
    if(writable)flags|=(mode&RETRO_VFS_FILE_ACCESS_UPDATE_EXISTING)?0:(O_CREAT|O_TRUNC);
    int fd=::open(p,flags|O_CLOEXEC,0600);
    return fd<0?nullptr:new retro_vfs_file_handle{fd,p,0,false,writable};
}
inline int closeFile(retro_vfs_file_handle* f){if(!f)return -1;int r=::close(f->fd);delete f;return r;}
inline int64_t size(retro_vfs_file_handle* f){struct stat st{};return f&&fstat(f->fd,&st)==0?st.st_size:-1;}
inline int64_t tell(retro_vfs_file_handle* f){return !f?-1:f->mapped?f->pos:lseek(f->fd,0,SEEK_CUR);}
inline int64_t seek(retro_vfs_file_handle* f,int64_t offset,int origin){
    if(!f||origin<0||origin>2)return -1;
    if(!f->mapped)return lseek(f->fd,offset,origin==0?SEEK_SET:origin==1?SEEK_CUR:SEEK_END);
    int64_t base=origin==0?0:origin==1?f->pos:size(f);
    if(base<0||(offset>0&&base>INT64_MAX-offset)||(offset<0&&offset < -base))return -1;
    return f->pos=base+offset;
}
inline int64_t readFile(retro_vfs_file_handle* f,void* data,uint64_t count){
    if(!f||count>static_cast<uint64_t>(SSIZE_MAX))return -1;
    ssize_t n; do {n=f->mapped?pread(f->fd,data,count,f->pos) : ::read(f->fd,data,count);}while(n<0&&errno==EINTR);
    if(f->mapped&&n>0)f->pos+=n;
    return n;
}
inline int64_t writeFile(retro_vfs_file_handle* f,const void* data,uint64_t count){
    if(!f||!f->writable||count>static_cast<uint64_t>(SSIZE_MAX))return -1;
    ssize_t n;do{n=::write(f->fd,data,count);}while(n<0&&errno==EINTR);return n;
}
inline int flush(retro_vfs_file_handle* f){return !f?-1:f->writable?fsync(f->fd):0;}
inline int removeFile(const char* p){return !p||alias(p)?-1:std::remove(p);}
inline int renameFile(const char* a,const char* b){return !a||!b||alias(a)||alias(b)?-1:std::rename(a,b);}
inline int64_t truncateFile(retro_vfs_file_handle* f,int64_t n){return !f||!f->writable||n<0?-1:ftruncate(f->fd,n);}
inline int statFile(const char* p,int32_t* bytes){
    if(!p)return 0;
    struct stat st{};
    auto i=files.find(p);
    if((i!=files.end()?fstat(i->second,&st): ::stat(p,&st))!=0)return 0;
    if(bytes)*bytes=static_cast<int32_t>(std::min<int64_t>(st.st_size,INT32_MAX));
    return RETRO_VFS_STAT_IS_VALID | (S_ISDIR(st.st_mode)?RETRO_VFS_STAT_IS_DIRECTORY:0) |
        (S_ISCHR(st.st_mode)?RETRO_VFS_STAT_IS_CHARACTER_SPECIAL:0);
}
inline int mkdirFile(const char* p){if(!p||alias(p))return -1;return ::mkdir(p,0700)==0?0:errno==EEXIST?-2:-1;}
inline retro_vfs_dir_handle* openDir(const char* p,bool hidden){
    if(!p)return nullptr;
    auto* dir=::opendir(p);
    return dir?new retro_vfs_dir_handle{dir,p,nullptr,hidden}:nullptr;
}
inline bool readDir(retro_vfs_dir_handle* d){
    if(!d)return false;
    while((d->entry=::readdir(d->dir))!=nullptr){
        const char* n=d->entry->d_name;
        if((n[0]=='.'&&(!n[1]||(n[1]=='.'&&!n[2])))||(!d->hidden&&n[0]=='.'))continue;
        return true;
    }
    return false;
}
inline const char* dirName(retro_vfs_dir_handle* d){return d&&d->entry?d->entry->d_name:nullptr;}
inline bool isDir(retro_vfs_dir_handle* d){
    if(!d||!d->entry)return false;
    if(d->entry->d_type==DT_DIR)return true;
    if(d->entry->d_type!=DT_UNKNOWN&&d->entry->d_type!=DT_LNK)return false;
    return (statFile((d->path+"/"+d->entry->d_name).c_str(),nullptr)&RETRO_VFS_STAT_IS_DIRECTORY)!=0;
}
inline int closeDir(retro_vfs_dir_handle* d){if(!d)return -1;int r=::closedir(d->dir);delete d;return r;}
// VFS version 4 adds a 64-bit stat after closedir. The pinned header predates it.
inline int stat64File(const char* p,int64_t* bytes){
    if(!p)return 0;
    struct stat st{};
    auto i=files.find(p);
    if((i!=files.end()?fstat(i->second,&st): ::stat(p,&st))!=0)return 0;
    if(bytes)*bytes=static_cast<int64_t>(st.st_size);
    return RETRO_VFS_STAT_IS_VALID | (S_ISDIR(st.st_mode)?RETRO_VFS_STAT_IS_DIRECTORY:0) |
        (S_ISCHR(st.st_mode)?RETRO_VFS_STAT_IS_CHARACTER_SPECIAL:0);
}
inline retro_vfs_interface iface={getPath,openFile,closeFile,size,tell,seek,readFile,writeFile,flush,removeFile,renameFile,
    truncateFile,statFile,mkdirFile,openDir,readDir,dirName,isDir,closeDir};
struct InterfaceV4 { retro_vfs_interface base; int (*stat_64)(const char*,int64_t*); };
inline InterfaceV4 ifaceV4={iface,stat64File};
}
