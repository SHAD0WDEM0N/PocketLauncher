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
    private val app=AndroidApp("example.app","Main","Amber App",false)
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
        assertEquals(listOf("app:${app.id}","game:$otherKey","game:$gameKey"),
            QuickLibrary.filter(all,QuickCategory.RECENT,"",QuickSort.DEFAULT).map{it.id})
        assertEquals(setOf("app:${app.id}","game:$gameKey"),
            QuickLibrary.filter(all,QuickCategory.FAVOURITES,"",QuickSort.DEFAULT).map{it.id}.toSet())
        val resume=QuickLibrary.filter(all,QuickCategory.CONTINUE,"",QuickSort.DEFAULT).single() as QuickEntry.Retro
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
    @Test fun controllerQuickAccessAndResumeUseStableIdentity()=runTest{
        val vm=model()
        vm.onButton(PocketButton.SELECT)
        assertEquals(Screen.QUICK_ACCESS,vm.uiState.value.screen)
        assertEquals(QuickAction.Refresh,withTimeout(1000){vm.quickActions.first()})
        vm.onButton(PocketButton.A)
        assertEquals(Screen.QUICK_LIST,vm.uiState.value.screen)
        vm.onButton(PocketButton.A)
        assertEquals(AndroidAction.Launch(app),withTimeout(1000){vm.androidActions.first()})
        vm.onButton(PocketButton.B)
        repeat(2){vm.onButton(PocketButton.RIGHT)}
        vm.onButton(PocketButton.A)
        assertEquals(QuickCategory.CONTINUE,vm.uiState.value.quickCategory)
        vm.onButton(PocketButton.A)
        assertEquals(QuickAction.Play("GB",sha,slot),withTimeout(1000){vm.quickActions.first()})
        vm.refreshResumeStates(emptyMap())
        assertTrue(vm.uiState.value.quickEntries.isEmpty())
        vm.onButton(PocketButton.SELECT)
        assertEquals(QuickAction.Search,withTimeout(1000){vm.quickActions.first()})
        vm.searchQuick("Zinc")
        vm.onButton(PocketButton.A)
        assertEquals(QuickAction.Play("GBA",sha2,null),withTimeout(1000){vm.quickActions.first()})
        vm.onButton(PocketButton.X)
        assertTrue(vm.uiState.value.gameHistory.getValue(otherKey).favourite)
        vm.onButton(PocketButton.B)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.DASHBOARD,vm.uiState.value.screen)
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
