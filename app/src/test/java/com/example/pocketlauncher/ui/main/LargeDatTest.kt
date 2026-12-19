package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.library.LibretroDat
import org.junit.Assert.*
import org.junit.Test

class LargeDatTest {
    @Test fun parsesLargeCatalogAndPreservesQuotedNames(){
        val count=15000
        val dat=buildString{
            append("clrmamepro (\n name \"Test\"\n)\n")
            repeat(count){i->
                append("game (\n\tname \"Example ").append(i).append(" (USA)\"\n")
                append("\tregion \"USA\"\n\tgenre \"Adventure\"\n")
                append("\trom ( name \"Example.nes\" crc 1234abcd sha1 0123456789012345678901234567890123456789 )\n)\n")
            }
        }
        val records=LibretroDat.parse(dat,"genre")
        assertEquals(count,records.size)
        assertEquals("Example 14999 (USA)",records.last().name)
        assertEquals("1234ABCD",records.last().crc)
        assertEquals("USA",records.last().region)
        assertEquals("Adventure",records.last().extra)
    }
}
