package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.engine.Hotkeys
import com.example.pocketlauncher.engine.MenuShortcut
import org.junit.Assert.assertEquals
import org.junit.Test

class GlobalHotkeyTest {
    @Test fun defaultsAndGlobalInheritance(){
        assertEquals(MenuShortcut(12,250L),Hotkeys.resolveShortcut(null,null,null,null))
        assertEquals(MenuShortcut(1024 or 2048,500L),Hotkeys.resolveShortcut(3072,500L,null,null))
    }
    @Test fun existingPerSystemOverridesAreRetained(){
        assertEquals(MenuShortcut(256,500L),Hotkeys.resolveShortcut(3072,500L,256,null))
        assertEquals(MenuShortcut(3072,1000L),Hotkeys.resolveShortcut(3072,500L,null,1000L))
        assertEquals(MenuShortcut(0,1500L),Hotkeys.resolveShortcut(3072,500L,0,1500L))
    }
    @Test fun explicitLegacyShortcutsAreRetained(){
        assertEquals(MenuShortcut(65,750L),Hotkeys.resolveShortcut(65,750L,null,null))
        assertEquals(MenuShortcut(65,750L),Hotkeys.resolveShortcut(null,null,65,750L))
    }
    @Test fun invalidOverridesFallBackAndGlobalDisableIsRetained(){
        assertEquals(MenuShortcut(3072,500L),Hotkeys.resolveShortcut(3072,500L,0xc0,999L))
        assertEquals(MenuShortcut(0,250L),Hotkeys.resolveShortcut(0,999L,null,null))
        assertEquals(MenuShortcut(12,250L),Hotkeys.resolveShortcut(0x30,999L,0xc0,999L))
    }
}
