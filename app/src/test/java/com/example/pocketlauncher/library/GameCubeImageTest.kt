package com.example.pocketlauncher.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameCubeImageTest {
    private fun disc(at:Int,size:Int=at+0x440):ByteArray{
        val bytes=ByteArray(size)
        "GZLP01".toByteArray().copyInto(bytes,at)
        byteArrayOf(0xC2.toByte(),0x33,0x9F.toByte(),0x3D).copyInto(bytes,at+0x1C)
        "Test Game".toByteArray().copyInto(bytes,at+0x20)
        return bytes
    }
    @Test fun readsPlainImages(){
        val info=GameCubeImage.parse("iso",disc(0))!!
        assertEquals("GZLP01",info.gameId)
        assertEquals("Test Game",info.title)
        assertEquals("Europe",info.region)
    }
    @Test fun readsContainers(){
        val rvz=disc(0x58,0x200)
        byteArrayOf(0x52,0x56,0x5A,1).copyInto(rvz)
        rvz[0x4B]=1
        assertEquals("GZLP01",GameCubeImage.parse("rvz",rvz)!!.gameId)
        val ciso=disc(0x8000)
        "CISO".toByteArray().copyInto(ciso)
        ciso[8]=1
        assertEquals("GZLP01",GameCubeImage.parse("ciso",ciso)!!.gameId)
    }
    @Test fun rejectsOtherDiscs(){
        assertNull(GameCubeImage.parse("iso",ByteArray(0x440)))
        val wii=disc(0x58,0x200)
        byteArrayOf(0x52,0x56,0x5A,1).copyInto(wii)
        wii[0x4B]=2
        assertNull(GameCubeImage.parse("rvz",wii))
        assertNull(GameCubeImage.parse("cso",disc(0)))
    }
    @Test fun identityDependsOnSizeAndContent(){
        val bytes=disc(0)
        assertNotEquals(GameCubeImage.identity(100,bytes),GameCubeImage.identity(101,bytes))
    }
}
