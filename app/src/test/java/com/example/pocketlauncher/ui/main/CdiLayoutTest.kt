package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.library.CdiLayout
import com.example.pocketlauncher.library.DiscLayout
import com.example.pocketlauncher.library.DiscSource
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class CdiLayoutTest {
    private fun footer(version:Long,offset:Long)=ByteArray(8){i->
        ((if(i<4)version else offset) ushr ((i%4)*8)).toByte()
    }
    private fun invalid(block:()->Unit){
        try{block();fail("Expected IOException")}catch(_:IOException){}
    }
    @Test fun safeSingleFilePlan(){
        val source=DiscSource("Dreamcast/Crazy Taxi (Europe).CDI","content://test/game",1024L)
        val plan=CdiLayout.plan(source)
        assertEquals("f0.cdi",plan.entry)
        assertEquals(1,plan.members.size)
        assertEquals(source,plan.members.single().source)
        assertNull(plan.members.single().text)
        invalid{CdiLayout.plan(source.copy(path="Dreamcast/Game.gdi"))}
        invalid{CdiLayout.plan(source.copy(size=0))}
        invalid{CdiLayout.plan(source.copy(size=DiscLayout.MAX_BYTES+1))}
        assertEquals(plan.entry,CdiLayout.plan(source.copy(size=-1)).entry)
    }
    @Test fun acceptsAllThreeKnownDiscJugglerFooters(){
        CdiLayout.validateFooter(footer(0x80000004L,100),1024)
        CdiLayout.validateFooter(footer(0x80000005L,100),1024)
        CdiLayout.validateFooter(footer(0x80000006L,924),1024)
        // Valid offsets and sizes are handled as unsigned / long.
        CdiLayout.validateFooter(footer(0x80000005L,0x80000001L),0x80001000L)
    }
    @Test fun rejectsTruncatedOrInvalidFootersAndOutOfBoundsHeaders(){
        invalid{CdiLayout.validateFooter(ByteArray(7),1024)}
        invalid{CdiLayout.validateFooter(footer(0x80000007L,100),1024)}
        invalid{CdiLayout.validateFooter(footer(0x80000004L,0),1024)}
        invalid{CdiLayout.validateFooter(footer(0x80000005L,1023),1024)}
        invalid{CdiLayout.validateFooter(footer(0x80000006L,1025),1024)}
        invalid{CdiLayout.validateFooter(footer(0x80000006L,8),1024)}
        invalid{CdiLayout.validateFooter(footer(0x80000004L,1),9)}
    }
    @Test fun playStationPlannerDoesNotAcceptCdi(){
        val source=DiscSource("Game.cdi","content://test/game",1024L)
        invalid{DiscLayout.plan(source,listOf(source)){error("CDI must not be read as a PS1 descriptor")}}
    }
}
