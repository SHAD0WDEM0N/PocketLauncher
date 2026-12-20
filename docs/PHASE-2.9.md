# Phase 2.9 — Collector Mode (v0.19.0 development candidate)

> Historical implementation. Superseded by [Phase 2.9.1](PHASE-2.9.1.md) after KPA testing.

A physical-media presentation for the existing PocketLauncher library, not a separate emulator or an imitation of another launcher. Jet Black and Pearl White remain unchanged.

## Use
- Enter any system with games. **R2** switches between a box/jewel case and a cartridge/disc, both in the game shelf and the inspect view. The choice is stored independently for each system across app restarts. Box mode is the default.
- **A** inspects a shelf game; **A** in inspect plays it, **B** returns, D-pad/left stick rotates the model (360° horizontally), **Y** resets, **X** matches artwork, and **SELECT** favourites. R2 changes the model and resets the inspection angle, without changing the game or its history.
- Original bevelled 3D polygon meshes and generic label designs: GB, GBC (tinted shell), GBA, NES, SNES, Mega Drive, Master System, Game Gear and PS1. PS1 includes a slim jewel case and an annular disc with a real centre hole and a reflective-style reverse. Representative box/cartridge proportions are intentionally stylised, not exact regional measurements.
- Cached cover art is fitted without stretching into generic cartridge/disc previews; missing cover art gets a neutral fallback. These are cover-based label previews, not original cartridge scans. No game media/ROMs or new proprietary artwork are bundled. Existing files never change.
- Existing controller mappings, save/state formats, history, BIOS, metadata and scraping, OpenGL/Canvas gameplay profiles, themes and default home screen are untouched. No additional rendering dependency.

## KPA acceptance
1. Install the Phase 2.9 dev APK. System selector remains default; detected/pinned systems, artwork and saves are retained if the APK signer is compatible. Back up first if Android requires an uninstall.
2. Open each populated system. R2 toggles the shelf between box and media, current selection and carousel order remain unchanged. Check one-game, two-game and long shelves, wrap and rapid scrolling.
3. Inspect a game with A. Toggle R2; rotate front/back/edges, tilt and reset Y. Check all supported shells, PS1 disc hole, jewel case, label proportions; check known cover art and a game without artwork.
4. Confirm platform-specific choices (e.g. GB cartridges, GBA boxes) persist after closing/reopening. Check both Jet Black and Pearl White, small KPA screen and footer legibility. Try R2 also while online scraping.
5. Check A launch, B back, X manual scrape, SELECT favourite, recents, PS1 BIOS, saves, quick menu and gameplay graphics/audio. No gameplay renderer change is intended.

Permanent signing remains deferred. This is a development APK on dev/phase-2.9 and GitHub CI performs JVM tests and an ARM64 build; only physical-device testing can confirm animation and visual quality.
