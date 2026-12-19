package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.library.*
import org.junit.Assert.*
import org.junit.Test

class RomIdentityTest {
    @Test fun gbHeader(){
        val h=ByteArray(0x150)
        h[0x104]=0xce.toByte();h[0x105]=0xed.toByte();h[0x106]=0x66;h[0x107]=0x66
        assertEquals("GB",RomIdentity.read("test.gb",h)?.system)
        h[0x143]=0xc0.toByte()
        assertEquals("GBC",RomIdentity.read("test.gb",h)?.system)
        assertNull(RomIdentity.read("test.gba",h))
    }
    @Test fun gbaHeader(){
        val h=ByteArray(0x150);h[4]=0x24;h[5]=0xff.toByte();h[6]=0xae.toByte();h[7]=0x51;h[0xb2]=0x96.toByte()
        assertEquals("GBA",RomIdentity.read("test.gba",h)?.system)
    }
    @Test fun manualFolderAssociationStillValidatesCartridgeHeaders(){
        val h=ByteArray(16)
        h[0]=0x4e;h[1]=0x45;h[2]=0x53;h[3]=0x1a
        assertEquals("NES",RomIdentity.readManual("game.bin",h,"NES")?.system)
        assertNull(RomIdentity.readManual("game.bin",ByteArray(16),"NES"))
        assertNull(RomIdentity.manualFileName("game.chd","MD"))
        assertEquals("game.sms",RomIdentity.manualFileName("game.bin","SMS"))
        val gb=ByteArray(0x150)
        gb[0x104]=0xce.toByte();gb[0x105]=0xed.toByte();gb[0x106]=0x66;gb[0x107]=0x66
        assertEquals("GBC",RomIdentity.readManual("game.gb",gb,"GBC")?.system)
    }
    @Test fun datParsing(){
        val text="""game (
    name "Example (USA)"
    region "USA"
    rom ( name "Example.gb" crc 12345678 sha1 0123456789012345678901234567890123456789 )
)
"""
        val entry=LibretroDat.parse(text).single()
        assertEquals("Example (USA)",entry.name)
        assertEquals("12345678",entry.crc)
        assertEquals("USA",entry.region)
        assertEquals(40,entry.sha1.length)
    }
}
