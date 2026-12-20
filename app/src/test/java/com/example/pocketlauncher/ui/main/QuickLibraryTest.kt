package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.MainViewModel
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.apps.*
import com.example.pocketlauncher.engine.CoreSpec
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.library.GameHistory
import com.example.pocketlauncher.quick.*
import com.example.pocketlauncher.ui.home.SampleGame
import com.example.pocketlauncher.ui.home.emptySystems
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class QuickLibraryTest{
    private val sha="a".repeat(40)
    private val sha2="b".repeat(40)
    private val gameKey=GameHistory.key("GB",sha)!!
    private val otherKey=GameHistory.key("GBA",sha2)!!
    private val slot=ResumeSlot(4,300)
    private val app=AndroidApp("example.app","Main","Amber App",true)
    private val hidden=AndroidApp("example.hidden","Main","Hidden App",true)
    private val systems=emptySystems.map{system->
        when(system.shortName){
            "GB"->system.copy(games=listOf(SampleGame("Amber Quest","ROM",0xFF123456,sha1=sha)))
            "GBA"->system.copy(games=listOf(SampleGame("Zinc Adventure","ROM",0xFF123456,sha1=sha2)))
            else->system
        }
    }
    private val history=mapOf(gameKey to GameHistory(true,100,60_000),otherKey to GameHistory(false,200,120_000))
    private val prefs=AppPreferences(favourites=setOf(app.id,hidden.id),hidden=setOf(hidden.id))
    private val usage=mapOf(app.id to NativeUsage(250,3),hidden.id to NativeUsage(350,1))
    private val states=mapOf(ResumeIndex.key(CoreSpec.MGBA,sha)!! to slot)
    private fun model()=MainViewModel().apply{
        replaceLibrary(systems,"Ready")
        attachHistory(history){_,_->}
        attachAppPreferences(prefs){}
        replaceAndroidApps(listOf(app,hidden))
        refreshNativeUsage(usage)
        refreshResumeStates(states)
    }
    @Test fun unifiesHistoryWithoutExposingHiddenApps(){
        val all=QuickLibrary.collect(systems,history,listOf(app,hidden),prefs,usage,states)
        assertEquals(3,all.size)
        assertEquals(listOf("game:$gameKey","app:${app.id}","game:$otherKey"),
            QuickLibrary.filter(all,QuickCategory.RECENT,"",QuickSort.DEFAULT).map{it.id})
        val resume=QuickLibrary.filter(all,QuickCategory.RECENT,"",QuickSort.DEFAULT).first() as QuickEntry.Retro
        assertEquals(slot,resume.resume)
        assertEquals(gameKey,resume.key)
        assertEquals(listOf("game:$gameKey"),
            QuickLibrary.filter(all,QuickCategory.SEARCH,"AMBER game BOY",QuickSort.AZ).map{it.id})
        assertEquals(emptyList<QuickEntry>(),QuickLibrary.filter(all,QuickCategory.SEARCH,"Hidden",QuickSort.AZ))
        assertEquals(listOf("game:$otherKey","game:$gameKey","app:${app.id}"),
            QuickLibrary.filter(all,QuickCategory.SEARCH,"",QuickSort.MOST_USED).map{it.id})
    }
    @Test fun compatibleIndexFindsNewestCompleteSlotOnly(){
        val root=Files.createTempDirectory("pocket-states").toFile()
        try{
            fun put(ns:String,hash:String,name:String,bytes:ByteArray,time:Long):File{
                val f=File(root,"$ns/$hash/$name")
                f.parentFile!!.mkdirs();f.writeBytes(bytes);assertTrue(f.setLastModified(time))
                return f
            }
            val ns=CoreSpec.MGBA.stateNamespace
            put(ns,sha,"slot-2.state",byteArrayOf(1),1000)
            put(ns,sha,"slot-4.state",byteArrayOf(2),2000)
            put(ns,sha,"slot-9.state.new",byteArrayOf(9),9000)
            put(ns,sha,"slot-10.state",byteArrayOf(),10000)
            put("mgba-old",sha,"slot-7.state",byteArrayOf(7),11000)
            put(ns,sha2,"slot-1.state.bak",byteArrayOf(1),3000)
            assertEquals(mapOf(
                ResumeIndex.key(CoreSpec.MGBA,sha)!! to ResumeSlot(4,2000),
                ResumeIndex.key(CoreSpec.MGBA,sha2)!! to ResumeSlot(1,3000)),ResumeIndex.scan(root))
            assertNull(ResumeIndex.key(CoreSpec.MGBA,"../bad"))
        }finally{root.deleteRecursively()}
    }
    @Test fun dashboardRecentsArePermanentAndResumeUsesStableIdentity()=runTest{
        val vm=model()
        val fresh=MainViewModel()
        assertEquals(DashboardItem.entries,fresh.uiState.value.dashboardItems)
        fresh.selectDashboard(DashboardItem.RECENT)
        assertEquals(Screen.QUICK_LIST,fresh.uiState.value.screen)
        assertTrue(fresh.uiState.value.quickEntries.isEmpty())
        fresh.onButton(PocketButton.B)
        assertEquals(DashboardItem.RECENT,fresh.uiState.value.dashboardSelection)
        fresh.replaceLibrary(systems,"Ready")
        fresh.refreshHistory(mapOf(gameKey to GameHistory(favourite=true)))
        assertTrue(fresh.uiState.value.recentEntries.isEmpty())
        assertTrue(DashboardItem.RECENT in fresh.uiState.value.dashboardItems)
        fresh.refreshResumeStates(states)
        assertEquals("game:$gameKey",fresh.uiState.value.recentEntries.single().id)
        fresh.refreshResumeStates(emptyMap())
        assertTrue(DashboardItem.RECENT in fresh.uiState.value.dashboardItems)
        assertTrue(fresh.uiState.value.recentEntries.isEmpty())

        repeat(3){vm.onButton(PocketButton.RIGHT)}
        assertEquals(DashboardItem.RECENT,vm.uiState.value.dashboardSelection)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.QUICK_LIST,vm.uiState.value.screen)
        assertEquals(QuickAction.Refresh,withTimeout(1000){vm.quickActions.first()})
        vm.onButton(PocketButton.A)
        assertEquals(QuickAction.Play("GB",sha,slot),withTimeout(1000){vm.quickActions.first()})
        vm.onButton(PocketButton.DOWN)
        vm.onButton(PocketButton.A)
        assertEquals(AndroidAction.Launch(app),withTimeout(1000){vm.androidActions.first()})
        vm.focusQuickEntry("game:$otherKey")
        vm.onButton(PocketButton.A)
        assertEquals(QuickAction.Play("GBA",sha2,null),withTimeout(1000){vm.quickActions.first()})
        vm.onButton(PocketButton.B)
        assertEquals(Screen.DASHBOARD,vm.uiState.value.screen)
        vm.onButton(PocketButton.SELECT)
        assertEquals(QuickAction.Search,withTimeout(1000){vm.quickActions.first()})
        vm.searchQuick("Zinc")
        vm.onButton(PocketButton.A)
        assertEquals(QuickAction.Play("GBA",sha2,null),withTimeout(1000){vm.quickActions.first()})
        vm.onButton(PocketButton.B)
        assertEquals(Screen.DASHBOARD,vm.uiState.value.screen)
    }
    @Test fun recentLimitDoesNotTruncateSearchOrStoredHistory(){
        val games=(1..8).map{AndroidApp("example.game$it","Main","Game $it",true)}
        val played=games.mapIndexed{i,game->game.id to NativeUsage((i+1).toLong(),1)}.toMap()
        val all=QuickLibrary.collect(emptyList(),emptyMap(),games,AppPreferences(),played,emptyMap())
        val recent=QuickLibrary.filter(all,QuickCategory.RECENT,"",QuickSort.DEFAULT)
        assertEquals(5,recent.size)
        assertEquals(listOf(8,7,6,5,4).map{"Game $it"},recent.map{it.title})
        assertEquals(8,QuickLibrary.filter(all,QuickCategory.SEARCH,"",QuickSort.AZ).size)
        val vm=MainViewModel()
        vm.replaceAndroidApps(games)
        vm.refreshNativeUsage(played)
        assertEquals(recent.map{it.id},vm.uiState.value.recentEntries.map{it.id})
        assertEquals(8,vm.uiState.value.nativeUsage.size)
        vm.selectDashboard(DashboardItem.RECENT)
        assertEquals(5,vm.uiState.value.quickEntries.size)
    }
    @Test fun onlyRecentlyPlayedGamesOrSavedGamesAppear(){
        val all=QuickLibrary.collect(systems,emptyMap(),listOf(app,hidden),
            prefs.classify(app.id,false),usage,states)
        assertEquals(listOf("game:$gameKey"),QuickLibrary.filter(all,QuickCategory.RECENT,"",QuickSort.DEFAULT).map{it.id})
    }
    @Test fun autoResumeUsesDedicatedFileAndNeverReplacesManualSlots(){
        val root=Files.createTempDirectory("pocket-auto").toFile()
        try{
            val dir=File(root,ResumeIndex.key(CoreSpec.MGBA,sha)!!).apply{mkdirs()}
            val manual=File(dir,ResumeIndex.fileName(4)).apply{writeBytes(byteArrayOf(4));assertTrue(setLastModified(1000))}
            val auto=File(dir,ResumeIndex.fileName(ResumeIndex.AUTO_SLOT)).apply{writeBytes(byteArrayOf(11));assertTrue(setLastModified(2000))}
            assertEquals("resume.state",auto.name)
            assertEquals(ResumeSlot(ResumeIndex.AUTO_SLOT,2000),ResumeIndex.scan(root).values.single())
            assertArrayEquals(byteArrayOf(4),manual.readBytes())
            auto.writeBytes(byteArrayOf())
            assertEquals(ResumeSlot(4,1000),ResumeIndex.scan(root).values.single())
            assertFalse(ResumeIndex.validSlot(0))
            assertFalse(ResumeIndex.validSlot(12))
        }finally{root.deleteRecursively()}
    }
    @Test fun usageRecordsAreBackwardSafeAndSelectionIsBounded(){
        val record=NativeUsage().record(100).record(50)
        assertEquals(NativeUsage(100,2),record)
        assertEquals(record,NativeUsage.decode(record.encode()))
        assertNull(NativeUsage.decode("bad"))
        assertNull(NativeUsage.decode("5|-1"))
        val entries=model().uiState.value.quickAllEntries
        assertEquals(entries.first().id,QuickLibrary.move(entries,entries.first().id,-1))
        assertEquals(entries.last().id,QuickLibrary.move(entries,entries.last().id,1))
    }
}
