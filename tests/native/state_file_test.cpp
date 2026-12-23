#include "state_file.h"
#include <cassert>
#include <cstdlib>
int main(){
    const std::string path="state-file-test.bin";
    std::vector<uint8_t> data(9u*1024*1024+17),back;
    for(size_t i=0;i<data.size();i+=4096)data[i]=static_cast<uint8_t>(i>>12);
    assert(StateFile::write(path,data));
    assert(StateFile::read(path,back)&&back==data);
    FILE* f=std::fopen(path.c_str(),"r+b");assert(f);
    std::fseek(f,0,SEEK_END);const long size=std::ftell(f);std::fclose(f);
    assert(size<static_cast<long>(data.size()/10));
    assert(truncate(path.c_str(),size/2)==0);
    assert(!StateFile::read(path,back));
    assert(!StateFile::read("missing-state.bin",back));
    std::remove(path.c_str());
    std::puts("State file round trip, truncation and missing file PASS");
}
