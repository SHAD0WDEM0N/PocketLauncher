package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.MainViewModel
import com.example.pocketlauncher.LibraryAction
import com.example.pocketlauncher.apps.*
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.personalisation.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class PersonalisationTest{
    private val store=AndroidApp("test.store","StoreActivity","App Store",false)
    @Test fun defaultsKeepAllFourCardsAndMandatoryCardsCannotBeHidden(){
        val layout=HomeLayout()
        assertEquals(DashboardItem.entries.map{HomeCard.Builtin(it)},layout.visible(emptyList(),emptySet()))
        assertEquals(layout,layout.toggleBuiltin(DashboardItem.RETRO).toggleBuiltin(DashboardItem.APPS))
        val hidden=layout.toggleBuiltin(DashboardItem.RECENT).toggleBuiltin(DashboardItem.SETTINGS)
        assertEquals(listOf(DashboardItem.RETRO,DashboardItem.APPS).map{HomeCard.Builtin(it)},hidden.visible(emptyList(),emptySet()))
    }
    @Test fun pinReorderHideRenameAndRestore(){
        val key=HomeLayout.appKey(store.id)
        val layout=HomeLayout().togglePin(store.id).move(key,-3).toggleBuiltin(DashboardItem.RECENT)
        assertEquals(key,layout.visible(listOf(store),emptySet())[1].key)
        assertEquals("New name",layout.visible(listOf(store.copy(label="New name")),emptySet())[1].title)
        assertFalse(layout.visible(listOf(store),setOf(store.id)).any{it.key==key})
        assertFalse(layout.visible(emptyList(),emptySet()).any{it.key==key})
        assertEquals(listOf(store.id),layout.pins)
        assertEquals(HomeLayout.defaultOrder+key,layout.resetOrder().order)
        assertTrue(layout.resetOrder().hidden.isEmpty())
        assertTrue(layout.togglePin(store.id).pins.isEmpty())
    }
    @Test fun malformedLayoutCannotRemoveMandatoryCardsOrExceedPinLimit(){
        val keys=(0..20).map{HomeLayout.appKey("test.app$it/Main")}
        val layout=HomeLayout(listOf("fake","app:bad",keys[0])+keys,DashboardItem.entries.toSet()).normalised()
        assertEquals(12,layout.pins.size)
        assertEquals(16,layout.order.size)
        assertEquals(setOf(DashboardItem.SETTINGS,DashboardItem.RECENT),layout.hidden)
        assertEquals(layout,layout.togglePin("new.app/Main"))
        assertEquals(layout,layout.normalised())
        assertEquals(PocketAccent.OCEAN,PocketAccent.fromStored("invalid"))
        assertEquals(SystemArtStyle.OUTLINE,SystemArtStyle.fromStored(null))
    }
    @Test fun controllerOpensPinnedAppDuringScrapingAndPersistsChoices()=runTest{
        val vm=MainViewModel()
        var saved=Personalisation()
        vm.attachPersonalisation(saved){saved=it}
        vm.replaceAndroidApps(listOf(store))
        vm.libraryProgress("Matching metadata",true)
        assertTrue(vm.toggleHomePin(store.id))
        val layout=saved.home.move(HomeLayout.appKey(store.id),-3)
        vm.updatePersonalisation(saved.copy(home=layout,accent=PocketAccent.MINT,animate=false))
        vm.onButton(PocketButton.RIGHT)
        assertEquals(HomeCard.Shortcut(store),vm.uiState.value.homeSelection)
        vm.onButton(PocketButton.A)
        assertEquals(AndroidAction.Launch(store),withTimeout(1000){vm.androidActions.first()})
        assertTrue(vm.uiState.value.scanning)
        assertEquals(PocketAccent.MINT,saved.accent)
        vm.updateAppOption(store.id,AppOption.HIDE)
        assertFalse(vm.uiState.value.dashboardCards.any{it is HomeCard.Shortcut})
        assertFalse(vm.uiState.value.homeSelection is HomeCard.Shortcut)
        assertTrue(vm.toggleHomePin(store.id))
        assertTrue(saved.home.pins.isEmpty())
    }
    @Test fun personalisationAvailableDuringScan()=runTest{
        val vm=MainViewModel()
        vm.libraryProgress("Matching metadata",true)
        vm.onButton(PocketButton.START)
        repeat(com.example.pocketlauncher.ui.home.settingsItems.indexOf("Personalisation")){vm.onButton(PocketButton.DOWN)}
        vm.onButton(PocketButton.A)
        assertEquals(LibraryAction.PERSONALISATION,withTimeout(1000){vm.actions.first()})
    }
}
