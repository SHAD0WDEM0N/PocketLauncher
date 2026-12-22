package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.library.N64Cartridge
import org.junit.Assert.*
import org.junit.Test

class N64CartridgeTest {
    private fun cartridge():ByteArray=ByteArray(4096){(it%251).toByte()}.also{b->
        byteArrayOf(0x80.toByte(),0x37,0x12,0x40).copyInto(b)
        "N64 TEST FIXTURE    ".toByteArray(Charsets.US_ASCII).copyInto(b,0x20)
        "NTEE".toByteArray(Charsets.US_ASCII).copyInto(b,0x3b)
        b[0x3f]=2
    }
    private fun encoded(bytes:ByteArray,mask:Int)=ByteArray(bytes.size){bytes[it xor mask]}

    @Test fun allThreeByteOrdersYieldSameHeaderAndCanonicalContent(){
        val canonical=cartridge()
        for((name,entry) in listOf(
            "Test.z64" to N64Cartridge.Order.BIG_ENDIAN,
            "Test.V64" to N64Cartridge.Order.BYTE_SWAPPED,
            "Test.n64" to N64Cartridge.Order.WORD_SWAPPED)){
            val data=encoded(canonical,entry.xorMask)
            val header=N64Cartridge.header(name,data)!!
            assertEquals(entry,header.order)
            assertEquals("N64 TEST FIXTURE",header.title)
            assertEquals("NTEE",header.serial)
            assertEquals("USA",header.region)
            assertEquals(2,header.revision)
            assertTrue(N64Cartridge.normalizeInPlace(data))
            assertArrayEquals(canonical,data)
        }
    }

    @Test fun magicWinsOverExtensionButUnsupportedSuffixesAreRejected(){
        val blob=encoded(cartridge(),3)
        assertEquals(N64Cartridge.Order.WORD_SWAPPED,N64Cartridge.header("Test.z64",blob)?.order)
        assertNull(N64Cartridge.header("Track.bin",blob))
        assertNull(N64Cartridge.header("Game.gba",blob))
        assertNull(N64Cartridge.header("Game.n64",ByteArray(63)))
        assertNull(N64Cartridge.header("Game.n64",ByteArray(64)))
    }

    @Test fun streamIdentityCanonicalizesAcrossShortReadsAndBlocks(){
        val canonical=ByteArray(65536+4096){(it%251).toByte()}
        cartridge().copyInto(canonical)
        val expected=N64Cartridge.identity("Game.z64",canonical.inputStream())!!
        for((suffix,mask) in listOf("z64" to 0,"v64" to 1,"n64" to 3)){
            val bytes=encoded(canonical,mask)
            val stream=object:java.io.ByteArrayInputStream(bytes){
                override fun read(b:ByteArray,off:Int,len:Int)=super.read(b,off,minOf(len,137))
            }
            val actual=N64Cartridge.identity("Game.$suffix",stream)!!
            assertEquals(expected.sha1,actual.sha1)
            assertEquals(expected.crc,actual.crc)
            assertEquals(expected.header.title,actual.header.title)
        }
        assertNull(N64Cartridge.identity("Bad.z64",canonical.copyOf(65537).inputStream()))
        assertNull(N64Cartridge.identity("Bad.z64",canonical.copyOf(64).inputStream()))
    }

    @Test fun rejectsInvalidSizesWithoutModifyingInput(){
        val truncated=cartridge().copyOf(4095)
        val previous=truncated.copyOf()
        assertFalse(N64Cartridge.normalizeInPlace(truncated))
        assertArrayEquals(previous,truncated)
        assertFalse(N64Cartridge.validSize(4097))
        assertTrue(N64Cartridge.validSize(64L*1024*1024))
        assertFalse(N64Cartridge.validSize(64L*1024*1024+4))
    }
}
