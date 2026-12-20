package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.apps.DashboardItem
import com.example.pocketlauncher.quick.QuickEntry
import com.example.pocketlauncher.quick.QuickLibrary
import com.example.pocketlauncher.MainViewModel
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.library.GameHistory
import com.example.pocketlauncher.library.PlaytimeClock
import com.example.pocketlauncher.ui.home.SampleGame
import com.example.pocketlauncher.ui.home.emptySystems
import org.junit.Assert.*
import org.junit.Test

class GameHistoryTest{
    private val gbHash="a".repeat(40)
    private val gbaHash="b".repeat(40)
    private val gbKey=GameHistory.key("GB",gbHash)!!
    private val gbaKey=GameHistory.key("GBA",gbaHash)!!
    private val systems=emptySystems.map{system->
        when(system.shortName){
            "GB"->system.copy(games=listOf(SampleGame("Amber","ROM",0xFF687C51,sha1=gbHash)))
            "GBA"->system.copy(games=listOf(SampleGame("Zinc","ROM",0xFF687C51,sha1=gbaHash)))
            else->system
        }
    }
    @Test fun stableIdentityAndEncoding(){
        assertEquals(gbKey,GameHistory.key("gb",gbHash.uppercase()))
        assertNotEquals(gbKey,GameHistory.key("GBC",gbHash))
        assertNull(GameHistory.key("GB","invalid"))
        assertNull(GameHistory.key("UNKNOWN",gbHash))
        val record=GameHistory(true,1234,90_000)
        assertEquals(record,GameHistory.decode(record.encode()))
        assertNull(GameHistory.decode("1|1|-4"))
        assertNull(GameHistory.decode("1|invalid|2"))
        assertEquals("1h 1m played",GameHistory.label(3_660_000))
        assertEquals("<1 min played",GameHistory.label(0,true))
        assertEquals(GameHistory(true,2000,93_000),GameHistory.addPlay(record,2000,3000))
    }
    @Test fun clockExcludesPauseAndStallsAndDrainsOnce(){
        val clock=PlaytimeClock()
        clock.frame(100_000_000)
        clock.frame(200_500_000)
        assertEquals(100L,clock.pendingMillis())
        clock.committed(100)
        clock.pause()
        clock.frame(20_000_000_000)
        clock.frame(20_099_500_000)
        assertEquals(100L,clock.pendingMillis())
        clock.committed(100)
        clock.frame(30_000_000_000)
        assertEquals(0L,clock.pendingMillis())
    }
    @Test fun favouriteLivesOnOriginalCaseAndPersists(){
        val vm=MainViewModel()
        val changes=mutableListOf<Pair<String,Boolean>>()
        vm.replaceLibrary(systems,"Ready")
        vm.attachHistory(mapOf(gbKey to GameHistory(true,1000,100),gbaKey to GameHistory(false,2000,200))){key,value->changes.add(key to value)}
        vm.onButton(PocketButton.A)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.HOME,vm.uiState.value.screen)
        assertTrue(vm.uiState.value.currentGameHistory.favourite)
        vm.onButton(PocketButton.X)
        assertFalse(vm.uiState.value.currentGameHistory.favourite)
        vm.onButton(PocketButton.R1)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.DETAILS,vm.uiState.value.screen)
        vm.onButton(PocketButton.SELECT)
        assertTrue(vm.uiState.value.currentGameHistory.favourite)
        assertEquals(listOf(gbKey to false,gbaKey to true),changes)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.HOME,vm.uiState.value.screen)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.SYSTEMS,vm.uiState.value.screen)
    }
    @Test fun rescansFollowIdentityAndHideAbsentGames(){
        val vm=MainViewModel()
        vm.replaceLibrary(systems,"Ready")
        vm.refreshHistory(mapOf(gbKey to GameHistory(true,10,20),gbaKey to GameHistory(true,20,30)))
        vm.selectDashboard(DashboardItem.RECENT)
        vm.onButton(PocketButton.DOWN)
        assertEquals("game:$gbKey",vm.uiState.value.quickSelectedId)
        val renamed=systems.map{sys->sys.copy(games=sys.games.map{it.copy(title="Matched "+it.title)})}
        vm.replaceLibrary(renamed,"Matched",preserveSelection=true)
        assertEquals("Matched Amber",QuickLibrary.selected(vm.uiState.value.quickEntries,vm.uiState.value.quickSelectedId)?.title)
        vm.replaceLibrary(renamed.map{if(it.shortName=="GB")it.copy(games=emptyList()) else it},"Rescanned",preserveSelection=true)
        assertEquals(gbaKey,(vm.uiState.value.quickEntries.single() as QuickEntry.Retro).key)
        assertTrue(vm.uiState.value.gameHistory.getValue(gbKey).favourite)
        assertEquals("game:$gbaKey",QuickLibrary.selected(vm.uiState.value.quickEntries,vm.uiState.value.quickSelectedId)?.id)
        vm.goHome()
        assertEquals(Screen.DASHBOARD,vm.uiState.value.screen)
    }
}
