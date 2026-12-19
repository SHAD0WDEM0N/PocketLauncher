package com.example.pocketlauncher.update

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Transfer only known save/RTC/state files; no ROMs, keys, or arbitrary paths. */
object SaveTransfer{
    private const val MAX_ENTRY=16*1024*1024
    private const val MAX_TOTAL=256L*1024*1024
    private val allowed=Regex("(?:saves/[0-9a-f]{40}/(?:battery\\.sav|clock\\.rtc)|states/(?:mgba-26b7884|fceumm-fb919fb|snes9x-af870e0|genesis-51348f6|pcsx-e18c574)/[0-9a-f]{40}/slot-(?:[1-9]|10)\\.state|psx/cards/pcsx-card2\\.mcd)")
    private fun relative(name:String)=name.removePrefix("files/").removePrefix("libretro/")
    fun export(context:Context,uri:Uri):Int{
        val root=File(context.filesDir,"libretro")
        var count=0
        val stream=context.contentResolver.openOutputStream(uri,"w")?:throw IOException("Cannot create backup")
        ZipOutputStream(stream).use{zip->
            root.walkTopDown().filter{it.isFile}.forEach{f->
                val name=f.relativeTo(root).invariantSeparatorsPath
                if(allowed.matches(name)){
                    zip.putNextEntry(ZipEntry("libretro/"+name));f.inputStream().use{it.copyTo(zip)};zip.closeEntry();count++
                }
            }
        }
        return count
    }
    fun importBackup(context:Context,uri:Uri):Pair<Int,Int>{
        val root=File(context.filesDir,"libretro")
        var imported=0;var skipped=0;var total=0L;var entries=0
        val stream=context.contentResolver.openInputStream(uri)?:throw IOException("Cannot read backup")
        ZipInputStream(stream).use{zip->
            while(true){
                val entry=zip.nextEntry?:break
                if(++entries>4096)throw IOException("Too many backup entries")
                val name=relative(entry.name)
                if(entry.isDirectory){zip.closeEntry();continue}
                if(!allowed.matches(name))throw IOException("Unexpected backup entry: "+entry.name.take(100))
                val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){val n=zip.read(buffer);if(n<0)break
                    total+=n
                    if(out.size()+n>MAX_ENTRY||total>MAX_TOTAL)throw IOException("Backup size limit exceeded")
                    out.write(buffer,0,n)
                }
                val file=File(root,name)
                if(file.exists()||File(file.path+".bak").exists()){skipped++}
                else{
                    file.parentFile?.mkdirs()
                    val atomic=AtomicFile(file);val output=atomic.startWrite()
                    try{output.write(out.toByteArray());atomic.finishWrite(output);imported++}catch(e:Exception){atomic.failWrite(output);throw e}
                }
                zip.closeEntry()
            }
        }
        return imported to skipped
    }
}
