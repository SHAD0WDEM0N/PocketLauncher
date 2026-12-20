# Phase 2.10 — Home dashboard and Android collection (v0.20.0)

The new default screen has three controller-first destinations under the shared PocketLauncher status bar. The verified Phase 2.9.1 Retro library, case meshes, idle inspection animation and native emulation stay intact.

- **Retro:** opens the existing detected/pinned system selector. B from that selector returns to the dashboard. SELECT there still opens retro history/favourites.
- **Games & Apps:** a four-column, scrollable grid of normal Android launcher activities in the current profile. Own PocketLauncher activity is excluded; icons and labels come from installed applications. Activities are distinguished by stable component ID, including legitimate launcher aliases. Package visibility is restricted to launcher activities rather than querying all installed packages.
- **Settings:** opens Android's actual native Settings activity. START on the dashboard and Android-app grid still opens PocketLauncher's own settings; B returns to its origin.
- D-pad/left stick browses tiles, L1/R1 switch All, Games, Apps, Favourites and Hidden, A opens an actual app, X favourites it, Y opens management (favourite, hide/show, mark game/app, reset category) and B returns Home. Touch taps open; long-press a tile manages it. Games use Android category/legacy game flag with manual correction when needed. Hidden entries are recoverable via Hidden; nothing is disabled/uninstalled.
- App catalogue refreshes on opening, foreground resume and package additions/removals/updates; enumeration and lazy icon rendering are off the UI thread. Preference sets persist separately from all retro history/settings/save data. Native launch dispatch is independent of ongoing ROM enrichment.
- Returning to PocketLauncher from a native app/settings resets to the dashboard (as app reopen did previously). Native applications run externally under Android, not the libretro host; Android task/Back behaviour varies by app. Phase 2.11 will request Android's default Home role after the dashboard is verified. This build does not replace the system launcher or change default app selection.
- Jet Black/Pearl White apply to both new screens; no gameplay renderer or core changes.

## KPA acceptance
1. Install v0.20.0, open/close/reopen and confirm three dashboard cards. Check both themes, text legibility, D-pad/stick, A and B, START launcher settings (even without imported ROMs).
2. Retro opens the existing system selection. Browse, inspect, play/save, return and verify art/history and the gentle box animation. B from systems returns dashboard. During online scraping, navigate to Games & Apps and open a native app.
3. Games & Apps shows installed launchable apps and games with native icons; excludes PocketLauncher itself. L1/R1 filters; D-pad wraps horizontally and vertically, scrolls long libraries. Select an app with A (or touch) and check actual app launch, then return. 
4. X favourite and check Favourites filter; Y hide and recover in Hidden, correct a game's category and restore automatic mode. Restart and verify preferences. Install/remove/update an Android app and check refresh, including one removed while selected.
5. Select Settings dashboard card: verify actual Android Settings opens. Return to dashboard. START opens PocketLauncher Settings separately. Check quick menu, BIOS, existing game data, and scraping again.

Permanent signing remains deferred; back up saves before uninstalling if Android rejects a debug APK upgrade. Phase 2.9.1 is retained on its own verified branch.
