package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.engine.*
import com.example.pocketlauncher.library.*
import com.example.pocketlauncher.ui.home.emptySystems
import org.junit.Assert.*
import org.junit.Test

class CoreRegistryTest {
    @Test fun routesPlatformsAndIsolatesReplacementNamespaces(){
        assertEquals(CoreSpec.MGBA,CoreRegistry.forSystem("GBC"))
        assertEquals("mgba-26b7884",CoreRegistry.forSystem("GBA")?.stateNamespace)
        assertEquals(CoreSpec.FCEUMM,CoreRegistry.forSystem("nes"))
        assertEquals(CoreSpec.BSNES,CoreRegistry.forSystem("SNES"))
        assertNull(CoreRegistry.forSystem("../../unsafe"))
        assertTrue(CoreSpec.FCEUMM.fileBacked)
        assertFalse(CoreSpec.BSNES.fileBacked)
        assertEquals(18,emptySystems.size)
        assertEquals(CoreRegistry.systems,emptySystems.map{it.shortName})
        assertEquals(18,CoreRegistry.systems.map{DisplayProfile.preferenceName(it)}.toSet().size)
        assertEquals(15,CoreSpec.entries.map{it.stateNamespace}.toSet().size)
        assertEquals(CoreSpec.BLASTEM,CoreRegistry.forSystem("MD"))
        for(system in listOf("SMS","GG"))assertEquals(CoreSpec.GEARSYSTEM,CoreRegistry.forSystem(system))
        assertTrue(CoreSpec.BLASTEM.fileBacked)
        assertTrue(CoreSpec.GEARSYSTEM.fileBacked)
        assertEquals("bsnesmercury-79d7f9d-p1",CoreSpec.BSNES.stateNamespace)
        assertEquals("blastem-b910633",CoreSpec.BLASTEM.stateNamespace)
        assertEquals("gearsystem-6827473",CoreSpec.GEARSYSTEM.stateNamespace)
        for(core in listOf(CoreSpec.BSNES,CoreSpec.BLASTEM,CoreSpec.GEARSYSTEM))assertEquals(core.stateNamespace,CoreRegistry.batteryNamespace(core))
        for(core in listOf(CoreSpec.MGBA,CoreSpec.FCEUMM,CoreSpec.PCSX,CoreSpec.PPSSPP))assertNull(CoreRegistry.batteryNamespace(core))
        assertEquals(CoreSpec.PCSX,CoreRegistry.forSystem("ps1"))
        assertTrue(CoreSpec.PCSX.fileBacked)
        assertEquals(CoreSpec.PPSSPP,CoreRegistry.forSystem("PSP"))
        assertEquals(CoreSpec.FLYCAST,CoreRegistry.forSystem("DC"))
        assertNull(CoreRegistry.batteryNamespace(CoreSpec.FLYCAST))
        assertEquals(CoreSpec.MUPEN64,CoreRegistry.forSystem("N64"))
        assertEquals(CoreSpec.MUPEN64.stateNamespace,CoreRegistry.batteryNamespace(CoreSpec.MUPEN64))
        assertFalse(CoreSpec.MUPEN64.fileBacked)
        assertEquals(CoreSpec.DOLPHIN,CoreRegistry.forSystem("GC"))
        assertNull(CoreRegistry.batteryNamespace(CoreSpec.DOLPHIN))
        assertEquals("smd",CoreRegistry.stagedExtension("MD","Test.SMD"))
        assertEquals("md",CoreRegistry.stagedExtension("MD","unsafe.so"))
        assertEquals("sms",CoreRegistry.stagedExtension("SMS","Test.bin"))
        assertEquals("gg",CoreRegistry.stagedExtension("GG","Test.gg"))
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
    @Test fun recognizeSegaCartridgeFormats(){
        val md=ByteArray(0x4000)
        "SEGA MEGA DRIVE".toByteArray().copyInto(md,0x100)
        "TEST GAME".toByteArray().copyInto(md,0x150)
        assertEquals(RomHeader("MD","TEST GAME"),RomIdentity.read("test.BIN",md))
        assertEquals("MD",RomIdentity.read("test.gen",md)?.system)
        assertEquals("MD",RomIdentity.read("test.md",md)?.system)
        val smd=ByteArray(0x4200)
        for(i in md.indices)smd[512+(if(i%2==0)0x2000 else 0)+i/2]=md[i]
        assertEquals("MD",RomIdentity.read("test.smd",smd)?.system)
        assertEquals("MD",RomIdentity.read("test.bin",smd)?.system)
        assertNull(RomIdentity.read("bios.bin",ByteArray(0x8000)))
        assertNull(RomIdentity.read("broken.smd",ByteArray(0x4200)))
        val x32=md.copyOf()
        "SEGA 32X".toByteArray().copyInto(x32,0x100)
        assertNull(RomIdentity.read("test.bin",x32))
        assertEquals("SMS",RomIdentity.read("test.SMS",ByteArray(0x8000))?.system)
        assertEquals("GG",RomIdentity.read("test.GG",ByteArray(0x8000))?.system)
        assertNull(RomIdentity.read("broken.gg",ByteArray(32)))
        assertEquals(16L*1024*1024,RomIdentity.maxBytes("MD"))
    }
    @Test fun faceRemappingLeavesDirectionsAndOtherButtonsUnchanged(){
        val a=1 shl 8;val b=1;val x=1 shl 9;val y=1 shl 1;val left=1 shl 6;val l=1 shl 10
        assertEquals(a or left,ControllerProfile.remap(a or left,0))
        assertEquals(b or left,ControllerProfile.remap(a or left,1))
        assertEquals(y or l,ControllerProfile.remap(x or l,2))
        assertEquals(b or y or left,ControllerProfile.remap(a or x or left,3))
        assertEquals(a or b,ControllerProfile.remap(a or b,1))
    }
    @Test fun newerHandheldsAreRecognised(){
        assertEquals("PCE",RomIdentity.read("game.pce",ByteArray(0x2000))?.system)
        assertEquals("WS",RomIdentity.read("game.wsc",ByteArray(0x10000))?.system)
        val pocket=ByteArray(0x40).also{" LICENSED BY SNK".toByteArray().copyInto(it)}
        assertEquals("NGPC",RomIdentity.read("game.ngc",pocket)?.system)
        assertNull(RomIdentity.read("game.ngp",ByteArray(0x40)))
        val ds=ByteArray(0x200).also{it[0x15C]=0x56;it[0x15D]=0xCF.toByte()}
        assertEquals("NDS",RomIdentity.read("game.nds",ds)?.system)
        assertNull(RomIdentity.read("game.nds",ByteArray(0x200)))
        assertEquals(CoreSpec.BEETLE_NGP,CoreRegistry.forSystem("NGPC"))
        assertEquals("ngp",CoreRegistry.stagedExtension("NGPC","Test.NGP"))
    }

    @Test fun ndsHasSeparateLayoutAndSwapButtons(){
        val screens=com.example.pocketlauncher.engine.NdsScreens
        val buttons=com.example.pocketlauncher.engine.SystemButtonMapping
        val mapping=buttons.default("NDS")
        assertEquals((1 shl 12) or (1 shl 13),mapping.apply((1 shl 12) or (1 shl 13)))
        assertEquals("Change layout",buttons.targetLabel("NDS",12))
        assertEquals("Swap screens",buttons.targetLabel("NDS",13))
        val full=com.example.pocketlauncher.engine.NdsView(screens.ONE_SCREEN,false)
        assertEquals(full,screens.swap(screens.swap(full)))
        assertEquals(screens.ONE_SCREEN,screens.swap(full).layout)
        var view=full
        repeat(4){view=screens.nextLayout(view)}
        assertEquals(full,view)
        assertEquals((0..7).toSet(),(0..3).flatMap{l->listOf(false,true).map{screens.nativeValue(com.example.pocketlauncher.engine.NdsView(l,it))}}.toSet())
    }

    @Test fun saturnDiscsAreToldApartByHeaderOrFolder(){
        val formats=com.example.pocketlauncher.library.SaturnFormats
        val id="SEGA SEGASATURN ".toByteArray()
        assertEquals(true,formats.isHeader(id))
        assertEquals(true,formats.isHeader(ByteArray(16)+id))
        assertEquals(false,formats.isHeader(ByteArray(32)))
        assertEquals(true,formats.inSaturnFolder("Roms/Saturn/game.chd"))
        assertEquals(false,formats.inSaturnFolder("Roms/PSX/game.chd"))
        val mapping=com.example.pocketlauncher.engine.SystemButtonMapping
        assertEquals("C",mapping.targetLabel("SAT",10))
    }
}
