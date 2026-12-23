package com.example.pocketlauncher.library

import java.security.MessageDigest
import java.util.Locale

/** GameCube disc detection from the image header only. Wii discs are deliberately not accepted. */
object GameCubeImage {
    /** .iso is shared with PSP, so the header decides which console an image belongs to. */
    val extensions=setOf("iso","gcm","rvz","wia","ciso")
    const val HEADER_BYTES=0x8440
    const val MAX_BYTES=2L*1024*1024*1024
    data class Disc(val gameId:String,val title:String,val region:String,val discNumber:Int)

    private fun magic(bytes:ByteArray,at:Int,vararg value:Int)=
        bytes.size>=at+value.size&&value.indices.all{bytes[at+it]==value[it].toByte()}

    /** Offset of the 0x440 byte disc header inside each container, or null if unsupported. */
    private fun headerOffset(extension:String,header:ByteArray):Int?=when(extension){
        "iso","gcm"->0
        // WIA/RVZ keep a copy of the first 128 disc bytes; disc type 1 is GameCube.
        "rvz","wia"->if((magic(header,0,0x52,0x56,0x5A,1)||magic(header,0,0x57,0x49,0x41,1))&&magic(header,0x48,0,0,0,1))0x58 else null
        // GameCube CISO stores a block map in the first 32 KiB; block 0 starts after it.
        "ciso"->if(magic(header,0,0x43,0x49,0x53,0x4F)&&header.size>8&&header[8]==1.toByte())0x8000 else null
        else->null
    }

    fun parse(extension:String,header:ByteArray):Disc?{
        val at=headerOffset(extension.lowercase(Locale.ROOT),header)?:return null
        if(header.size<at+0x60||!magic(header,at+0x1C,0xC2,0x33,0x9F,0x3D))return null
        val id=String(header,at,6,Charsets.US_ASCII)
        if(!id.all{it in 'A'..'Z'||it in '0'..'9'})return null
        val title=String(header,at+0x20,0x40,Charsets.US_ASCII).substringBefore('\u0000').filter{it.code in 32..126}.trim()
        val region=when(id[3]){'E'->"USA";'P'->"Europe";'J'->"Japan";else->""}
        return Disc(id,title,region,(header[at+6].toInt() and 255)+1)
    }

    /** Sampled identity: size and leading bytes, so renaming a disc keeps its history. */
    fun identity(size:Long,header:ByteArray):String{
        val digest=MessageDigest.getInstance("SHA-1")
        digest.update("gamecube\u0000$size\u0000".toByteArray())
        digest.update(header,0,minOf(header.size,HEADER_BYTES))
        return digest.digest().joinToString(""){"%02X".format(Locale.ROOT,it.toInt() and 255)}
    }
}
