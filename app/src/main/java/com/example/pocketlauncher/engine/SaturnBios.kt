package com.example.pocketlauncher.engine

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.IOException

/** No firmware is bundled. The core needs the user's own 512 KiB Saturn BIOS dump. */
object SaturnBios {
    private const val SIZE=512*1024
    private const val NAME="saturn_bios.bin"
    fun system(context:Context)=File(context.filesDir,"libretro/system/saturn").apply{mkdirs()}
    /** The core writes backup memory to a yabasanshiro folder inside this one. */
    fun saves(context:Context)=File(context.filesDir,"libretro/saves/${CoreSpec.YABASANSHIRO.stateNamespace}").apply{File(this,"yabasanshiro").mkdirs()}
    fun installed(context:Context):List<String>{
        val file=File(system(context),NAME)
        return if(file.isFile&&file.length()==SIZE.toLong())listOf(NAME) else emptyList()
    }
    fun requireInstalled(context:Context){
        if(installed(context).isEmpty())throw IOException("Import your Saturn BIOS in Settings > BIOS > Saturn")
    }
    fun import(context:Context,uri:Uri):String{
        val stream=context.contentResolver.openInputStream(uri)?:throw IOException("Cannot open BIOS")
        val bytes=stream.use{input->
            val data=ByteArray(SIZE);var n=0
            while(n<SIZE){val read=input.read(data,n,SIZE-n);if(read<0)break;if(read==0)continue;n+=read}
            if(n!=SIZE||input.read()!=-1)throw IOException("A Saturn BIOS is exactly 512 KiB (for example sega_101.bin or mpr-17933.bin)")
            data
        }
        if(bytes.all{it==bytes[0]})throw IOException("That file is blank, not a BIOS dump")
        val file=AtomicFile(File(system(context),NAME));val output=file.startWrite()
        try{output.write(bytes);file.finishWrite(output)}catch(e:Exception){file.failWrite(output);throw e}
        return NAME
    }
}
