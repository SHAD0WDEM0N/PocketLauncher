package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.MainViewModel
import com.example.pocketlauncher.apps.*
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.personalisation.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class StoreShortcutsTest{
    private val play=AndroidApp("com.android.vending","Main","Play Store",false)
    private val aurora=AndroidApp("com.aurora.store","Main","Aurora Store",false)
    private val other=AndroidApp("test.store","Main","Other store",false)
    private val both=listOf(play,aurora)
    private fun sync(value:Personalisation=Personalisation(),apps:List<AndroidApp> = both,hidden:Set<String> = emptySet(),preferred:String?=null)=
        StoreShortcuts.reconcile(value,apps,hidden,preferred)
    @Test fun automaticSelectionUsesSupportedPreferredStoreThenInstalledFallback(){
        assertEquals(listOf(play.id),sync().home.pins)
        assertEquals(listOf(aurora.id),sync(preferred=aurora.packageName).home.pins)
        assertEquals(listOf(play.id),sync(preferred="android").home.pins)
        assertEquals(listOf(play.id),sync(apps=listOf(play)).home.pins)
        assertEquals(listOf(aurora.id),sync(apps=listOf(aurora)).home.pins)
        assertTrue(sync(apps=listOf(other)).home.pins.isEmpty())
        assertTrue(sync(apps=emptyList()).home.pins.isEmpty())
        assertEquals(listOf(aurora.id),sync(hidden=setOf(play.id)).home.pins)
    }
    @Test fun switchStoresPreservesReorderedSlotAndOtherPins(){
        val initial=sync(Personalisation(home=HomeLayout().togglePin(other.id)))
        val key=HomeLayout.appKey(play.id)
        val moved=initial.copy(home=initial.home.move(key,-4))
        val oldIndex=moved.home.order.indexOf(key)
        val changed=sync(moved,preferred=aurora.packageName)
        assertEquals(oldIndex,changed.home.order.indexOf(HomeLayout.appKey(aurora.id)))
        assertEquals(aurora.id,changed.managedStoreId)
        assertFalse(play.id in changed.home.pins)
        assertTrue(other.id in changed.home.pins)
        assertEquals(changed,sync(changed,preferred=aurora.packageName))
    }
    @Test fun noDuplicatesAndManualPinsAreNotOwnedByAutomaticPolicy(){
        val manual=Personalisation(home=HomeLayout().togglePin(play.id))
        val synced=sync(manual)
        assertEquals(listOf(play.id),synced.home.pins)
        assertNull(synced.managedStoreId)
        assertEquals(listOf(play.id),sync(synced.copy(storeMode=StoreMode.OFF)).home.pins)
        val forced=sync(manual.copy(storeMode=StoreMode.AURORA))
        assertEquals(listOf(play.id,aurora.id),forced.home.pins)
        assertEquals(listOf(play.id),sync(forced.copy(storeMode=StoreMode.OFF)).home.pins)
    }
    @Test fun disabledAndForcedModesDoNotFallBack(){
        assertTrue(sync(Personalisation(storeMode=StoreMode.OFF)).home.pins.isEmpty())
        assertEquals(listOf(aurora.id),sync(Personalisation(storeMode=StoreMode.AURORA),preferred=play.packageName).home.pins)
        assertTrue(sync(Personalisation(storeMode=StoreMode.AURORA),apps=listOf(play)).home.pins.isEmpty())
        assertEquals(StoreMode.AUTO,StoreMode.fromStored(null))
        assertEquals(StoreMode.OFF,StoreMode.fromStored("OFF"))
    }
    @Test fun absentStoreDoesNotShowButPreservesOrderForReinstall(){
        val original=sync(apps=listOf(play))
        val missing=sync(original,apps=emptyList())
        assertEquals(original.home.order,missing.home.order)
        assertTrue(missing.home.visible(emptyList(),emptySet()).all{it is HomeCard.Builtin})
        val restored=sync(missing,apps=listOf(play))
        assertEquals(original,restored)
        val hidden=sync(original,apps=listOf(play),hidden=setOf(play.id))
        assertFalse(hidden.home.visible(listOf(play),setOf(play.id)).any{it is HomeCard.Shortcut})
    }
    @Test fun automaticPinNeverEvictsExistingPins(){
        val layout=(0 until HomeLayout.MAX_PINS).fold(HomeLayout()){l,i->l.togglePin("test.app$i/Main")}
        val result=sync(Personalisation(home=layout))
        assertEquals(layout,result.home)
        assertNull(result.managedStoreId)
    }
    @Test fun unpinPersistsOffAndControllerLaunchUsesTheRealApp()=runTest{
        val vm=MainViewModel()
        var saved=Personalisation()
        vm.attachPersonalisation(saved){saved=it}
        vm.replaceAndroidApps(both,aurora.packageName)
        assertEquals(aurora.id,saved.managedStoreId)
        vm.focusPinnedApp(aurora.id)
        vm.onButton(PocketButton.A)
        assertEquals(AndroidAction.Launch(aurora),withTimeout(1000){vm.androidActions.first()})
        assertTrue(vm.toggleHomePin(aurora.id))
        assertEquals(StoreMode.OFF,saved.storeMode)
        assertTrue(saved.home.pins.isEmpty())
        val restarted=MainViewModel()
        restarted.attachPersonalisation(saved){}
        restarted.replaceAndroidApps(both,aurora.packageName)
        assertTrue(restarted.uiState.value.personalisation.home.pins.isEmpty())
        restarted.updatePersonalisation(saved.copy(storeMode=StoreMode.PLAY))
        assertEquals(listOf(play.id),restarted.uiState.value.personalisation.home.pins)
    }
}
