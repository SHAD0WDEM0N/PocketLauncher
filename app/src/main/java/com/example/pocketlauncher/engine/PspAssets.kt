package com.example.pocketlauncher.engine

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

object PspAssets{
    private const val VERSION="e49c0bd"
    /** Copy upstream replacement assets atomically; no proprietary BIOS import. */
    fun system(context:Context,stopped:()->Boolean):File{
        val root=File(context.filesDir,"libretro/psp/system-$VERSION").apply{mkdirs()}
        val target=File(root,"PPSSPP")
        if(File(target,"ppge_atlas.zim").isFile&&File(target,"flash0").isDirectory&&File(target,".complete").isFile)return root
        val temp=File(root,"PPSSPP-install").apply{deleteRecursively();mkdirs()}
        try{
            ZipInputStream(context.assets.open("ppsspp-system.zip")).use{zip->
                var total=0L;var entries=0
                val buf=ByteArray(65536)
                while(true){
                    if(stopped())throw IOException("Cancelled")
                    val entry=zip.nextEntry?:break
                    if(++entries>20000)throw IOException("Too many PPSSPP asset files")
                    val file=File(temp,entry.name)
                    if(!file.canonicalPath.startsWith(temp.canonicalPath+File.separator))throw IOException("Unsafe PPSSPP asset path")
                    if(entry.isDirectory)file.mkdirs()
                    else{
                        file.parentFile?.mkdirs()
                        file.outputStream().use{out->
                            while(true){
                                if(stopped())throw IOException("Cancelled")
                                val n=zip.read(buf);if(n<0)break
                                total+=n;if(total>256L*1024*1024)throw IOException("PPSSPP assets too large")
                                out.write(buf,0,n)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            if(!File(temp,"ppge_atlas.zim").isFile||!File(temp,"flash0").isDirectory)throw IOException("PPSSPP assets incomplete")
            File(temp,".complete").writeText(VERSION)
            if(target.exists())target.deleteRecursively()
            if(!temp.renameTo(target))throw IOException("Cannot finish PPSSPP asset installation")
            return root
        }finally{temp.deleteRecursively()}
    }
    fun saves(context:Context)=File(context.filesDir,"libretro/psp/memstick").apply{mkdirs()}
}
