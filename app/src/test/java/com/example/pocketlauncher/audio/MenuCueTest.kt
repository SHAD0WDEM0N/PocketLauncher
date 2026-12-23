package com.example.pocketlauncher.audio

import com.example.pocketlauncher.PocketUiState
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.ui.home.emptySystems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MenuCueTest {
    private val state=PocketUiState()
    @Test fun movingAlongARowTicks(){
        assertEquals(MenuCue.MOVE,MenuCue.between(state,state.copy(menuIndex=1)))
        assertEquals(MenuCue.MOVE,MenuCue.between(state,state.copy(systemIndex=2)))
    }
    @Test fun openingAScreenSelects(){
        assertEquals(MenuCue.SELECT,MenuCue.between(state,state.copy(screen=Screen.DETAILS,menuIndex=3)))
    }
    @Test fun backgroundUpdatesStaySilent(){
        assertNull(MenuCue.between(state,state.copy(libraryStatus="Scanning")))
        assertNull(MenuCue.between(state,state.copy(systems=emptySystems.toList(),menuIndex=1)))
    }
}
