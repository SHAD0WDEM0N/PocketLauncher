package com.example.pocketlauncher.engine

import android.util.AtomicFile
import com.example.pocketlauncher.quick.ResumeIndex
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date

/** State files are specific to ROM content and the pinned emulator build. */
class StateStore(root:File,private val hash:String,private val core:CoreSpec=CoreSpec.MGBA){
    constructor(root:File,rom:ByteArray,core:CoreSpec=CoreSpec.MGBA):this(root,MessageDigest.getInstance("SHA-1").digest(rom).joinToString(""){"%02x".format(it.toInt() and 255)},core)
    init{require(hash.matches(Regex("[0-9a-f]{40}")))}
    private val dir=File(root,core.stateNamespace+"/"+hash).apply{mkdirs()}
    fun matchesContent(expected:String)=hash.equals(expected,true)
    private fun file(slot:Int):AtomicFile{
        return AtomicFile(File(dir,ResumeIndex.fileName(slot)))
    }
    private val psp get()=core==CoreSpec.PPSSPP
    private fun effective(f:AtomicFile)=File(f.baseFile.path+".bak").takeIf{it.isFile}?:f.baseFile
    fun label(slot:Int):String{
        val f=effective(file(slot))
        if(!f.isFile)return "Empty"
        if(psp&&!PspStateEnvelope.validHeader(f,hash))return "Invalid state"
        return DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(f.lastModified()))
    }
    /** States too large to pass through Java are compressed and written by the native host. */
    private val nativeFile get()=core==CoreSpec.DOLPHIN||core==CoreSpec.MELONDS||core==CoreSpec.YABASANSHIRO
    fun save(slot:Int){
        if(nativeFile){saveNativeFile(slot);return}
        val bytes=try{PocketEngine.nativeSaveState()}catch(_:OutOfMemoryError){throw IOException("Not enough memory for state")}
            ?:throw IOException("Core could not serialize this game")
        val limit=if(psp)PspStateEnvelope.MAX_PAYLOAD_BYTES.toLong() else ResumeIndex.maxFileBytes(core)
        if(bytes.size.toLong() !in 1..limit)throw IOException("State is empty or too large")
        val f=file(slot);val stream=f.startWrite()
        try{
            if(psp)PspStateEnvelope.write(stream,hash,bytes) else stream.write(bytes)
            f.finishWrite(stream)
        }catch(e:Exception){f.failWrite(stream);throw e}catch(e:OutOfMemoryError){f.failWrite(stream);throw IOException("Not enough memory for state",e)}
    }
    /** Written natively beside the slot, then renamed so a failed save keeps the old one. */
    private fun saveNativeFile(slot:Int){
        val target=File(dir,ResumeIndex.fileName(slot));val temp=File(target.path+".tmp")
        temp.delete()
        try{
            if(!PocketEngine.nativeSaveStateFile(temp.absolutePath))throw IOException("Could not save state; check free storage")
            if(temp.length() !in 1..ResumeIndex.maxFileBytes(core))throw IOException("State is empty or too large")
            if(!temp.renameTo(target))throw IOException("Could not keep the saved state")
        }finally{temp.delete()}
    }
    fun load(slot:Int){
        val f=file(slot)
        val effective=effective(f)
        if(!effective.isFile)throw IOException("Slot is empty")
        val length=effective.length()
        if(length !in 1..ResumeIndex.maxFileBytes(core))throw IOException("State is empty or too large")
        if(nativeFile){
            when(PocketEngine.nativeLoadStateFile(effective.absolutePath)){
                0->return
                1->throw IOException("State file is damaged or unreadable")
                else->throw IOException("Core rejected state")
            }
        }
        try{
            val bytes=if(psp)f.openRead().use{PspStateEnvelope.read(it,hash,length)} else f.readFully()
            val limit=if(psp)PspStateEnvelope.MAX_PAYLOAD_BYTES else ResumeIndex.maxFileBytes(core).toInt()
            if(bytes.size !in 1..limit||!PocketEngine.nativeLoadState(bytes))throw IOException("Core rejected state")
        }catch(e:OutOfMemoryError){throw IOException("Not enough memory to load state",e)}
    }
    fun delete(slot:Int){file(slot).delete()}
}
