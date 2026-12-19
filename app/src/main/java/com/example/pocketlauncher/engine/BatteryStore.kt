package com.example.pocketlauncher.engine

import android.util.AtomicFile
import java.io.File
import java.security.MessageDigest
import java.io.IOException

/** Private, ROM-content-keyed battery RAM and RTC. Never writes into the ROM folder. */
class BatteryStore(root:File,private val hash:String){
    constructor(root:File,rom:ByteArray):this(root,MessageDigest.getInstance("SHA-1").digest(rom).joinToString(""){"%02x".format(it.toInt() and 255)})
    init{require(hash.matches(Regex("[0-9a-f]{40}")))}
    private val dir=File(root,hash).apply{mkdirs()}
    private val last=mutableMapOf<Int,ByteArray>()
    private val protected=mutableSetOf<Int>()
    private fun file(id:Int)=AtomicFile(File(dir,if(id==0)"battery.sav" else "clock.rtc"))
    fun restore(){
        for(id in 0..1){
            val f=file(id)
            if(!f.baseFile.exists()&&!File(f.baseFile.path+".bak").exists())continue
            try{
                val bytes=f.readFully()
                if(!PocketEngine.nativeRestoreMemory(id,bytes))throw IOException("Save size incompatible")
                last[id]=bytes
            }catch(e:Exception){
                protected.add(id)
                android.util.Log.e("PocketLibretro","Existing save protected: "+e.message)
            }
        }
    }
    fun flush(){
        for(id in 0..1){
            if(id in protected)continue
            val bytes=PocketEngine.nativeReadMemory(id)?:continue
            if(last[id]?.contentEquals(bytes)==true)continue
            val f=file(id);val stream=f.startWrite()
            try{stream.write(bytes);f.finishWrite(stream);last[id]=bytes}
            catch(e:Exception){f.failWrite(stream);throw e}
        }
    }
}
