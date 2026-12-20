package com.example.pocketlauncher.ui.main
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        composeTestRule.onNodeWithText("POCKETLAUNCHER").assertExists()
        composeTestRule.onNodeWithText("NO SYSTEMS FOUND").assertExists()
        composeTestRule.onNodeWithText("GAME BOY").assertDoesNotExist()
    }
    @Test fun gameLibraryEmptyState(){
        composeTestRule.setContent{PocketLauncherTheme{
            CollectionScreen(PocketUiState(screen=Screen.GAME_LIBRARY))
        }}
        composeTestRule.onNodeWithText("GAME LIBRARY").assertExists()
        composeTestRule.onNodeWithText("RECENTLY PLAYED").assertExists()
        composeTestRule.onNodeWithText("FAVOURITES").assertExists()
        composeTestRule.onNodeWithText("NO RECENT GAMES").assertExists()
    }
    @Test fun appearanceShowsBothBackgroundChoices(){
        val white=com.example.pocketlauncher.theme.PocketAppearance.WHITE
        composeTestRule.setContent{PocketLauncherTheme(white){
            CollectionScreen(PocketUiState(screen=Screen.APPEARANCE,appearance=white,appearanceIndex=white.ordinal))
        }}
        composeTestRule.onNodeWithText("APPEARANCE").assertExists()
        composeTestRule.onNodeWithText("JET BLACK").assertExists()
        composeTestRule.onNodeWithText("PEARL WHITE").assertExists()
        composeTestRule.onNodeWithText("ACTIVE").assertExists()
    }
    @Test fun settingsVisible() {
        composeTestRule.setContent { PocketLauncherTheme { CollectionScreen(PocketUiState(screen = Screen.SETTINGS)) } }
        composeTestRule.onNodeWithText("SETTINGS").assertExists()
    }
    @Test fun systemSelectorOnlyDisplaysDetectedAndPinned() {
        val systems=emptySystems.map{if(it.shortName=="GBC")it.copy(games=listOf(SampleGame("Test","ROM",0xFF687C51))) else it}
        composeTestRule.setContent { PocketLauncherTheme {
            CollectionScreen(PocketUiState(screen=Screen.SYSTEMS,systems=systems,systemIndex=1,pinnedSystems=setOf("NES")))
        } }
        composeTestRule.onNodeWithText("CHOOSE SYSTEM").assertExists()
        composeTestRule.onNodeWithText("GAME BOY COLOR").assertExists()
        composeTestRule.onNodeWithText("NES").assertExists()
        composeTestRule.onNodeWithText("GAME BOY").assertDoesNotExist()
    }
    @Test fun dashboardContainsThreeDestinations(){
        var clicked:DashboardItem?=null
        composeTestRule.setContent{PocketLauncherTheme{
            CollectionScreen(PocketUiState(),onDashboardChoice={clicked=it})
        }}
        composeTestRule.onNodeWithText("RETRO").assertExists()
        composeTestRule.onNodeWithText("GAMES & APPS").performClick()
        composeTestRule.runOnIdle{assertEquals(DashboardItem.APPS,clicked)}
        composeTestRule.onNodeWithText("SETTINGS").assertExists()
    }
    @Test fun androidAppsShowOriginalLabelsAndFilters(){
        val app=AndroidApp("test.example","test.example.Main","Example Game",true)
        composeTestRule.setContent{PocketLauncherTheme{
            CollectionScreen(PocketUiState(screen=Screen.ANDROID_APPS,androidApps=listOf(app),appsLoading=false))
        }}
        composeTestRule.onNodeWithText("Example Game").assertExists()
        composeTestRule.onNodeWithText("GAMES").assertExists()
        composeTestRule.onNodeWithText("FAVOURITES").assertExists()
    }
}
