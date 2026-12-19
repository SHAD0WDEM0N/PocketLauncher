package com.example.pocketlauncher.engine

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale

object PsxBios {
    private val supported=linkedMapOf(
        "8dd7d5296a650fac7319bce665a6a53c" to "scph5500.bin",
        "490f666e1afb15b7362b406ed1cea246" to "scph5501.bin",
        "32736f17079d0b2b7024407c39bd3050" to "scph5502.bin",
        "924e392ed05558ffdb115408c263dccf1" to "scph1001.bin")
    fun directory(context:Context)=File(context.filesDir,"libretro/system/psx").apply{mkdirs()}
    fun installed(context:Context)=supported.values.filter{File(directory(context),it).isFile}
    fun import(context:Context,uri:Uri):String{
        val stream=context.contentResolver.openInputStream(uri)?:throw IOException("Cannot open BIOS")
        val bytes=stream.use{val data=ByteArray(512*1024);var n=0
            while(n<data.size){val read=it.read(data,n,data.size-n);if(read<0)break;if(read==0)continue;n+=read}
            if(n!=data.size||it.read()!=-1)throw IOException("BIOS must be exactly 512 KiB")
            data
        }
        val hash=MessageDigest.getInstance("MD5").digest(bytes).joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
        val name=supported[hash]?:throw IOException("Unrecognized BIOS checksum. Use a verified SCPH-5500, 5501, 5502 or 1001 dump.")
        val f=AtomicFile(File(directory(context),name));val output=f.startWrite()
        try{output.write(bytes);f.finishWrite(output)}catch(e:Exception){f.failWrite(output);throw e}
        return name
    }
}
