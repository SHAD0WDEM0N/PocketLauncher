package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.engine.RetroInput
import com.example.pocketlauncher.input.PocketButton
import org.junit.Assert.*
import org.junit.Test

class RetroInputTest{
    @Test fun libretroButtonNumbers(){
        assertEquals(1,RetroInput.bit(PocketButton.B))
        assertEquals(256,RetroInput.bit(PocketButton.A))
        assertEquals(8,RetroInput.bit(PocketButton.START))
        assertEquals(1024,RetroInput.bit(PocketButton.L1))
        assertEquals(0,RetroInput.bit(PocketButton.MENU))
    }
    @Test fun simultaneousDirectionAxes(){
        assertEquals(0,RetroInput.axes(.1f,-.2f))
        assertEquals(64 or 16,RetroInput.axes(-1f,-1f))
        assertEquals(128 or 32,RetroInput.axes(1f,1f))
    }
}
