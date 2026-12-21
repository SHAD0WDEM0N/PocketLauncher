package com.example.pocketlauncher.engine

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale

/** No firmware is bundled. Accept one known retail Dreamcast ROM dump for initial testing. */
object DreamcastBios {
    private const val SIZE=2*1024*1024
    private const val MD5="e10c53c2f8b90bab96ead2d368858623"
    private const val NAME="dc_boot.bin"
    fun system(context:Context)=File(context.filesDir,"libretro/system/flycast").apply{mkdirs()}
    fun saves(context:Context)=File(system(context),"dc").apply{mkdirs()}
    private fun valid(bytes:ByteArray)=bytes.size==SIZE&&MessageDigest.getInstance("MD5").digest(bytes)
        .joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}==MD5
    fun installed(context:Context):List<String>{
        val file=File(saves(context),NAME)
        return if(file.isFile&&file.length()==SIZE.toLong())listOf(NAME) else emptyList()
    }
    fun requireInstalled(context:Context) {
        val file=File(saves(context),NAME)
        if(!file.isFile||file.length()!=SIZE.toLong()||!valid(file.readBytes()))
            throw IOException("Import your verified Dreamcast BIOS in Settings > BIOS > Dreamcast")
    }
    fun import(context:Context,uri:Uri):String{
        val stream=context.contentResolver.openInputStream(uri)?:throw IOException("Cannot open BIOS")
        val bytes=stream.use{input->
            val data=ByteArray(SIZE);var n=0
            while(n<SIZE){val read=input.read(data,n,SIZE-n);if(read<0)break;if(read==0)continue;n+=read}
            if(n!=SIZE||input.read()!=-1)throw IOException("Dreamcast BIOS must be exactly 2 MiB")
            data
        }
        if(!valid(bytes))throw IOException("Unrecognized Dreamcast BIOS checksum; expected verified retail dc_boot.bin")
        val file=AtomicFile(File(saves(context),NAME));val output=file.startWrite()
        try{output.write(bytes);file.finishWrite(output)}catch(e:Exception){file.failWrite(output);throw e}
        return NAME
    }
}
