package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.MainViewModel
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.ui.home.sampleSystems
import org.junit.Assert.*
import com.example.pocketlauncher.input.StickDirection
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
    @Test fun systemsAndRememberedSelection() {
        val vm = MainViewModel()
        vm.onButton(PocketButton.RIGHT)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.SYSTEMS, vm.uiState.value.screen)
        vm.onButton(PocketButton.RIGHT)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.HOME, vm.uiState.value.screen)
        assertEquals(1, vm.uiState.value.systemIndex)
        vm.onButton(PocketButton.L1)
        assertEquals(1, vm.uiState.value.menuIndex)
        vm.restoreSelection(2, listOf(1, 2, 3))
        assertEquals(3, vm.uiState.value.menuIndex)
    }
    @Test fun stickDeadzoneAndHysteresis() {
        assertNull(StickDirection.resolve(.2f, .1f, null))
        assertEquals(PocketButton.RIGHT, StickDirection.resolve(.8f, .1f, null))
        assertEquals(PocketButton.RIGHT, StickDirection.resolve(.4f, .1f, PocketButton.RIGHT))
        assertNull(StickDirection.resolve(.1f, .1f, PocketButton.RIGHT))
        assertEquals(PocketButton.UP, StickDirection.resolve(.3f, -.8f, null))
    }
    @Test fun inspectRotationAndObjectToggle() {
        val vm=MainViewModel()
        vm.onButton(PocketButton.A)
        assertEquals(Screen.DETAILS,vm.uiState.value.screen)
        vm.onButton(PocketButton.RIGHT)
        assertEquals(-7f,vm.uiState.value.inspectYaw, .01f)
        vm.onButton(PocketButton.X)
        assertTrue(vm.uiState.value.inspectCartridge)
        repeat(20){vm.onButton(PocketButton.UP)}
        assertEquals(65f,vm.uiState.value.inspectPitch,.01f)
        vm.onButton(PocketButton.Y)
        assertEquals(-22f,vm.uiState.value.inspectYaw,.01f)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.HOME,vm.uiState.value.screen)
    }
}
