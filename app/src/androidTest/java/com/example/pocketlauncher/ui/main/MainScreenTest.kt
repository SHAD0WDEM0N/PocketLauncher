package com.example.pocketlauncher.ui.main
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.runtime.mutableStateOf
import com.example.pocketlauncher.apps.AndroidApp
import com.example.pocketlauncher.apps.DashboardItem
import org.junit.Assert.assertEquals
import com.example.pocketlauncher.PocketUiState
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.ui.home.CollectionScreen
import com.example.pocketlauncher.ui.home.emptySystems
import com.example.pocketlauncher.ui.home.SampleGame
import com.example.pocketlauncher.theme.PocketLauncherTheme
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
    @get:Rule val composeTestRule = createComposeRule()
    @Test fun emptyLibraryShowsNoFakeSystems() {
        composeTestRule.setContent { PocketLauncherTheme { CollectionScreen(PocketUiState(screen=Screen.SYSTEMS)) } }
        composeTestRule.onNodeWithText("PocketLauncher").assertExists()
        composeTestRule.onNodeWithText("No systems found").assertExists()
        composeTestRule.onNodeWithText("Game Boy").assertDoesNotExist()
    }
    @Test fun emptyRecentsStillAvailableFromCarousel(){
        val state=mutableStateOf(PocketUiState())
        composeTestRule.setContent{PocketLauncherTheme{CollectionScreen(state.value)}}
        composeTestRule.onNodeWithText("Retro").assertIsDisplayed()
        composeTestRule.onNodeWithText("Games & apps").assertIsDisplayed()
        composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
        composeTestRule.runOnIdle{state.value=state.value.copy(dashboardItem=DashboardItem.RECENT)}
        composeTestRule.onNodeWithText("Recently played").assertIsDisplayed()
        composeTestRule.onNodeWithText("No games yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Favourites").assertDoesNotExist()
    }
    @Test fun appearanceShowsBothBackgroundChoices(){
        val white=com.example.pocketlauncher.theme.PocketAppearance.WHITE
        composeTestRule.setContent{PocketLauncherTheme(white){
            CollectionScreen(PocketUiState(screen=Screen.APPEARANCE,appearance=white,appearanceIndex=white.ordinal))
        }}
        composeTestRule.onNodeWithText("Appearance").assertExists()
        composeTestRule.onNodeWithText("Jet Black").assertExists()
        composeTestRule.onNodeWithText("Pearl White").assertExists()
        composeTestRule.onNodeWithText("Active").assertExists()
    }
    @Test fun settingsVisible() {
        composeTestRule.setContent { PocketLauncherTheme { CollectionScreen(PocketUiState(screen = Screen.SETTINGS)) } }
        composeTestRule.onNodeWithText("Settings").assertExists()
    }
    @Test fun systemSelectorOnlyDisplaysDetectedAndPinned() {
        val systems=emptySystems.map{if(it.shortName=="GBC")it.copy(games=listOf(SampleGame("Test","ROM",0xFF687C51))) else it}
        composeTestRule.setContent { PocketLauncherTheme {
            CollectionScreen(PocketUiState(screen=Screen.SYSTEMS,systems=systems,systemIndex=1,pinnedSystems=setOf("NES")))
        } }
        composeTestRule.onNodeWithText("Choose a system").assertExists()
        composeTestRule.onNodeWithText("Game Boy Color").assertExists()
        composeTestRule.onNodeWithText("NES").assertExists()
        composeTestRule.onNodeWithText("Game Boy").assertDoesNotExist()
    }
    @Test fun dashboardContainsThreeDestinations(){
        var clicked:DashboardItem?=null
        composeTestRule.setContent{PocketLauncherTheme{
            CollectionScreen(PocketUiState(),onDashboardChoice={clicked=it})
        }}
        composeTestRule.onNodeWithText("Retro").assertExists()
        composeTestRule.onNodeWithText("Games & apps").performClick()
        composeTestRule.runOnIdle{assertEquals(DashboardItem.APPS,clicked)}
        composeTestRule.onNodeWithText("Settings").assertExists()
    }
    @Test fun androidAppsShowOriginalLabelsAndFilters(){
        val app=AndroidApp("test.example","test.example.Main","Example Game",true)
        composeTestRule.setContent{PocketLauncherTheme{
            CollectionScreen(PocketUiState(screen=Screen.ANDROID_APPS,androidApps=listOf(app),appsLoading=false))
        }}
        composeTestRule.onNodeWithText("Example Game").assertExists()
        composeTestRule.onNodeWithText("Games").assertExists()
        composeTestRule.onNodeWithText("Favourites").assertExists()
    }
    @Test fun recentCardOpensDirectlyFromDashboard(){
        var clicked:DashboardItem?=null
        val app=AndroidApp("example.game","Main","Example Game",true)
        val usage=com.example.pocketlauncher.quick.NativeUsage(1234,2)
        composeTestRule.setContent{PocketLauncherTheme{
            CollectionScreen(PocketUiState(dashboardItem=DashboardItem.RECENT,androidApps=listOf(app),nativeUsage=mapOf(app.id to usage)),onDashboardChoice={clicked=it})
        }}
        composeTestRule.onNodeWithText("Recently played").performClick()
        composeTestRule.runOnIdle{assertEquals(DashboardItem.RECENT,clicked)}
        composeTestRule.onNodeWithText("Quick access").assertDoesNotExist()
        composeTestRule.onNodeWithText("Continue playing").assertDoesNotExist()
        composeTestRule.onNodeWithText("Favourites").assertDoesNotExist()
    }
    @Test fun quickListShowsRealAppLabels(){
        val app=AndroidApp("example.game","Main","Example Game",true)
        val usage=com.example.pocketlauncher.quick.NativeUsage(1234,2)
        composeTestRule.setContent{PocketLauncherTheme{
            CollectionScreen(PocketUiState(screen=Screen.QUICK_LIST,androidApps=listOf(app),nativeUsage=mapOf(app.id to usage)))
        }}
        composeTestRule.onNodeWithText("Example Game").assertExists()
    }
}
