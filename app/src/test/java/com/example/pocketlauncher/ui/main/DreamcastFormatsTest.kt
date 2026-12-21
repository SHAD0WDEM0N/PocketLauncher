package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.library.DreamcastFormats
import com.example.pocketlauncher.engine.CoreSpec
import com.example.pocketlauncher.quick.ResumeIndex
import org.junit.Assert.*
import org.junit.Test

class DreamcastFormatsTest {
    @Test fun distinguishesDreamcastFromPlayStationChd() {
        assertTrue(DreamcastFormats.isEntry(null,"random/Game.gdi"))
        assertTrue(DreamcastFormats.isEntry("DC","Game.chd"))
        assertTrue(DreamcastFormats.isEntry(null,"Sega - Dreamcast/Game.chd"))
        assertFalse(DreamcastFormats.isEntry(null,"PS1/Game.chd"))
        assertFalse(DreamcastFormats.isEntry(null,"Game.chd"))
        assertFalse(DreamcastFormats.isEntry("PS1","Dreamcast/Game.chd"))
        assertFalse(DreamcastFormats.isEntry("DC","track01.bin"))
        assertFalse(DreamcastFormats.isEntry("DC","track02.raw"))
    }
    @Test fun cdiIsDreamcastOnly() {
        assertTrue("cdi" in DreamcastFormats.extensions)
        assertTrue(DreamcastFormats.isEntry(null,"random/Game.CDI"))
        assertTrue(DreamcastFormats.isEntry("DC","Game.cdi"))
        assertFalse(DreamcastFormats.isEntry("PS1","Dreamcast/Game.cdi"))
        assertFalse(DreamcastFormats.isEntry("PSP","Game.cdi"))
        assertFalse("cdi" in com.example.pocketlauncher.library.DiscLayout.entryExtensions)
    }
    @Test fun stateCapIsolatedFromOtherCores() {
        assertEquals(64L*1024*1024,ResumeIndex.maxFileBytes(CoreSpec.FLYCAST))
        assertEquals(16L*1024*1024,ResumeIndex.maxFileBytes(CoreSpec.PCSX))
    }
}
