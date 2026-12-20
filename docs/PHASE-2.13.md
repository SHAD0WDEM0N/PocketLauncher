# Phase 2.13 — Personalisation (0.23.0)

Base: stable Phase 2.12.2 (0.22.2). Development branch only.

- Home retains three full-size cards per resting carousel viewport. Recently played is shown by default and remains capped to five entries.
- Games & Apps: select an app and press Y, then choose Pin to home. Alternatively use START → Personalisation → Pin application. Play Store is optional and appears only if installed and selected. Shortcuts use the installed app icon.
- Home layout can reorder standard cards and pinned apps, hide Settings and Recently played, reset order and visibility, or unpin shortcuts. Retro and Games & Apps cannot be hidden. Hidden/uninstalled apps never appear as shortcuts; a saved pin is retained until removed explicitly.
- Choose Ocean blue (previous default), Mint green, Amber, Violet or Rose. Jet Black and Pearl White remain available.
- Navigation animations can be disabled for controller-driven carousels, lists and idle inspection motion. Direct touch scroll remains natural.
- System art: nine original modern outline icons by default, with Classic pixel restoring the previous illustrations.
- All new preferences are stored separately from graphics, library, BIOS, artwork and game history. No engine, ROM, save-state, scraper or signing changes.

## KPA check
1. Confirm install and existing library, recent/resume, favourites and shader profiles.
2. Pin Play Store (if installed), launch using A; return with Android Home. Pin another app and check order and unpin.
3. Reorder cards, hide and restore Settings/Recently played; confirm mandatory cards and three-wide scrolling.
4. Compare accents on both backgrounds; switch system art style; toggle motion; check restart persistence.
5. Check basic game launch, quick menu and save/load. Native resume/border tests continue running in CI.
