package com.example.pocketlauncher.audio

import com.example.pocketlauncher.PocketUiState

/** Which menu sound a state change deserves. Background refreshes stay silent. */
enum class MenuCue {
    MOVE, SELECT;

    companion object {
        private fun focus(s:PocketUiState)=listOf(s.dashboardItem,s.dashboardPinnedId,s.systemIndex,s.menuIndex,
            s.settingsIndex,s.appearanceIndex,s.appTab,s.appIndex,s.quickSelectedId)

        fun between(old:PocketUiState,new:PocketUiState):MenuCue?=when{
            old.systems!==new.systems||old.androidApps!==new.androidApps->null
            old.screen!=new.screen->SELECT
            focus(old)!=focus(new)->MOVE
            else->null
        }
    }
}
