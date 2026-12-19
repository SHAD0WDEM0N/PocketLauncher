package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.engine.OverlayOptions
import com.example.pocketlauncher.engine.PerformanceMeter
import com.example.pocketlauncher.engine.PerformanceSample
import org.junit.Assert.*
import org.junit.Test

class PerformanceOverlayTest{
    @Test fun normalAndFastSpeedUseCoreNativeRate(){
        val meter=PerformanceMeter(50.0)
        meter.reset(0,0,0)
        assertNull(meter.sample(500_000_000,25,25))
        val normal=meter.sample(1_000_000_000,50,50)!!
        assertEquals(50.0,normal.coreFps,.001)
        assertEquals(100.0,normal.speedPercent,.001)
        val fast=meter.sample(2_000_000_000,150,110)!!
        assertEquals(100.0,fast.coreFps,.001)
        assertEquals(60.0,fast.presentedFps,.001)
        assertEquals(200.0,fast.speedPercent,.001)
    }
    @Test fun slowCoreAndFractionalNativeRate(){
        val meter=PerformanceMeter(59.7275)
        meter.reset(0,0,0)
        val slow=meter.sample(2_000_000_000,60,45)!!
        assertEquals(30.0,slow.coreFps,.001)
        assertEquals(50.23,slow.speedPercent,.02)
        assertEquals(22.5,slow.presentedFps,.001)
    }
    @Test fun resetExcludesPausedTime(){
        val meter=PerformanceMeter(60.0)
        meter.reset(0,0,0)
        meter.sample(1_000_000_000,60,60)
        // Resume after a ten-second menu pause.
        meter.reset(11_000_000_000,60,60)
        assertNull(meter.sample(11_500_000_000,90,90))
        val sample=meter.sample(12_000_000_000,120,120)!!
        assertEquals(100.0,sample.speedPercent,.001)
    }
    @Test fun independentOverlayFieldsAndDefaults(){
        val sample=PerformanceSample(59.7,57.0,99.95)
        assertFalse(OverlayOptions().enabled)
        assertEquals("",OverlayOptions().text(sample,"debug"))
        assertEquals("59.7 FPS",OverlayOptions(fps=true).text(sample,"debug"))
        assertEquals("100% speed",OverlayOptions(speed=true).text(sample,"debug"))
        assertEquals("57.0 rendered/s",OverlayOptions(presented=true).text(sample,"debug"))
        assertEquals("debug",OverlayOptions(diagnostics=true).text(sample,"debug"))
        assertEquals("FPS —  •  Speed —",OverlayOptions(fps=true,speed=true).text(null,""))
        assertEquals(2,OverlayOptions(fps=true,speed=true).count)
    }
}
