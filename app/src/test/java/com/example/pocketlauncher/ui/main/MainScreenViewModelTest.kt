package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.MainViewModel
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.ui.home.sampleSystems
import org.junit.Assert.*
import org.junit.Test

class MainScreenViewModelTest {
    @Test fun initialStateAndEngine() {
        val vm = MainViewModel()
        assertEquals(Screen.HOME, vm.uiState.value.screen)
        assertFalse(vm.uiState.value.engineReady)
        vm.onEngineReady()
        assertTrue(vm.uiState.value.engineReady)
    }
    @Test fun collectionNavigationAndWrap() {
        val vm = MainViewModel()
        vm.onButton(PocketButton.LEFT)
        assertEquals(sampleSystems[0].games.lastIndex, vm.uiState.value.menuIndex)
        vm.onButton(PocketButton.R1)
        assertEquals(1, vm.uiState.value.systemIndex)
        assertEquals(0, vm.uiState.value.menuIndex)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.DETAILS, vm.uiState.value.screen)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.HOME, vm.uiState.value.screen)
    }
    @Test fun settingsConfirmAndBack() {
        val vm = MainViewModel()
        vm.onButton(PocketButton.START)
        assertEquals(Screen.SETTINGS, vm.uiState.value.screen)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.INPUT_TEST, vm.uiState.value.screen)
        vm.onButton(PocketButton.A, keyCode = 96)
        assertTrue(PocketButton.A in vm.uiState.value.currentlyHeld)
        vm.onButton(PocketButton.A, false, 96)
        assertFalse(PocketButton.A in vm.uiState.value.currentlyHeld)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.SETTINGS, vm.uiState.value.screen)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.HOME, vm.uiState.value.screen)
    }
}
