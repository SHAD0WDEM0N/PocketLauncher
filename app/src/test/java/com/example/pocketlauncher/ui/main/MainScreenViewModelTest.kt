package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.MainViewModel
import com.example.pocketlauncher.Screen
import org.junit.Assert.*
import org.junit.Test

class MainScreenViewModelTest {
    @Test fun initialState() {
        val vm = MainViewModel()
        assertEquals(Screen.HOME, vm.uiState.value.screen)
        assertEquals(0, vm.uiState.value.menuIndex)
        assertFalse(vm.uiState.value.engineReady)
    }
    @Test fun engineReadyUpdatesState() {
        val vm = MainViewModel()
        vm.onEngineReady()
        assertTrue(vm.uiState.value.engineReady)
    }
}
