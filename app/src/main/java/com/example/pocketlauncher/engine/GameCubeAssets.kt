package com.example.pocketlauncher.engine

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/** Dolphin's per-game settings folder (Sys). No Nintendo BIOS or firmware is bundled. */
object GameCubeAssets{
    private const val VERSION="e322f66"
    private fun base(context:Context)=File(context.filesDir,"libretro/gamecube")
    /** Memory cards and settings live here and are written by Dolphin itself. */
    fun saves(context:Context)=File(base(context),"saves").apply{mkdirs()}
    fun system(context:Context,stopped:()->Boolean):File{
        val root=File(base(context),"system-$VERSION")
        val target=File(root,"dolphin-emu/Sys")
        if(File(target,".complete").isFile)return root
        val temp=File(root,"install").apply{deleteRecursively();mkdirs()}
        try{
            ZipInputStream(context.assets.open("dolphin-sys.zip")).use{zip->
                var total=0L;var entries=0
                val buffer=ByteArray(65536)
                while(true){
                    if(stopped())throw IOException("Cancelled")
                    val entry=zip.nextEntry?:break
                    if(++entries>20000)throw IOException("Too many Dolphin support files")
                    val file=File(temp,entry.name)
                    if(!file.canonicalPath.startsWith(temp.canonicalPath+File.separator))throw IOException("Unsafe Dolphin asset path")
                    if(entry.isDirectory)file.mkdirs()
                    else{
                        file.parentFile?.mkdirs()
                        file.outputStream().use{out->
                            while(true){
                                val n=zip.read(buffer);if(n<0)break
                                total+=n;if(total>128L*1024*1024)throw IOException("Dolphin support files too large")
                                out.write(buffer,0,n)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            if(!File(temp,"codehandler.bin").isFile)throw IOException("Dolphin support files incomplete")
            File(temp,".complete").writeText(VERSION)
            target.parentFile?.mkdirs()
            if(target.exists())target.deleteRecursively()
            if(!temp.renameTo(target))throw IOException("Cannot finish Dolphin support file installation")
            return root
        }finally{temp.deleteRecursively()}
    }
}
