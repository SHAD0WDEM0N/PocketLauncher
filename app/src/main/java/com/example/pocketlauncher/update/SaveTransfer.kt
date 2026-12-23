package com.example.pocketlauncher.update

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import com.example.pocketlauncher.library.GameHistory
import com.example.pocketlauncher.library.GameHistoryStore
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Transfer only known save/RTC/state files and validated game history; no ROMs, BIOS, keys, or arbitrary paths. */
object SaveTransfer{
    private const val MAX_ENTRY=16*1024*1024
    private const val MAX_TOTAL=256L*1024*1024
    private const val HISTORY_ENTRY="pocketlauncher/game-history.tsv"
    private val allowed=Regex("(?:saves/(?:(?:bsnesmercury-79d7f9d-p1|blastem-b910633|gearsystem-6827473|beetlepce-2e08e70|beetlengp-a50d5ac|beetlewswan-4b01295|melondsds-f394adb|yabasanshiro-848ad36)/)?[0-9a-f]{40}/(?:battery\\.sav|clock\\.rtc)|states/(?:mgba-26b7884|fceumm-fb919fb|snes9x-af870e0|genesis-51348f6|bsnesmercury-79d7f9d-p1|blastem-b910633|gearsystem-6827473|pcsx-e18c574|beetlepce-2e08e70|beetlengp-a50d5ac|beetlewswan-4b01295|melondsds-f394adb|yabasanshiro-848ad36)/[0-9a-f]{40}/(?:slot-(?:[1-9]|10)|resume)\\.state|psx/cards/pcsx-card2\\.mcd|saves/beetlengp-a50d5ac/[0-9a-f]{40}/game\\.flash)")
    // Memory Stick user-save files only; never flash0, system assets, or ROM data.
    private val pspSave=Regex("psp/memstick/(?:PSP/)?SAVEDATA/[A-Za-z0-9_-]{1,80}/[A-Za-z0-9_. -]{1,100}")
    private val dcSave=Regex("""system/flycast/dc/(?:dc_nvmem\.bin|vmu_save_[A-D][12]\.bin)""")
    private val dcState=Regex("""states/flycast-ec8e714-dc1/[0-9a-f]{40}/(?:slot-(?:[1-9]|10)|resume)\.state""")
    private val saturnSave=Regex("""saves/yabasanshiro-848ad36/yabasanshiro/backup\.bin""")
    private val ndsState=Regex("""states/(?:melondsds-f394adb|yabasanshiro-848ad36)/[0-9a-f]{40}/(?:slot-(?:[1-9]|10)|resume)\.state""")
    private fun entryLimit(name:String)=if(dcState.matches(name)||ndsState.matches(name))64*1024*1024 else MAX_ENTRY
    private fun allowedFile(name:String)=allowed.matches(name)||saturnSave.matches(name)||dcSave.matches(name)||dcState.matches(name)||(pspSave.matches(name)&&
        name.split('/').none{it=="."||it==".."}) 
    private fun relative(name:String)=name.removePrefix("files/").removePrefix("libretro/")
    fun export(context:Context,uri:Uri):Int{
        val root=File(context.filesDir,"libretro")
        var count=0
        val stream=context.contentResolver.openOutputStream(uri,"w")?:throw IOException("Cannot create backup")
        ZipOutputStream(stream).use{zip->
            val records=GameHistoryStore(context).snapshot()
            if(records.isNotEmpty()){
                val bytes=records.entries.sortedBy{it.key}.joinToString("\n","", "\n"){(key,value)->key+"\t"+value.encode()}.toByteArray(Charsets.UTF_8)
                if(bytes.size>MAX_ENTRY)throw IOException("Game history backup exceeds size limit")
                zip.putNextEntry(ZipEntry(HISTORY_ENTRY));zip.write(bytes);zip.closeEntry();count++
            }
            root.walkTopDown().filter{it.isFile}.forEach{f->
                val name=f.relativeTo(root).invariantSeparatorsPath
                if(allowedFile(name)){
                    if(f.length()>entryLimit(name))throw IOException("Save file exceeds backup size limit: "+f.name)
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
                if(name!=HISTORY_ENTRY&&!allowedFile(name))throw IOException("Unexpected backup entry: "+entry.name.take(100))
                val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){val n=zip.read(buffer);if(n<0)break
                    total+=n
                    if(out.size()+n>entryLimit(name)||total>MAX_TOTAL)throw IOException("Backup size limit exceeded")
                    out.write(buffer,0,n)
                }
                if(name==HISTORY_ENTRY){
                    val records=linkedMapOf<String,GameHistory>()
                    for(line in out.toString("UTF-8").lineSequence().filter{it.isNotBlank()}){
                        val parts=line.split('\t')
                        if(parts.size!=2)throw IOException("Invalid history backup row")
                        val key=parts[0]
                        val record=GameHistory.decode(parts[1])?:throw IOException("Invalid history record")
                        if(GameHistory.key(key.substringBefore(':'),key.substringAfter(':',""))!=key)throw IOException("Invalid history identity")
                        if(records.put(key,record)!=null)throw IOException("Duplicate history identity")
                    }
                    if(GameHistoryStore(context).restoreMissing(records)>0)imported++ else skipped++
                    zip.closeEntry();continue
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
