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
    private fun blocks(extension:String,length:Long,read:(Long,Int)->ByteArray?):((Long)->ByteArray?)?{
        if(extension !in extensions||length !in 24L..MAX_BYTES||extension=="iso"&&length<SECTOR*18L)return null
        return if(extension=="iso"){
            {i->if(i<0||i>(length-SECTOR)/SECTOR)null else read(i*SECTOR,SECTOR)}
        }else{
            val h=read(0,24)?:return null
            if(h.size!=24||text(h,0,4)!="CISO"||u8(h,20)!=1||le(h,16,4)!=SECTOR.toLong())return null
            val header=le(h,4,4);val total=le(h,8,8);val shift=u8(h,21)
            if(header !in 24L..4096L||total !in (SECTOR*18L)..MAX_BYTES||shift>15)return null
            val count=(total+SECTOR-1)/SECTOR
            if(header+(count+1)*4>length)return null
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
    }
    private data class Entry(val extent:Long,val size:Long,val directory:Boolean)
    private fun find(block:(Long)->ByteArray?,dir:Entry,name:String):Entry?{
        if(dir.extent<17||dir.size !in 1L..65536L)return null
        for(i in 0 until (dir.size+SECTOR-1)/SECTOR){
            val sector=block(dir.extent+i)?:return null
            if(sector.size!=SECTOR)return null
            var offset=0
            while(offset<SECTOR){
                val n=u8(sector,offset);if(n==0)break
                if(n<34||offset+n>SECTOR)return null
                val nameLength=u8(sector,offset+32)
                if(nameLength<=n-33&&text(sector,offset+33,nameLength).substringBefore(';').equals(name,true))
                    return Entry(le(sector,offset+2,4),le(sector,offset+10,4),(u8(sector,offset+25) and 2)!=0)
                offset+=n
            }
        }
        return null
    }
    private fun gameDirectory(block:(Long)->ByteArray?):Entry?{
        val pvd=block(16)?:return null
        if(pvd.size!=SECTOR||u8(pvd,0)!=1||text(pvd,1,5)!="CD001"||u8(pvd,6)!=1)return null
        return find(block,Entry(le(pvd,158,4),le(pvd,166,4),true),"PSP_GAME")?.takeIf{it.directory}
    }
    fun isPsp(extension:String,length:Long,read:(Long,Int)->ByteArray?):Boolean{
        val block=blocks(extension,length,read)?:return false
        return gameDirectory(block)!=null
    }
    data class Metadata(val title:String="",val discId:String="",val icon:ByteArray?=null){
        val region get()=when(discId.take(4)){
            "ULUS","UCUS"->"USA"
            "ULES","UCES"->"Europe"
            "ULJM","ULJS","UCJS","UCJM"->"Japan"
            "ULKS","UCKS"->"Korea"
            else->""
        }
    }
    private fun bytes(block:(Long)->ByteArray?,entry:Entry?,limit:Int):ByteArray?{
        if(entry==null||entry.directory||entry.extent<17||entry.size !in 1L..limit.toLong())return null
        val out=ByteArray(entry.size.toInt())
        var pos=0
        while(pos<out.size){
            val sector=block(entry.extent+pos/SECTOR)?:return null
            val n=minOf(SECTOR,out.size-pos)
            if(sector.size<n)return null
            sector.copyInto(out,pos,0,n);pos+=n
        }
        return out
    }
    /** Read only bounded fields from the game's own PARAM.SFO. No full ISO copy or hash. */
    fun parseSfo(sfo:ByteArray):Map<String,String>{
        if(sfo.size<20||u8(sfo,0)!=0||text(sfo,1,3)!="PSF")return emptyMap()
        val key=le(sfo,8,4);val data=le(sfo,12,4);val count=le(sfo,16,4)
        if(count !in 1L..512L||key<20+count*16||data<key||data>sfo.size)return emptyMap()
        val result=mutableMapOf<String,String>()
        for(i in 0 until count.toInt()){
            val e=20+i*16
            val kp=key+le(sfo,e,2)
            val len=le(sfo,e+4,4)
            val vp=data+le(sfo,e+12,4)
            if(kp !in key until data||len !in 1L..4096L||vp<data||vp+len>sfo.size)continue
            var end=kp.toInt()
            while(end<data&&sfo[end]!=0.toByte())end++
            if(end==data.toInt())continue
            val name=String(sfo,kp.toInt(),end-kp.toInt(),Charsets.US_ASCII)
            if(name !in setOf("TITLE","DISC_ID"))continue
            val value=String(sfo,vp.toInt(),len.toInt(),Charsets.UTF_8).substringBefore('\u0000').trim()
            if(value.isNotBlank()&&value.none{it.isISOControl()})result[name]=value
        }
        return result
    }
    fun metadata(extension:String,length:Long,read:(Long,Int)->ByteArray?):Metadata{
        val block=blocks(extension,length,read)?:return Metadata()
        val dir=gameDirectory(block)?:return Metadata()
        val values=bytes(block,find(block,dir,"PARAM.SFO"),65536)?.let(::parseSfo).orEmpty()
        val id=values["DISC_ID"].orEmpty().replace("-","").uppercase(Locale.ROOT).takeIf{it.matches(Regex("[A-Z]{4}[0-9]{5}"))}.orEmpty()
        val icon=bytes(block,find(block,dir,"ICON0.PNG"),1024*1024)
        return Metadata(values["TITLE"].orEmpty().take(160),id,icon)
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
