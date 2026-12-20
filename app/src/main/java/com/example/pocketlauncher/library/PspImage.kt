package com.example.pocketlauncher.library

import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.Inflater

/** Verify PSP_GAME in ISO9660 root, including CISO v1 compressed UMD images.
 * No file extension or folder name alone is trusted. CHD/PBP remain PS1-only in this phase.
 */
object PspImage {
    val extensions=setOf("iso","cso")
    const val MAX_BYTES=4L*1024*1024*1024
    private const val SECTOR=2048
    private fun u8(b:ByteArray,i:Int)=b[i].toInt() and 255
    private fun le(b:ByteArray,i:Int,n:Int):Long=(0 until n).fold(0L){v,k->v or (u8(b,i+k).toLong() shl (8*k))}
    private fun text(b:ByteArray,i:Int,n:Int)=String(b,i,n,Charsets.US_ASCII)
    fun isPsp(extension:String,length:Long,read:(Long,Int)->ByteArray?):Boolean{
        if(extension !in extensions||length !in 24L..MAX_BYTES||extension=="iso"&&length<SECTOR*18L)return false
        val block: (Long) -> ByteArray? = if(extension=="iso"){
            {i->read(i*SECTOR,SECTOR)}
        }else{
            val h=read(0,24)?:return false
            if(h.size!=24||text(h,0,4)!="CISO"||u8(h,20)!=1||le(h,16,4)!=SECTOR.toLong())return false
            val header=le(h,4,4);val total=le(h,8,8);val shift=u8(h,21)
            if(header !in 24L..4096L||total !in (SECTOR*18L)..MAX_BYTES||shift>15)return false
            val count=(total+SECTOR-1)/SECTOR
            if(header+(count+1)*4>length)return false
            fun data(i:Long):ByteArray?{
                if(i !in 0 until count)return null
                val ix=read(header+i*4,8)?:return null
                if(ix.size!=8)return null
                val first=le(ix,0,4);val next=le(ix,4,4)
                val start=(first and 0x7fffffffL) shl shift
                val end=(next and 0x7fffffffL) shl shift
                if(start<header+(count+1)*4||end>length||end<=start||end-start>65536)return null
                if((first and 0x80000000L)!=0L)return if(start+SECTOR<=end)read(start,SECTOR) else null
                val compressed=read(start,(end-start).toInt())?:return null
                val out=ByteArray(SECTOR)
                val inflater=Inflater(true)
                return try{
                    inflater.setInput(compressed)
                    var offset=0
                    while(offset<SECTOR){val n=inflater.inflate(out,offset,SECTOR-offset);if(n<=0)break;offset+=n}
                    if(offset==SECTOR)out else null
                }catch(_:java.util.zip.DataFormatException){null}
                finally{inflater.end()}
            }
            {i->data(i)}
        }
        val pvd=block(16)?:return false
        if(pvd.size!=SECTOR||u8(pvd,0)!=1||text(pvd,1,5)!="CD001"||u8(pvd,6)!=1)return false
        val rootExtent=le(pvd,158,4);val rootSize=le(pvd,166,4)
        if(rootExtent<17||rootSize !in 1L..65536L)return false
        val blocks=(rootSize+SECTOR-1)/SECTOR
        for(i in 0 until blocks){
            val sector=block(rootExtent+i)?:return false
            if(sector.size!=SECTOR)return false
            var offset=0
            while(offset<SECTOR){
                val n=u8(sector,offset);if(n==0)break
                if(n<34||offset+n>SECTOR)return false
                val nameLength=u8(sector,offset+32)
                if(nameLength<=n-33&&nameLength==8&&text(sector,offset+33,nameLength)=="PSP_GAME"&&(u8(sector,offset+25) and 2)!=0)return true
                offset+=n
            }
        }
        return false
    }
    /** Stable sampled identity (not a Redump hash); verified again after staging. */
    fun identity(length:Long,read:(Long,Int)->ByteArray?):String{
        if(length !in 1L..MAX_BYTES)throw IOException("Unsupported PSP image size")
        val digest=MessageDigest.getInstance("SHA-1")
        digest.update("pocket-psp-v1:$length:".toByteArray())
        val n=minOf(65536L,length).toInt()
        for(offset in listOf(0L,(length-n)/2,length-n).distinct()){
            val bytes=read(offset,n)?:throw IOException("Cannot read PSP image")
            if(bytes.size!=n)throw IOException("Truncated PSP image")
            digest.update(bytes)
        }
        return digest.digest().joinToString(""){"%02X".format(Locale.ROOT,it.toInt() and 255)}
    }
}
