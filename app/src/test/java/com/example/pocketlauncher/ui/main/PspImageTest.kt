package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.library.PspImage
import com.example.pocketlauncher.engine.CoreSpec
import com.example.pocketlauncher.quick.ResumeIndex
import org.junit.Assert.*
import org.junit.Test
import java.util.zip.Deflater

class PspImageTest {
    private fun put(b:ByteArray,offset:Int,value:Long,n:Int=4){
        for(i in 0 until n)b[offset+i]=(value ushr (8*i)).toByte()
    }
    private fun iso():ByteArray=ByteArray(20*2048).apply{
        val p=16*2048
        this[p]=1;"CD001".toByteArray().copyInto(this,p+1);this[p+6]=1
        put(this,p+158,18);put(this,p+166,2048)
        val d=18*2048
        this[d]=42;this[d+25]=2;this[d+32]=8
        "PSP_GAME".toByteArray().copyInto(this,d+33)
    }
    private fun reader(b:ByteArray):(Long,Int)->ByteArray? = {offset,count->
        if(offset<0||count<0||offset>b.size.toLong()-count)null
        else b.copyOfRange(offset.toInt(),offset.toInt()+count)
    }
    private fun cso(iso:ByteArray,compress:Boolean):ByteArray{
        val count=iso.size/2048
        val blocks=(0 until count).map{i->
            val sector=iso.copyOfRange(i*2048,(i+1)*2048)
            if(!compress)return@map sector
            val d=Deflater(9,true)
            try {
                d.setInput(sector);d.finish()
                val buf=ByteArray(4096);val n=d.deflate(buf);buf.copyOf(n)
            }finally{d.end()}
        }
        val data=ByteArray(24+(count+1)*4+blocks.sumOf{it.size})
        "CISO".toByteArray().copyInto(data)
        put(data,4,24);put(data,8,iso.size.toLong(),8);put(data,16,2048);data[20]=1
        var pos=24+(count+1)*4
        blocks.forEachIndexed{i,b->
            put(data,24+i*4,pos.toLong() or (if(compress)0L else 0x80000000L))
            b.copyInto(data,pos);pos+=b.size
        }
        put(data,24+count*4,pos.toLong())
        return data
    }
    @Test fun identifiesPspOnlyFromVerifiedRoot(){
        val image=iso()
        assertTrue(PspImage.isPsp("iso",image.size.toLong(),reader(image)))
        val other=image.copyOf().apply{this[18*2048+33]='X'.code.toByte()}
        assertFalse(PspImage.isPsp("iso",other.size.toLong(),reader(other)))
        assertNotEquals(PspImage.identity(image.size.toLong(),reader(image)),PspImage.identity(other.size.toLong(),reader(other)))
        assertFalse(PspImage.isPsp("pbp",image.size.toLong(),reader(image)))
    }
    @Test fun detectsRawAndDeflatedCisoAndRejectsCorruption(){
        for(compressed in listOf(false,true)){
            val image=cso(iso(),compressed)
            assertTrue(PspImage.isPsp("cso",image.size.toLong(),reader(image)))
            image[20]=2
            assertFalse(PspImage.isPsp("cso",image.size.toLong(),reader(image)))
        }
    }
    @Test fun extractsMetadataFromIsoAndCompressedCso(){
        val image=iso().copyOf(24*2048)
        val root=18*2048
        put(image,root+2,19);put(image,root+10,2048)
        val dir=19*2048
        image[dir]=44;put(image,dir+2,20);put(image,dir+10,128);image[dir+32]=9
        "PARAM.SFO".toByteArray().copyInto(image,dir+33)
        val sfo=ByteArray(128)
        sfo[1]='P'.code.toByte();sfo[2]='S'.code.toByte();sfo[3]='F'.code.toByte()
        put(sfo,8,52);put(sfo,12,72);put(sfo,16,2)
        put(sfo,20,0,2);put(sfo,24,10);put(sfo,32,0)
        put(sfo,36,6,2);put(sfo,40,10);put(sfo,48,16)
        "TITLE".toByteArray().copyInto(sfo,52)
        "DISC_ID".toByteArray().copyInto(sfo,58)
        "Test Game".toByteArray().copyInto(sfo,72)
        "ULUS10439".toByteArray().copyInto(sfo,88)
        sfo.copyInto(image,20*2048)
        for((extension,content) in listOf("iso" to image,"cso" to cso(image,true))){
            val m=PspImage.metadata(extension,content.size.toLong(),reader(content))
            assertEquals("Test Game",m.title)
            assertEquals("ULUS10439",m.discId)
            assertEquals("USA",m.region)
        }
        put(sfo,8,9999)
        assertTrue(PspImage.parseSfo(sfo).isEmpty())
    }
    @Test fun pspResumeUsesItsOwnNamespace(){
        assertEquals(CoreSpec.PPSSPP.stateNamespace+"/"+"a".repeat(40),ResumeIndex.key(CoreSpec.PPSSPP,"a".repeat(40)))
    }
}
