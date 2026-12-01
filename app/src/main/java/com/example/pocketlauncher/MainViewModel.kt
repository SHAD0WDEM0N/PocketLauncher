package com.example.pocketlauncher

import android.view.KeyEvent
import androidx.lifecycle.ViewModel
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.input.PocketInputMapper
import com.example.pocketlauncher.ui.home.sampleSystems
import com.example.pocketlauncher.ui.input.ButtonEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class Screen { HOME, SETTINGS, INPUT_TEST, DETAILS }
data class PocketUiState(
    val screen: Screen = Screen.HOME,
    val menuIndex: Int = 0,
    val systemIndex: Int = 0,
    val settingsIndex: Int = 0,
    val engineReady: Boolean = false,
    val inputEvents: List<ButtonEvent> = emptyList(),
    val currentlyHeld: Set<PocketButton> = emptySet(),
)
class MainViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(PocketUiState())
    val uiState: StateFlow<PocketUiState> = _uiState.asStateFlow()

    fun onKeyEvent(event: KeyEvent, pressed: Boolean): Boolean {
        val button = PocketInputMapper.map(event) ?: return false
        if (pressed && event.repeatCount > 0 && button !in listOf(PocketButton.LEFT, PocketButton.RIGHT, PocketButton.UP, PocketButton.DOWN)) return true
        return onButton(button, pressed, event.keyCode)
    }

    fun onButton(button: PocketButton, pressed: Boolean = true, keyCode: Int? = null): Boolean {
        if (_uiState.value.screen == Screen.INPUT_TEST) {
            _uiState.update { s ->
                s.copy(currentlyHeld = if (pressed) s.currentlyHeld + button else s.currentlyHeld - button,
                    inputEvents = (s.inputEvents + ButtonEvent(button, pressed, keyCode = keyCode)).takeLast(100))
            }
        }
        if (!pressed) return true
        _uiState.update { s ->
            when (s.screen) {
                Screen.HOME -> when (button) {
                    PocketButton.LEFT -> s.copy(menuIndex = Math.floorMod(s.menuIndex - 1, sampleSystems[s.systemIndex].games.size))
                    PocketButton.RIGHT -> s.copy(menuIndex = (s.menuIndex + 1) % sampleSystems[s.systemIndex].games.size)
                    PocketButton.L1, PocketButton.UP -> s.copy(systemIndex = Math.floorMod(s.systemIndex - 1, sampleSystems.size), menuIndex = 0)
                    PocketButton.R1, PocketButton.DOWN -> s.copy(systemIndex = (s.systemIndex + 1) % sampleSystems.size, menuIndex = 0)
                    PocketButton.A, PocketButton.X -> s.copy(screen = Screen.DETAILS)
                    PocketButton.START, PocketButton.MENU, PocketButton.Y -> s.copy(screen = Screen.SETTINGS, settingsIndex = 0)
                    else -> s
                }
                Screen.SETTINGS -> when (button) {
                    PocketButton.UP, PocketButton.DOWN, PocketButton.LEFT, PocketButton.RIGHT -> s.copy(settingsIndex = 1 - s.settingsIndex)
                    PocketButton.A -> if (s.settingsIndex == 0) s.copy(screen = Screen.INPUT_TEST, currentlyHeld = emptySet(), inputEvents = emptyList()) else s.copy(screen = Screen.HOME)
                    PocketButton.B, PocketButton.START -> s.copy(screen = Screen.HOME)
                    else -> s
                }
                Screen.INPUT_TEST -> if (button == PocketButton.B) s.copy(screen = Screen.SETTINGS, currentlyHeld = emptySet()) else s
                Screen.DETAILS -> if (button == PocketButton.B) s.copy(screen = Screen.HOME) else s
            }
        }
        return true
    }

    fun onEngineReady() { _uiState.update { it.copy(engineReady = true) } }
    fun clearHeld() { _uiState.update { it.copy(currentlyHeld = emptySet()) } }
}
