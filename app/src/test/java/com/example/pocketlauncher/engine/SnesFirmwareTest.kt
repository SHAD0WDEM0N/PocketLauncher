package com.example.pocketlauncher.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SnesFirmwareTest {
    @Test fun combinedDumpIsSplit(){
        assertEquals(listOf(SnesFirmware.Part("dsp1b.program.rom",0,0x1800),SnesFirmware.Part("dsp1b.data.rom",0x1800,0x800)),
            SnesFirmware.parts("DSP1B.ROM",0x2000))
    }
    @Test fun singleFilesAndCx4(){
        assertEquals(listOf(SnesFirmware.Part("st010.data.rom",0,0x1000)),SnesFirmware.parts("st010.data.rom",0x1000))
        assertEquals(listOf(SnesFirmware.Part("cx4.data.rom",0,0xc00)),SnesFirmware.parts("cx4.rom",0xc00))
    }
    @Test fun wrongSizeOrNameIsRejected(){
        assertNull(SnesFirmware.parts("dsp1b.rom",0x1fff))
        assertNull(SnesFirmware.parts("../dsp1b.rom.zip",0x2000))
    }
}
