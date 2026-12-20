package com.example.pocketlauncher

import androidx.compose.runtime.Composable
import com.example.pocketlauncher.ui.home.CollectionScreen
import com.example.pocketlauncher.ui.input.InputTestScreen

@Composable
fun MainNavigation(uiState: PocketUiState, viewModel: MainViewModel) {
    if (uiState.screen == Screen.INPUT_TEST) {
        InputTestScreen(events = uiState.inputEvents, currentlyHeld = uiState.currentlyHeld, rawInput = uiState.rawInput)
    } else {
        CollectionScreen(uiState,onDashboardChoice=viewModel::selectDashboard,onAppTab=viewModel::selectAppTab,
            onOpenApp=viewModel::launchAndroidApp,onManageApp=viewModel::manageAndroidApp,onFocusApp=viewModel::focusAndroidApp,
            onQuickAccess=viewModel::openQuickAccess,onQuickCategory=viewModel::openQuickCategory,onQuickEntry=viewModel::openQuickEntry,
            onQuickFocus=viewModel::focusQuickEntry,onQuickFavourite=viewModel::toggleQuickFavourite,
            onQuickSearch=viewModel::requestQuickSearch,onQuickSort=viewModel::cycleQuickSort)
    }
}
