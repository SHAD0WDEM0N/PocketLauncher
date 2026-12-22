package com.example.pocketlauncher.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * Cartridge chip firmware for bsnes-mercury, which runs these chips from the user's own dumps.
 * No firmware is bundled. Files are recognised by name and exact size; contents are not verified.
 */
object SnesFirmware {
    /** One file the core asks for, or one half of a combined dump. */
    data class Part(val name:String,val offset:Int,val size:Int)
    private class Chip(val label:String,val id:String,val program:Int,val data:Int)
    private val chips=listOf(
        Chip("DSP-1","dsp1b",0x1800,0x800),Chip("DSP-2","dsp2",0x1800,0x800),
        Chip("DSP-3","dsp3",0x1800,0x800),Chip("DSP-4","dsp4",0x1800,0x800),
        Chip("ST010","st010",0xc000,0x1000),Chip("ST011","st011",0xc000,0x1000),
        Chip("ST018","st018",0x20000,0x8000))
    private const val CX4="cx4.data.rom"
    private const val CX4_SIZE=0xc00
    private const val LARGEST=0x28000

    fun parts(fileName:String,size:Int):List<Part>? {
        val name=fileName.trim().lowercase(Locale.ROOT)
        if((name=="cx4.rom"||name==CX4)&&size==CX4_SIZE)return listOf(Part(CX4,0,CX4_SIZE))
        for(chip in chips){
            val program=Part(chip.id+".program.rom",0,chip.program)
            val data=Part(chip.id+".data.rom",0,chip.data)
            if(name==chip.id+".rom"&&size==chip.program+chip.data)return listOf(program,data.copy(offset=chip.program))
            if(name==program.name&&size==program.size)return listOf(program)
            if(name==data.name&&size==data.size)return listOf(data)
        }
        return null
    }

    fun directory(context:Context)=File(context.filesDir,"libretro/system").apply{mkdirs()}

    fun installed(context:Context):List<String>{
        val root=directory(context)
        val found=chips.filter{File(root,it.id+".program.rom").isFile&&File(root,it.id+".data.rom").isFile}.map{it.label}
        return if(File(root,CX4).isFile)found+"Cx4" else found
    }

    fun import(context:Context,uri:Uri):String{
        val fileName=context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)
            ?.use{if(it.moveToFirst())it.getString(0) else null}?:throw IOException("Cannot read the file name")
        val bytes=(context.contentResolver.openInputStream(uri)?:throw IOException("Cannot open firmware")).use{input->
            val buffer=ByteArray(LARGEST+1);var count=0
            while(count<buffer.size){val read=input.read(buffer,count,buffer.size-count);if(read<0)break;count+=read}
            buffer.copyOf(count)
        }
        val parts=parts(fileName,bytes.size)
            ?:throw IOException("$fileName is not a recognised SNES firmware name and size")
        for(part in parts){
            val file=AtomicFile(File(directory(context),part.name));val output=file.startWrite()
            try{output.write(bytes,part.offset,part.size);file.finishWrite(output)}
            catch(e:Exception){file.failWrite(output);throw e}
        }
        return fileName
    }
}
