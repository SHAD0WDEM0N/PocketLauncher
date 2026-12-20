package com.example.pocketlauncher

import androidx.compose.runtime.Composable
import com.example.pocketlauncher.ui.home.CollectionScreen
import com.example.pocketlauncher.ui.input.InputTestScreen

@Composable
fun MainNavigation(uiState: PocketUiState, viewModel: MainViewModel) {
    if (uiState.screen == Screen.INPUT_TEST) {
        InputTestScreen(events = uiState.inputEvents, currentlyHeld = uiState.currentlyHeld, rawInput = uiState.rawInput)
    } else {
        CollectionScreen(uiState,onDashboardChoice=viewModel::selectDashboard,onDashboardFocus=viewModel::focusDashboard,onPinnedChoice=viewModel::selectPinnedApp,onPinnedFocus=viewModel::focusPinnedApp,onAppTab=viewModel::selectAppTab,
            onOpenApp=viewModel::launchAndroidApp,onManageApp=viewModel::manageAndroidApp,onFocusApp=viewModel::focusAndroidApp,
            onQuickEntry=viewModel::openQuickEntry,onQuickFocus=viewModel::focusQuickEntry,
            onQuickSearch=viewModel::requestQuickSearch,onQuickSort=viewModel::cycleQuickSort)
    }
}
