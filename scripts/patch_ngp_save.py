#!/usr/bin/env python3
"""Make the Neo Geo Pocket core's cartridge save durable: atomic writes, and a flush hook."""
from pathlib import Path
import sys

def edit(path, old, new):
    text = path.read_text()
    if new in text:
        return
    if text.count(old) != 1:
        sys.exit(f"Unexpected source in {path.name}")
    path.write_text(text.replace(old, new))

root = Path(sys.argv[1])
system = root / "mednafen/ngp/system.c"
edit(system, """   MDFN_MakeFName(MDFNMKF_SAV, path_str, sizeof(path_str), 0, "flash");
   flash_fp = filestream_open(path_str,
         RETRO_VFS_FILE_ACCESS_WRITE,""", """   char temp_str[1032];
   MDFN_MakeFName(MDFNMKF_SAV, path_str, sizeof(path_str), 0, "flash");
   snprintf(temp_str, sizeof(temp_str), "%s.tmp", path_str);
   flash_fp = filestream_open(temp_str,
         RETRO_VFS_FILE_ACCESS_WRITE,""")
edit(system, """   filestream_write(flash_fp, s, len);
   filestream_close(flash_fp);

   return 1;""", """   if (filestream_write(flash_fp, s, len) != (int64_t)len)
   {
      filestream_close(flash_fp);
      remove(temp_str);
      return 0;
   }
   if (filestream_close(flash_fp) != 0)
      return 0;

   return rename(temp_str, path_str) == 0;""")
edit(system, "#include <stdint.h>\n", "#include <stdio.h>\n#include <stdint.h>\n")
edit(root / "libretro.c", "void retro_unload_game(void)\n{", """__attribute__((visibility("default"))) void retro_pocket_flush_save(void)
{
   flash_commit();
}

void retro_unload_game(void)
{""")
