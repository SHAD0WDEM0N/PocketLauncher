package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.MainViewModel
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.ui.home.emptySystems
import com.example.pocketlauncher.ui.home.SampleGame
import org.junit.Assert.*
import com.example.pocketlauncher.input.StickDirection
import org.junit.Test
import kotlinx.coroutines.flow.first

class MainScreenViewModelTest {
    private val fixtures=emptySystems.map{sys->sys.copy(games=List(5){i->SampleGame("Test $i","Test",0xFF687C51,sha1=sys.shortName+i)})}
    private fun model()=MainViewModel().apply{replaceLibrary(fixtures,"test")}
    @Test fun initialStateAndEngine() {
        val vm = model()
        assertEquals(Screen.SYSTEMS, vm.uiState.value.screen)
        assertFalse(vm.uiState.value.engineReady)
        vm.onEngineReady()
        assertTrue(vm.uiState.value.engineReady)
    }
    @Test fun collectionNavigationAndWrap() {
        val vm = model()
        vm.onButton(PocketButton.A)
        vm.onButton(PocketButton.LEFT)
        assertEquals(fixtures[0].games.lastIndex, vm.uiState.value.menuIndex)
        vm.onButton(PocketButton.R1)
        assertEquals(1, vm.uiState.value.systemIndex)
        assertEquals(0, vm.uiState.value.menuIndex)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.DETAILS, vm.uiState.value.screen)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.HOME, vm.uiState.value.screen)
    }
    @Test fun settingsConfirmAndBack() {
        val vm = model()
        vm.onButton(PocketButton.START)
        assertEquals(Screen.SETTINGS, vm.uiState.value.screen)
        repeat(2){vm.onButton(PocketButton.DOWN)}
        vm.onButton(PocketButton.A)
        assertEquals(Screen.INPUT_TEST, vm.uiState.value.screen)
        vm.onButton(PocketButton.A, keyCode = 96)
        assertTrue(PocketButton.A in vm.uiState.value.currentlyHeld)
        vm.onButton(PocketButton.A, false, 96)
        assertFalse(PocketButton.A in vm.uiState.value.currentlyHeld)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.SETTINGS, vm.uiState.value.screen)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.SYSTEMS, vm.uiState.value.screen)
    }
    @Test fun biosSettingsActionAvailableWithoutGames() = kotlinx.coroutines.test.runTest {
        val vm=MainViewModel()
        val biosIndex=com.example.pocketlauncher.ui.home.settingsItems.indexOf("BIOS")
        assertTrue(biosIndex>=0)
        assertFalse(vm.uiState.value.hasVisibleSystems)
        vm.onButton(PocketButton.START)
        repeat(biosIndex){vm.onButton(PocketButton.DOWN)}
        vm.onButton(PocketButton.A)
        assertEquals(com.example.pocketlauncher.LibraryAction.BIOS,kotlinx.coroutines.withTimeout(1000){vm.actions.first()})
        assertEquals(Screen.SETTINGS,vm.uiState.value.screen)
    }
    @Test fun appearanceMenuAppliesAndRetainsSelectedMode(){
        val vm=MainViewModel()
        val changes=mutableListOf<com.example.pocketlauncher.theme.PocketAppearance>()
        val black=com.example.pocketlauncher.theme.PocketAppearance.BLACK
        val white=com.example.pocketlauncher.theme.PocketAppearance.WHITE
        vm.attachAppearance(black){changes.add(it)}
        vm.onButton(PocketButton.START)
        val row=com.example.pocketlauncher.ui.home.settingsItems.indexOf("Appearance")
        repeat(row){vm.onButton(PocketButton.DOWN)}
        vm.onButton(PocketButton.A)
        assertEquals(Screen.APPEARANCE,vm.uiState.value.screen)
        vm.onButton(PocketButton.RIGHT)
        assertEquals(black,vm.uiState.value.appearance)
        assertTrue(changes.isEmpty())
        vm.onButton(PocketButton.A)
        assertEquals(white,vm.uiState.value.appearance)
        assertEquals(listOf(white),changes)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.SETTINGS,vm.uiState.value.screen)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.SYSTEMS,vm.uiState.value.screen)
        assertEquals(white,vm.uiState.value.appearance)
        assertEquals(black,com.example.pocketlauncher.theme.PocketAppearance.fromStored("unknown"))
    }
    @Test fun systemsAndRememberedSelection() {
        val vm = model()
        vm.onButton(PocketButton.A)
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
    @Test fun inspectCaseRotationAndReset() {
        val vm=model()
        vm.onButton(PocketButton.A)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.DETAILS,vm.uiState.value.screen)
        vm.onButton(PocketButton.RIGHT)
        assertEquals(37f,vm.uiState.value.inspectYaw, .01f)
        vm.onButton(PocketButton.X)
        assertEquals(Screen.DETAILS,vm.uiState.value.screen)
        assertEquals(37f,vm.uiState.value.inspectYaw,.01f)
        repeat(20){vm.onButton(PocketButton.UP)}
        assertEquals(65f,vm.uiState.value.inspectPitch,.01f)
        vm.onButton(PocketButton.Y)
        assertEquals(22f,vm.uiState.value.inspectYaw,.01f)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.HOME,vm.uiState.value.screen)
    }
    @Test fun browseDuringScrapeAndHome(){
        val vm=model()
        vm.scrapeProgress("Libretro",1,5,"Test 1")
        vm.onButton(PocketButton.A);vm.onButton(PocketButton.RIGHT)
        assertEquals(Screen.HOME,vm.uiState.value.screen)
        assertEquals(1,vm.uiState.value.menuIndex)
        assertTrue(vm.uiState.value.scanning)
        vm.goHome()
        assertEquals(Screen.SYSTEMS,vm.uiState.value.screen)
        assertTrue(vm.uiState.value.scanning)
    }
    @Test fun systemCarouselWrapsAndKeepsSelectedConsoleDuringOnlineUpdates(){
        val vm=model()
        vm.onButton(PocketButton.LEFT)
        assertEquals(fixtures.lastIndex,vm.uiState.value.systemIndex)
        assertEquals(-1L,vm.uiState.value.systemCarouselPosition)
        val unchangedVisibility=fixtures.map{it.copy(games=it.games.map{g->g.copy(matched=true)})}
        vm.replaceLibrary(unchangedVisibility,"Imported",online=true,preserveSelection=true)
        assertEquals(fixtures.lastIndex,vm.uiState.value.systemIndex)
        assertEquals(-1L,vm.uiState.value.systemCarouselPosition)
        vm.onButton(PocketButton.RIGHT)
        assertEquals(0,vm.uiState.value.systemIndex)
        assertEquals(0L,vm.uiState.value.systemCarouselPosition)
        vm.libraryProgress("Online matching stopped",false)
        assertFalse(vm.uiState.value.scanning)
    }
    @Test fun detectedOnlyAndManualPinUseCanonicalIndices(){
        val vm=MainViewModel()
        val partial=fixtures.map{if(it.shortName in setOf("GBA","GG"))it else it.copy(games=emptyList())}
        vm.replaceLibrary(partial,"Imported")
        assertEquals(listOf("GBA","GG"),vm.uiState.value.visibleSystems.map{it.shortName})
        assertEquals(2,vm.uiState.value.systemIndex)
        assertEquals(0,vm.uiState.value.visibleIndex)
        vm.onButton(PocketButton.LEFT)
        assertEquals("GG",vm.uiState.value.systems[vm.uiState.value.systemIndex].shortName)
        vm.setPinnedSystems(setOf("GB","UNKNOWN"))
        assertEquals(listOf("GB","GBA","GG"),vm.uiState.value.visibleSystems.map{it.shortName})
        assertEquals("GG",vm.uiState.value.systems[vm.uiState.value.systemIndex].shortName)
        vm.onButton(PocketButton.RIGHT)
        assertEquals("GB",vm.uiState.value.systems[vm.uiState.value.systemIndex].shortName)
        vm.setPinnedSystems(emptySet())
        assertEquals("GBA",vm.uiState.value.systems[vm.uiState.value.systemIndex].shortName)
        // A later scan removing the selected platform safely moves to the remaining detected one.
        vm.replaceLibrary(partial.map{if(it.shortName=="GBA")it.copy(games=emptyList()) else it},"Rescan",preserveSelection=true)
        assertEquals(listOf("GG"),vm.uiState.value.visibleSystems.map{it.shortName})
        assertEquals("GG",vm.uiState.value.systems[vm.uiState.value.systemIndex].shortName)
    }
    @Test fun onlineUpdatesKeepGameAndCarouselStable(){
        val vm=model()
        vm.onButton(PocketButton.A);vm.onButton(PocketButton.LEFT)
        val before=vm.uiState.value
        vm.replaceLibrary(fixtures.map{sys->sys.copy(games=sys.games.map{it.copy(matched=true)})},
            "Matching",online=true,preserveSelection=true)
        val after=vm.uiState.value
        assertEquals(before.menuIndex,after.menuIndex)
        assertEquals(before.carouselPosition,after.carouselPosition)
        assertEquals(before.systemIndex,after.systemIndex)
        assertTrue(after.scanning)
    }
    @Test fun emptyLibrarySafe() {
        val vm=MainViewModel()
        vm.onButton(PocketButton.LEFT)
        vm.onButton(PocketButton.RIGHT)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.SYSTEMS,vm.uiState.value.screen)
        assertEquals(0,vm.uiState.value.menuIndex)
        assertTrue(vm.uiState.value.visibleSystems.isEmpty())
        vm.setPinnedSystems(setOf("NES"))
        assertEquals(listOf("NES"),vm.uiState.value.visibleSystems.map{it.shortName})
        vm.onButton(PocketButton.A)
        assertEquals(Screen.HOME,vm.uiState.value.screen)
    }
    @Test fun collectorViewSwitchIsPerSystemAndDoesNotChangeGameSelection(){
        val vm=model()
        val box=com.example.pocketlauncher.ui.museum.CollectorView.BOX
        val media=com.example.pocketlauncher.ui.museum.CollectorView.MEDIA
        var saved=setOf("GBC")
        vm.attachCollectorViews(saved+ "UNKNOWN"){saved=it}
        vm.onButton(PocketButton.A)
        vm.onButton(PocketButton.RIGHT)
        val before=vm.uiState.value
        assertEquals(box,before.collectorView)
        vm.onButton(PocketButton.R2)
        assertEquals(media,vm.uiState.value.collectorView)
        assertEquals(before.menuIndex,vm.uiState.value.menuIndex)
        assertEquals(before.carouselPosition,vm.uiState.value.carouselPosition)
        assertEquals(setOf("GB","GBC"),saved)
        vm.onButton(PocketButton.R1)
        assertEquals(media,vm.uiState.value.collectorView)
        vm.onButton(PocketButton.A)
        vm.onButton(PocketButton.RIGHT)
        vm.onButton(PocketButton.R2)
        assertEquals(box,vm.uiState.value.collectorView)
        assertEquals(Screen.DETAILS,vm.uiState.value.screen)
        assertEquals(22f,vm.uiState.value.inspectYaw,.01f)
        assertEquals(setOf("GB"),saved)
        vm.onButton(PocketButton.B)
        vm.onButton(PocketButton.L1)
        assertEquals(media,vm.uiState.value.collectorView)
        assertEquals(before.menuIndex,vm.uiState.value.menuIndex)
        val restarted=model()
        restarted.attachCollectorViews(saved){}
        assertEquals(media,restarted.uiState.value.collectorView)
        assertEquals(Screen.SYSTEMS,restarted.uiState.value.screen)
    }
}
