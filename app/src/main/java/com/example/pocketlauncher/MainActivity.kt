package com.example.pocketlauncher

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.InputDevice
import android.os.Handler
import android.os.Looper
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.input.StickDirection
import com.example.pocketlauncher.ui.home.sampleSystems
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.pocketlauncher.theme.PocketLauncherTheme

/**
 * MainActivity — single-activity host for PocketLauncher.
 *
 * Responsibilities:
 *   1. Full-screen immersive mode (edge-to-edge, no system chrome).
 *   2. Route all hardware [KeyEvent]s through [MainViewModel.onKeyEvent].
 *   3. Host the Compose navigation graph.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val stickHandler = Handler(Looper.getMainLooper())
    private var stickButton: PocketButton? = null
    private var stickDevice = -1
    private val repeatStick = object : Runnable {
        override fun run() {
            val button = stickButton ?: return
            // Diagnostics show physical transitions rather than synthetic repeats.
            if (viewModel.uiState.value.screen != Screen.INPUT_TEST) viewModel.onButton(button)
            stickHandler.postDelayed(this, 150)
        }
    }

    private fun setStick(button: PocketButton?) {
        if (button == stickButton) return
        stickHandler.removeCallbacks(repeatStick)
        stickButton?.let { viewModel.onButton(it, false) }
        stickButton = button
        if (button != null) {
            viewModel.onButton(button)
            stickHandler.postDelayed(repeatStick, 360)
        }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_JOYSTICK) && event.action == MotionEvent.ACTION_MOVE) {
            val device = event.device
            if (stickDevice != event.deviceId) { setStick(null); stickDevice = event.deviceId }
            val deadzone = maxOf(.55f, (device?.getMotionRange(MotionEvent.AXIS_X, event.source)?.flat ?: 0f) + .1f,
                (device?.getMotionRange(MotionEvent.AXIS_Y, event.source)?.flat ?: 0f) + .1f)
            setStick(StickDirection.resolve(event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y), stickButton, deadzone))
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onPause() {
        setStick(null)
        viewModel.clearHeld()
        super.onPause()
    }

    override fun onDestroy() {
        stickHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemUI()
        if (com.example.pocketlauncher.engine.PocketEngine.getStatus() == "READY") viewModel.onEngineReady()

        val preferences = getSharedPreferences("collection_selection", MODE_PRIVATE)
        viewModel.restoreSelection(preferences.getInt("system", 0), sampleSystems.indices.map { preferences.getInt("game_" + it, 0) })
        lifecycleScope.launch {
            var previous: Pair<Int, List<Int>>? = null
            viewModel.uiState.collect { state ->
                val current = state.systemIndex to state.rememberedGames
                if (previous != current) {
                    previous = current
                    val edit = preferences.edit().putInt("system", state.systemIndex)
                    state.rememberedGames.forEachIndexed { i, game -> edit.putInt("game_" + i, game) }
                    edit.apply()
                }
            }
        }

        setContent {
            PocketLauncherTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color    = MaterialTheme.colorScheme.background,
                ) {
                    val uiState by viewModel.uiState.collectAsState()
                    MainNavigation(
                        uiState   = uiState,
                        viewModel = viewModel,
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Controller input — all raw KeyEvents flow here before Compose sees them
    // -------------------------------------------------------------------------

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN || event.action == KeyEvent.ACTION_UP) {
            if (viewModel.onKeyEvent(event, event.action == KeyEvent.ACTION_DOWN)) return true
        }
        return super.dispatchKeyEvent(event)
    }

    // -------------------------------------------------------------------------
    // Immersive full-screen — critical for a launcher / console feel
    // -------------------------------------------------------------------------

    private fun hideSystemUI() {
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
            or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUI() else { setStick(null); viewModel.clearHeld() }
    }
}
