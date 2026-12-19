package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.engine.*
import com.example.pocketlauncher.library.*
import com.example.pocketlauncher.ui.home.emptySystems
import org.junit.Assert.*
import org.junit.Test

class CoreRegistryTest {
    @Test fun routesPlatformsAndPreservesLegacyNamespaces(){
        assertEquals(CoreSpec.MGBA,CoreRegistry.forSystem("GBC"))
        assertEquals("mgba-26b7884",CoreRegistry.forSystem("GBA")?.stateNamespace)
        assertEquals(CoreSpec.FCEUMM,CoreRegistry.forSystem("nes"))
        assertEquals(CoreSpec.SNES9X,CoreRegistry.forSystem("SNES"))
        assertNull(CoreRegistry.forSystem("../../unsafe"))
        assertTrue(CoreSpec.FCEUMM.fileBacked)
        assertFalse(CoreSpec.SNES9X.fileBacked)
        assertEquals(5,emptySystems.size)
        assertEquals(5,CoreRegistry.systems.map{DisplayProfile.preferenceName(it)}.toSet().size)
        assertEquals(3,CoreSpec.entries.map{it.stateNamespace}.toSet().size)
    }
    @Test fun recognizeNesHeaderAndRejectBadMagic(){
        val bytes=ByteArray(16)
        bytes[0]=0x4e;bytes[1]=0x45;bytes[2]=0x53;bytes[3]=0x1a
        assertEquals("NES",RomIdentity.read("game.NES",bytes)?.system)
        bytes[3]=0
        assertNull(RomIdentity.read("game.nes",bytes))
    }
    @Test fun recognizeSnesHeadersAndExtensions(){
        val bytes=ByteArray(0x10240)
        "TEST GAME".toByteArray().copyInto(bytes,0x7fc0)
        bytes[0x7fd5]=0x20;bytes[0x7ffd]=0x80.toByte()
        assertEquals(RomHeader("SNES","TEST GAME"),RomIdentity.read("test.sfc",bytes))
        assertEquals("SNES",RomIdentity.read("test.SMC",bytes)?.system)
        assertNull(RomIdentity.read("test.smc",ByteArray(100)))
        assertNull(RomIdentity.read("test.bin",bytes))
    }
    @Test fun faceRemappingLeavesDirectionsAndOtherButtonsUnchanged(){
        val a=1 shl 8;val b=1;val x=1 shl 9;val y=1 shl 1;val left=1 shl 6;val l=1 shl 10
        assertEquals(a or left,ControllerProfile.remap(a or left,0))
        assertEquals(b or left,ControllerProfile.remap(a or left,1))
        assertEquals(y or l,ControllerProfile.remap(x or l,2))
        assertEquals(b or y or left,ControllerProfile.remap(a or x or left,3))
        assertEquals(a or b,ControllerProfile.remap(a or b,1))
    }
}
