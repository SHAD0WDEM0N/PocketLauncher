package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.library.*
import com.example.pocketlauncher.engine.RetroInput
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class DiscLayoutTest {
    private fun source(path:String,size:Long=1024)=DiscSource(path,"content://test/"+path,size)
    @Test fun cueReferencesMultipleTracksByGeneratedSafeNames(){
        val cue=source("PS1/Game.cue")
        val data=source("PS1/Game (Track 01).bin")
        val audio=source("PS1/Game (Track 02).bin")
        val plan=DiscLayout.plan(cue,listOf(cue,data,audio)){
            "FILE \"Game (Track 01).bin\" BINARY\n  TRACK 01 MODE2/2352\n  INDEX 01 00:00:00\nFILE \"Game (Track 02).bin\" BINARY\n  TRACK 02 AUDIO\n  INDEX 01 00:00:00"
        }
        assertEquals("f0.cue",plan.entry)
        assertEquals(3,plan.members.size)
        assertTrue(plan.members.first().text!!.contains("FILE \"f1.bin\" BINARY"))
        assertTrue(plan.members.first().text!!.contains("FILE \"f2.bin\" BINARY"))
    }
    @Test fun playlistSupportsNestedDiscsAndSidecar(){
        val playlist=source("PS1/Game.m3u")
        val one=source("PS1/Disc1/Game.chd")
        val two=source("PS1/Disc2/Game.chd")
        val sbi=source("PS1/Disc2/Game.sbi")
        val plan=DiscLayout.plan(playlist,listOf(playlist,one,two,sbi)){"# Game\nDisc1/Game.chd\nDisc2\\Game.chd"}
        assertEquals("f0.m3u",plan.entry)
        assertEquals("f1.chd\nf2.chd\n",plan.members.first().text)
        assertEquals("f2.sbi",plan.members.last().name)
    }
    @Test fun rejectsMissingAndUnsafeReferences(){
        val cue=source("PS1/Game.cue")
        for(path in listOf("../Game.bin","/Game.bin","C:\\Game.bin","Missing.bin")){
            try{DiscLayout.plan(cue,listOf(cue)){"FILE \"$path\" BINARY\nTRACK 01 MODE2/2352"};fail("Accepted "+path)}
            catch(_:IOException){}
        }
    }
    @Test fun psxAnalogueDeadZoneAndClamping(){
        assertEquals(0,RetroInput.analog(.1f))
        assertEquals(32767,RetroInput.analog(1.5f))
        assertEquals(-32767,RetroInput.analog(-1f))
        assertEquals(0,RetroInput.analog(Float.NaN))
    }
}
