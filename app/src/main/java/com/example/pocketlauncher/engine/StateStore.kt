package com.example.pocketlauncher.engine

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date

/** State files are specific to ROM content and the pinned emulator build. */
class StateStore(root:File,private val hash:String,core:CoreSpec=CoreSpec.MGBA){
    constructor(root:File,rom:ByteArray,core:CoreSpec=CoreSpec.MGBA):this(root,MessageDigest.getInstance("SHA-1").digest(rom).joinToString(""){"%02x".format(it.toInt() and 255)},core)
    init{require(hash.matches(Regex("[0-9a-f]{40}")))}
    private val dir=File(root,core.stateNamespace+"/"+hash).apply{mkdirs()}
    fun matchesContent(expected:String)=hash.equals(expected,true)
    private fun file(slot:Int):AtomicFile{
        require(slot in 1..10)
        return AtomicFile(File(dir,"slot-"+slot+".state"))
    }
    fun label(slot:Int):String{
        val f=file(slot).baseFile
        return if(f.isFile)DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(f.lastModified())) else "Empty"
    }
    fun save(slot:Int){
        val bytes=PocketEngine.nativeSaveState()?:throw IOException("Core could not serialize this game")
        val f=file(slot);val stream=f.startWrite()
        try{stream.write(bytes);f.finishWrite(stream)}catch(e:Exception){f.failWrite(stream);throw e}
    }
    fun load(slot:Int){
        val f=file(slot)
        val backup=File(f.baseFile.path+".bak")
        val effective=if(backup.isFile)backup else f.baseFile
        if(!effective.isFile)throw IOException("Slot is empty")
        if(effective.length() !in 1..com.example.pocketlauncher.quick.ResumeIndex.MAX_STATE_BYTES)throw IOException("State is empty or too large")
        val bytes=f.readFully()
        if(bytes.size !in 1..16*1024*1024||!PocketEngine.nativeLoadState(bytes))throw IOException("Core rejected state")
    }
    fun delete(slot:Int){file(slot).delete()}
}
