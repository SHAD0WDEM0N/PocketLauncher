package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.engine.*
import org.junit.Assert.*
import org.junit.Test

class VideoGeometryTest{
    @Test fun gbaScaling(){
        assertEquals(VideoSize(1620f,1080f),VideoGeometry.size(1920,1080,240,160,1))
        assertEquals(VideoSize(1920f,1080f),VideoGeometry.size(1920,1080,240,160,0))
        assertEquals(VideoSize(1920f,1280f),VideoGeometry.size(1920,1080,240,160,2))
        assertEquals(VideoSize(1440f,960f),VideoGeometry.size(1920,1080,240,160,3))
    }
    @Test fun stretchAlwaysUsesActualDrawable(){
        val displays=listOf(960 to 640,1440 to 960,1620 to 1080,1280 to 960,1920 to 1080,2400 to 1080)
        val frames=listOf(320 to 240,512 to 224,480 to 272,240 to 160,160 to 144)
        for((w,h) in displays)for((fw,fh) in frames)for(aspect in listOf(0f,4f/3f,16f/9f,Float.NaN)){
            assertEquals(VideoSize(w.toFloat(),h.toFloat()),VideoGeometry.size(w,h,fw,fh,0,aspect))
        }
        assertEquals(VideoSize(1280f,960f),VideoGeometry.size(1440,960,320,240,1,4f/3f))
    }
    @Test fun gbScaling(){
        assertEquals(VideoSize(1200f,1080f),VideoGeometry.size(1920,1080,160,144,1))
        assertEquals(VideoSize(1120f,1008f),VideoGeometry.size(1920,1080,160,144,3))
    }
    @Test fun consolePixelAspect(){
        val fit=VideoGeometry.size(1920,1080,512,224,1,4f/3f)
        assertEquals(1440f,fit.width,.01f)
        assertEquals(1080f,fit.height,.01f)
        assertEquals(VideoSize(1536f,672f),VideoGeometry.size(1920,1080,512,224,3,4f/3f))
    }
    @Test fun rgbaPacking(){
        assertEquals(0xff0000ff.toInt(),VideoGeometry.rgbaWord(0xffff0000.toInt()))
        assertEquals(0xffff0000.toInt(),VideoGeometry.rgbaWord(0xff0000ff.toInt()))
        assertEquals(0xff563412.toInt(),VideoGeometry.rgbaWord(0xff123456.toInt()))
    }
    @Test fun frameBounds(){
        assertTrue(VideoGeometry.validFrame(intArrayOf(1,1,-1)))
        assertFalse(VideoGeometry.validFrame(intArrayOf(0,1,-1)))
        assertFalse(VideoGeometry.validFrame(intArrayOf(2,2,-1)))
        assertFalse(VideoGeometry.validFrame(intArrayOf(Int.MAX_VALUE,Int.MAX_VALUE,-1)))
    }
    @Test fun stableEffectIds(){
        assertEquals(1,VideoEffects.labels.indexOf("LCD grid"))
        assertEquals(2,VideoEffects.labels.indexOf("Scanlines"))
        assertEquals(3,VideoEffects.labels.indexOf("DMG green"))
        assertEquals(6,VideoEffects.labels.indexOf("CRT curvature"))
        assertEquals(1,VideoOptions().scale)
        assertEquals(100,VideoOptions().intensity)
    }
}
