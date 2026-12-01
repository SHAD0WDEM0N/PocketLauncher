package com.example.pocketlauncher.ui.main
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.pocketlauncher.ui.home.HomeScreen
import com.example.pocketlauncher.theme.PocketLauncherTheme
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
    @get:Rule val composeTestRule = createComposeRule()
    @Test fun baselineMenuExists() {
        composeTestRule.setContent { PocketLauncherTheme { HomeScreen(engineReady = true) } }
        listOf("Recently Played", "Game Boy", "Game Boy Color", "Game Boy Advance", "Settings", "ENGINE  READY").forEach {
            composeTestRule.onNodeWithText(it).assertExists()
        }
    }
}
