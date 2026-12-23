#pragma once
// GameCube states are far larger than other cores' states, so they stay in native
// memory and are written compressed instead of crossing into the Java heap.
#include <algorithm>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <new>
#include <string>
#include <vector>
#include <unistd.h>
#include <zlib.h>

namespace StateFile {
constexpr uint64_t MAX_RAW_BYTES=384ull*1024*1024;
constexpr char MAGIC[8]={'P','L','S','T','A','T','E','1'};
constexpr size_t CHUNK=4u*1024*1024;
inline bool write(const std::string& path,const std::vector<uint8_t>& data){
    if(data.empty()||data.size()>MAX_RAW_BYTES)return false;
    gzFile out=gzopen(path.c_str(),"wb1");
    if(!out)return false;
    const uint64_t size=data.size();
    bool ok=gzwrite(out,MAGIC,sizeof(MAGIC))==static_cast<int>(sizeof(MAGIC))&&
        gzwrite(out,&size,sizeof(size))==static_cast<int>(sizeof(size));
    for(size_t at=0;ok&&at<data.size();){
        const auto part=static_cast<unsigned>(std::min(CHUNK,data.size()-at));
        ok=gzwrite(out,data.data()+at,part)==static_cast<int>(part);at+=part;
    }
    if(gzclose(out)!=Z_OK)ok=false;
    if(!ok)std::remove(path.c_str());
    return ok;
}
inline bool read(const std::string& path,std::vector<uint8_t>& data){
    gzFile in=gzopen(path.c_str(),"rb");
    if(!in)return false;
    char magic[8];uint64_t size=0;
    bool ok=gzread(in,magic,sizeof(magic))==static_cast<int>(sizeof(magic))&&!std::memcmp(magic,MAGIC,sizeof(magic))&&
        gzread(in,&size,sizeof(size))==static_cast<int>(sizeof(size))&&size>0&&size<=MAX_RAW_BYTES;
    if(ok){try{data.resize(static_cast<size_t>(size));}catch(const std::bad_alloc&){ok=false;}}
    for(size_t at=0;ok&&at<data.size();){
        const auto part=static_cast<unsigned>(std::min(CHUNK,data.size()-at));
        ok=gzread(in,data.data()+at,part)==static_cast<int>(part);at+=part;
    }
    // A longer or damaged stream is rejected, including a bad checksum.
    char extra;
    if(ok&&gzread(in,&extra,1)!=0)ok=false;
    if(gzclose(in)!=Z_OK)ok=false;
    return ok;
}
}
