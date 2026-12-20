#include "disc_vfs.h"
#include <cassert>
#include <cstring>
int main(){
    const char *p="data.iso", *alias="game.iso";
    int f=::open(p,O_CREAT|O_TRUNC|O_RDWR,0600); assert(f>=0); assert(::write(f,"0123456789",10)==10);
    DiscVfs::files.emplace(alias,f);
    int32_t size=0;assert(DiscVfs::statFile(alias,&size)==RETRO_VFS_STAT_IS_VALID&&size==10);
    assert(!DiscVfs::openFile(alias,RETRO_VFS_FILE_ACCESS_WRITE,0));
    auto a=DiscVfs::openFile(alias,RETRO_VFS_FILE_ACCESS_READ,0);
    auto b=DiscVfs::openFile(alias,RETRO_VFS_FILE_ACCESS_READ,0);
    assert(a&&b);char buf[4]={};
    assert(DiscVfs::seek(a,3,RETRO_VFS_SEEK_POSITION_START)==3);
    assert(DiscVfs::readFile(a,buf,3)==3&&!memcmp(buf,"345",3));
    assert(DiscVfs::readFile(b,buf,3)==3&&!memcmp(buf,"012",3));
    assert(DiscVfs::seek(a,-2,RETRO_VFS_SEEK_POSITION_END)==8);
    assert(DiscVfs::readFile(a,buf,3)==2&&!memcmp(buf,"89",2));
    assert(DiscVfs::seek(a,-11,RETRO_VFS_SEEK_POSITION_END)==-1);
    assert(DiscVfs::removeFile(alias)==-1);assert(DiscVfs::renameFile(alias,"x")==-1);
    DiscVfs::closeFile(a);DiscVfs::closeFile(b); ::close(f);
    DiscVfs::files.clear();
    auto out=DiscVfs::openFile("save",RETRO_VFS_FILE_ACCESS_WRITE,0);assert(out);
    assert(DiscVfs::writeFile(out,"abc",3)==3);assert(DiscVfs::flush(out)==0);assert(DiscVfs::closeFile(out)==0);
    puts("VFS read-only mapped files, independent cursors, seeks, save write PASS");
}
