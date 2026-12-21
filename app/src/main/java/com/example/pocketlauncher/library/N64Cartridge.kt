package com.example.pocketlauncher.library

import java.util.Locale

/** Nintendo 64 cartridge intake and canonical content identity.
 * Header magic determines byte order. Normalization modifies an in-memory buffer only. */
object N64Cartridge {
    val extensions=setOf("z64","v64","n64")
    const val HEADER_BYTES=64
    const val MIN_ROM_BYTES=4096
    const val MAX_ROM_BYTES=64*1024*1024
    enum class Order(val xorMask:Int){BIG_ENDIAN(0),BYTE_SWAPPED(1),WORD_SWAPPED(3)}
    data class Header(val order:Order,val title:String,val serial:String,val country:Char,val region:String,val revision:Int)

    fun order(bytes:ByteArray):Order? {
        if(bytes.size<4)return null
        var magic=0L
        for(i in 0..3)magic=(magic shl 8) or (bytes[i].toLong() and 255L)
        return when(magic){
            0x80371240L->Order.BIG_ENDIAN
            0x37804012L->Order.BYTE_SWAPPED
            0x40123780L->Order.WORD_SWAPPED
            else->null
        }
    }

    fun header(filename:String,bytes:ByteArray):Header? {
        if(filename.substringAfterLast('.',"").lowercase(Locale.ROOT) !in extensions||bytes.size<HEADER_BYTES)return null
        val order=order(bytes)?:return null
        fun u(i:Int)=bytes[i xor order.xorMask].toInt() and 255
        fun ascii(start:Int,end:Int)=(start until end).map{u(it)}.takeWhile{it!=0}
            .map{if(it in 32..126)it.toChar() else ' '}.joinToString("").trim()
        val country=u(0x3e).toChar()
        val region=when(country){
            'E'->"USA";'J'->"Japan";'P','X','Y'->"Europe";'D'->"Germany";'F'->"France"
            'I'->"Italy";'S'->"Spain";'U'->"Australia";'K'->"Korea";else->""
        }
        return Header(order,ascii(0x20,0x34),ascii(0x3b,0x3f),country,region,u(0x3f))
    }

    fun validSize(size:Long)=size in MIN_ROM_BYTES.toLong()..MAX_ROM_BYTES.toLong()&&size%4L==0L

    data class Identity(val header:Header,val sha1:String,val crc:String)
    /** Hash canonical bytes in bounded blocks; arbitrary short reads cannot split a word. */
    fun identity(filename:String,stream:java.io.InputStream,check:()->Unit={}):Identity? {
        val buffer=ByteArray(65536)
        val sha=java.security.MessageDigest.getInstance("SHA-1")
        val crc=java.util.zip.CRC32()
        var total=0L
        var header:Header?=null
        while(true){
            var n=0
            while(n<buffer.size){
                check()
                val count=stream.read(buffer,n,buffer.size-n)
                if(count<0)break
                if(count==0){val one=stream.read();if(one<0)break;buffer[n++]=one.toByte()}
                else n+=count
            }
            if(n==0)break
            if(total==0L){
                if(n<HEADER_BYTES)return null
                header=N64Cartridge.header(filename,buffer)?:return null
            }
            total+=n
            if(total>MAX_ROM_BYTES||n%4!=0)return null
            val mask=header!!.order.xorMask
            if(mask!=0)for(i in 0 until n){
                val other=i xor mask
                if(i<other){val tmp=buffer[i];buffer[i]=buffer[other];buffer[other]=tmp}
            }
            sha.update(buffer,0,n);crc.update(buffer,0,n)
            if(n<buffer.size)break
        }
        if(!validSize(total))return null
        return Identity(header?:return null,sha.digest().joinToString(""){"%02X".format(Locale.ROOT,it.toInt() and 255)},
            "%08X".format(Locale.ROOT,crc.value))
    }

    /** Call after a bounded read; use the canonical Z64 bytes for the hash and core input. */
    fun normalizeInPlace(bytes:ByteArray):Boolean {
        if(!validSize(bytes.size.toLong()))return false
        val order=order(bytes)?:return false
        val mask=order.xorMask
        if(mask==0)return true
        for(i in bytes.indices){
            val other=i xor mask
            if(i<other){
                val temp=bytes[i];bytes[i]=bytes[other];bytes[other]=temp
            }
        }
        return true
    }
}
