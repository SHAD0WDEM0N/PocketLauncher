package com.example.pocketlauncher.ui.main
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.pocketlauncher.PocketUiState
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.ui.home.CollectionScreen
import com.example.pocketlauncher.theme.PocketLauncherTheme
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
    @get:Rule val composeTestRule = createComposeRule()
    @Test fun collectionVisible() {
        composeTestRule.setContent { PocketLauncherTheme { CollectionScreen(PocketUiState()) } }
        composeTestRule.onNodeWithText("POCKET COLLECTION").assertExists()
        composeTestRule.onNodeWithText("Game Boy").assertExists()
    }
    @Test fun settingsVisible() {
        composeTestRule.setContent { PocketLauncherTheme { CollectionScreen(PocketUiState(screen = Screen.SETTINGS)) } }
        composeTestRule.onNodeWithText("Controller diagnostics").assertExists()
    }
    @Test fun systemSelectorVisible() {
        composeTestRule.setContent { PocketLauncherTheme { CollectionScreen(PocketUiState(screen = Screen.SYSTEMS)) } }
        composeTestRule.onNodeWithText("Choose a system").assertExists()
        composeTestRule.onNodeWithText("Game Boy Color").assertExists()
    }
}
