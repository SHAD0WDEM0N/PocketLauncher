package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.MainViewModel
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.apps.*
import com.example.pocketlauncher.input.PocketButton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class AndroidAppLibraryTest {
    private val game=AndroidApp("test.game","Main","A Game",true)
    private val app=AndroidApp("test.app","Main","B App",false)
    private val alias=AndroidApp("test.app","Other","C App",false)
    private val fixtures=listOf(alias,game,app)
    @Test fun sortedComponentsAreDistinctAndFiltersUsePreferences(){
        val ordered=AndroidAppLibrary.ordered(fixtures+game)
        assertEquals(listOf(game,app,alias),ordered)
        val prefs=AppPreferences().toggleFavourite(game.id).toggleHidden(alias.id).classify(app.id,true)
        assertEquals(listOf(game,app),AndroidAppLibrary.filter(ordered,prefs,AppTab.ALL))
        assertEquals(listOf(game,app),AndroidAppLibrary.filter(ordered,prefs,AppTab.GAMES))
        assertTrue(AndroidAppLibrary.filter(ordered,prefs,AppTab.APPS).isEmpty())
        assertEquals(listOf(game),AndroidAppLibrary.filter(ordered,prefs,AppTab.FAVOURITES))
        assertEquals(listOf(alias),AndroidAppLibrary.filter(ordered,prefs,AppTab.HIDDEN))
        val reset=prefs.classify(app.id,null).toggleHidden(alias.id)
        assertEquals(listOf(app,alias),AndroidAppLibrary.filter(ordered,reset,AppTab.APPS))
    }
    @Test fun gridNavigationHandlesIncompleteRowsAndEmptyLists(){
        assertEquals(0,AndroidAppLibrary.move(0,0,0,1))
        assertEquals(5,AndroidAppLibrary.move(1,7,0,1))
        assertEquals(6,AndroidAppLibrary.move(3,7,0,1))
        assertEquals(2,AndroidAppLibrary.move(6,7,0,-1))
        assertEquals(6,AndroidAppLibrary.move(6,7,0,1))
        assertEquals(0,AndroidAppLibrary.move(0,7,-1,0))
        assertEquals(6,AndroidAppLibrary.move(6,7,1,0))
        assertEquals(1,AndroidAppLibrary.move(1,7,0,-1))
        assertEquals(4,AndroidAppLibrary.move(3,7,1,0))
    }
    @Test fun continuousScrollRevealsOnlyTheObscuredPartOfARow(){
        fun delta(index:Int,anchorIndex:Int=0,anchorTop:Int=0)=
            AndroidAppLibrary.revealDelta(index,anchorIndex,anchorTop,80,5,0,170)
        assertEquals(0,delta(0))
        assertEquals(0,delta(7))
        assertEquals(80,delta(8)) // Third row: reveal 80 px, not a page jump.
        assertEquals(40,delta(8,0,-40)) // Continue from an animation's partial offset.
        assertEquals(-40,delta(0,0,-40)) // Reverse smoothly.
        assertEquals(0,delta(5,0,-40))
        assertEquals(-85,delta(0,4,0))
        assertEquals(0,AndroidAppLibrary.revealDelta(3,0,0,0,5,0,170))
    }
    @Test fun scrollMotionIsBoundedAndReversesWithoutOvershoot(){
        val step=AndroidAppLibrary.scrollStep(85,85,1f/60f)
        assertTrue(step in 1f..17.001f)
        assertEquals(-step,AndroidAppLibrary.scrollStep(-85,85,1f/60f),.001f)
        assertEquals(1f,AndroidAppLibrary.scrollStep(1,85,1f/60f),.001f)
        assertEquals(0f,AndroidAppLibrary.scrollStep(0,85,1f/60f),.001f)
        // A slow frame must not jump across an entire row or overshoot the target.
        assertTrue(AndroidAppLibrary.scrollStep(300,85,.3f)<=34.001f)
        var offset=0f
        repeat(60){
            val remaining=kotlin.math.ceil(85f-offset).toInt().coerceAtLeast(0)
            offset+=AndroidAppLibrary.scrollStep(remaining,85,1f/60f)
        }
        assertTrue(offset in 84f..86f)
    }
    @Test fun touchFocusSynchronizesWithoutOpeningAnApp()=runTest{
        val vm=MainViewModel()
        vm.replaceAndroidApps(fixtures)
        vm.selectDashboard(DashboardItem.APPS)
        assertEquals(AndroidAction.Refresh,withTimeout(1000){vm.androidActions.first()})
        vm.focusAndroidApp(alias.id)
        assertEquals(alias.id,vm.uiState.value.selectedAndroidApp?.id)
        assertEquals(Screen.ANDROID_APPS,vm.uiState.value.screen)
        vm.focusAndroidApp("missing")
        assertEquals(alias.id,vm.uiState.value.selectedAndroidApp?.id)
        vm.onButton(PocketButton.A)
        assertEquals(AndroidAction.Launch(alias),withTimeout(1000){vm.androidActions.first()})
    }
    @Test fun homeRoleSettingAvailableDuringScanAndDoesNotChangeLibrary()=runTest{
        val vm=MainViewModel()
        vm.replaceAndroidApps(fixtures)
        vm.libraryProgress("Matching metadata",true)
        vm.onButton(PocketButton.START)
        val row=com.example.pocketlauncher.ui.home.settingsItems.indexOf("Default home app")
        assertTrue(row>=0)
        repeat(row){vm.onButton(PocketButton.DOWN)}
        vm.onButton(PocketButton.A)
        assertEquals(AndroidAction.HomeRole,withTimeout(1000){vm.androidActions.first()})
        assertEquals(Screen.SETTINGS,vm.uiState.value.screen)
        assertTrue(vm.uiState.value.scanning)
        vm.goHome()
        assertEquals(Screen.DASHBOARD,vm.uiState.value.screen)
        assertEquals(AndroidAppLibrary.ordered(fixtures),vm.uiState.value.androidApps)
        assertTrue(vm.uiState.value.scanning)
    }
    @Test fun dashboardOpensRetroAppsSettingsAndWorksDuringScrape()=runTest{
        val vm=MainViewModel()
        vm.libraryProgress("Loading ROMs",true)
        assertEquals(Screen.DASHBOARD,vm.uiState.value.screen)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.SYSTEMS,vm.uiState.value.screen)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.DASHBOARD,vm.uiState.value.screen)
        vm.onButton(PocketButton.RIGHT)
        vm.onButton(PocketButton.A)
        assertEquals(Screen.ANDROID_APPS,vm.uiState.value.screen)
        assertEquals(AndroidAction.Refresh,withTimeout(1000){vm.androidActions.first()})
        vm.replaceAndroidApps(fixtures)
        vm.onButton(PocketButton.A)
        assertEquals(AndroidAction.Launch(game),withTimeout(1000){vm.androidActions.first()})
        vm.onButton(PocketButton.START)
        assertEquals(Screen.SETTINGS,vm.uiState.value.screen)
        vm.onButton(PocketButton.B)
        assertEquals(Screen.ANDROID_APPS,vm.uiState.value.screen)
        vm.onButton(PocketButton.B)
        vm.onButton(PocketButton.RIGHT)
        vm.onButton(PocketButton.A)
        assertEquals(AndroidAction.Settings,withTimeout(1000){vm.androidActions.first()})
        assertTrue(vm.uiState.value.scanning)
        vm.goHome()
        assertEquals(DashboardItem.RETRO,vm.uiState.value.dashboardItem)
        assertEquals(Screen.DASHBOARD,vm.uiState.value.screen)
    }
    @Test fun refreshMaintainsComponentIdentityAndPreferenceUpdatesPersist(){
        val vm=MainViewModel()
        var saved=AppPreferences()
        vm.attachAppPreferences(saved){saved=it}
        vm.replaceAndroidApps(fixtures)
        vm.selectDashboard(DashboardItem.APPS)
        vm.onButton(PocketButton.RIGHT)
        assertEquals(app.id,vm.uiState.value.selectedAndroidApp?.id)
        vm.onButton(PocketButton.X)
        assertTrue(app.id in saved.favourites)
        vm.replaceAndroidApps(listOf(game,app.copy(label="ZZ App"),alias))
        assertEquals(app.id,vm.uiState.value.selectedAndroidApp?.id)
        vm.updateAppOption(app.id,AppOption.MARK_GAME)
        vm.selectAppTab(AppTab.GAMES)
        assertEquals(listOf(game.id,app.id),vm.uiState.value.visibleAndroidApps.map{it.id})
        vm.updateAppOption(app.id,AppOption.HIDE)
        assertEquals(listOf(game.id),vm.uiState.value.visibleAndroidApps.map{it.id})
        vm.selectAppTab(AppTab.HIDDEN)
        assertEquals(app.id,vm.uiState.value.selectedAndroidApp?.id)
        vm.updateAppOption(app.id,AppOption.HIDE)
        assertTrue(vm.uiState.value.visibleAndroidApps.isEmpty())
        vm.selectAppTab(AppTab.FAVOURITES)
        assertEquals(app.id,vm.uiState.value.selectedAndroidApp?.id)
        vm.replaceAndroidApps(listOf(game))
        assertNull(vm.uiState.value.selectedAndroidApp)
        assertEquals(0,vm.uiState.value.appIndex)
        val restarted=MainViewModel()
        restarted.attachAppPreferences(saved){}
        restarted.replaceAndroidApps(fixtures)
        assertTrue(app.id in restarted.uiState.value.appPreferences.favourites)
        assertTrue(restarted.uiState.value.appPreferences.isGame(app))
    }
}
