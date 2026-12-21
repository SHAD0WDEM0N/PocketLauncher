package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.engine.*
import org.junit.Assert.*
import org.junit.Test

class HotkeyTrackerTest {
    private val bindings=listOf(HotkeyBinding(HotkeyAction.MENU,65))
    @Test fun holdAndRelease(){
        val t=HotkeyTracker()
        t.key(1,21,64,true);t.key(1,97,1,true)
        assertNull(t.update(0,bindings,750))
        assertNull(t.update(749,bindings,750))
        assertEquals(HotkeyAction.MENU,t.update(750,bindings,750)?.action)
        assertEquals(65,t.suppression())
        assertNull(t.update(2000,bindings,750))
        t.key(1,97,1,false);assertNull(t.update(2001,bindings,750));assertEquals(65,t.suppression())
        t.key(1,21,64,false);t.update(2002,bindings,750);assertEquals(0,t.suppression())
        t.hat(1,64);t.key(1,97,1,true);assertNull(t.update(3000,bindings,750))
        assertEquals(HotkeyAction.MENU,t.update(3750,bindings,750)?.action)
    }
    @Test fun partialPressAndCrossDeviceNeverFire(){
        val t=HotkeyTracker()
        t.key(1,21,64,true);t.key(2,97,1,true)
        assertNull(t.update(0,bindings,750));assertNull(t.update(900,bindings,750))
        t.key(1,97,1,true);t.update(1000,bindings,750)
        t.key(1,97,1,false);t.update(1500,bindings,750)
        t.key(1,97,1,true);t.update(1550,bindings,750)
        assertNull(t.update(2000,bindings,750))
        assertEquals(HotkeyAction.MENU,t.update(2300,bindings,750)?.action)
    }
    @Test fun menuDisabledAndReset(){
        val t=HotkeyTracker()
        t.hat(1,64);t.key(1,97,1,true)
        t.update(0,bindings,750,false)
        assertNull(t.update(1000,bindings,750,false))
        t.update(1001,bindings,750,true)
        assertNull(t.update(1500,bindings,750,true))
        t.clear();assertNull(t.update(3000,bindings,750));assertFalse(t.held())
    }
    @Test fun startSelectDefaultHoldAndRelease(){
        val t=HotkeyTracker()
        val defaults=listOf(HotkeyBinding(HotkeyAction.MENU,Hotkeys.DEFAULT_MENU))
        val delay=Hotkeys.DEFAULT_DELAY
        t.key(1,108,8,true) // Start alone never opens the menu.
        assertNull(t.update(0,defaults,delay))
        assertNull(t.update(500,defaults,delay))
        t.key(2,109,4,true) // Different device: still no chord.
        assertNull(t.update(600,defaults,delay))
        assertNull(t.update(900,defaults,delay))
        t.key(2,109,4,false)
        t.key(1,109,4,true)
        assertNull(t.update(1000,defaults,delay))
        assertNull(t.update(1249,defaults,delay))
        assertEquals(HotkeyAction.MENU,t.update(1250,defaults,delay)?.action)
        assertEquals(12,t.suppression())
        assertNull(t.update(1500,defaults,delay))
        t.key(1,108,8,false)
        assertNull(t.update(1501,defaults,delay))
        assertEquals(12,t.suppression())
        t.key(1,109,4,false)
        assertNull(t.update(1502,defaults,delay))
        assertEquals(0,t.suppression())
        t.key(1,109,4,true)
        t.key(1,108,8,true)
        assertNull(t.update(2000,defaults,delay))
        assertEquals(HotkeyAction.MENU,t.update(2250,defaults,delay)?.action)
    }
    @Test fun validCombinations(){
        assertTrue(Hotkeys.valid(Hotkeys.DEFAULT_MENU))
        assertEquals(listOf(HotkeyAction.MENU),HotkeyAction.entries.toList())
        assertFalse(Hotkeys.valid(0xC0))
        assertFalse(Hotkeys.valid(15))
        assertEquals("D-pad Left + B",Hotkeys.label(65))
        assertEquals("Start + Select",Hotkeys.label(Hotkeys.DEFAULT_MENU))
    }
}
