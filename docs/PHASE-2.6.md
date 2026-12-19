# Phase 2.6 — PlayStation (v0.16.0 development candidate)

## Scope
- PCSX-ReARMed at e18c57469424764a191275868fa292da5899cb42, built from pinned source for ARM64 via the upstream Android build.
- CHD, PS1 PBP, BIN/IMG tracks with CUE, and M3U playlists referencing those formats. M3U references may use nested folders but cannot escape the playlist directory. Bare BIN is not imported as a PS1 disc. Other systems' CHD/CUE can be ambiguous; keep only PS1 optical images in scanned folders.
- CUE/BINARY and M3U references are resolved inside the selected SAF tree, rewritten to safe staged filenames and copied to private cache via bounded streaming (up to 16 GiB per title; enough free internal space is required). Stage is removed on game exit. No whole discs are loaded in JVM memory. No ROM files are altered.
- A PS1 save identity uses the filename, file size, first 64 KiB of data and validated descriptor layout; it is not a Redump content checksum. Moving the library without renaming disc files retains identity; renaming/repacking can change it. Playlist components share one game card/state namespace when launched from that playlist.
- Settings > PlayStation BIOS imports user-owned verified SCPH-5500/5501/5502/1001 dumps, with checksum verification. HLE fallback is available but may be incompatible. No BIOS/ROM bundled.
- Quick menu > Controls toggles Digital pad or DualShock, with analogue sticks and L3/R3; no rumble yet. DualShock setting is per platform. Quick menu > Disc switch is shown for multi-disc titles.
- Virtual card 1 is per library game, persisted through the existing battery save pipeline; slot 2 is shared across PS1 games. Both are included in save backup. Save states use a pinned core namespace.
- Original graphics/overlays, quick menu, fast forward and save features retained; nine systems through existing three-card carousel. PS1 Redump name matching and box art providers configured; provider results are not guaranteed.

## KPA acceptance
1. Install v0.16.0 and confirm existing games, saves and settings.
2. Select Settings > PlayStation BIOS and import an owned verified BIOS; check detection.
3. Rescan a PS1 folder containing CHD, PBP and multi-track BIN/CUE; check correct counts and artwork.
4. Boot NTSC and PAL games; check speed, FPS, audio, aspect ratio, shaders and Canvas fallback.
5. Check Digital pad, DualShock sticks and L3/R3, quick menu and persistence of graphics/controls.
6. Save in-game, exit to collection, relaunch; check card 1 and card 2. Save/load states, fast forward.
7. Launch an M3U multi-disc game; switch discs in quick menu, confirm in-game prompt and state restore.
8. Cancel disc preparation and confirm no partial staging files remain. Regression-test at least one Nintendo and one Sega title.

PCSX-ReARMed is GPL-licensed; its upstream COPYING and corresponding pinned sources are included in CI artifacts. Review the combined app/core licensing before public distribution. Sega and Snes9x non-commercial licenses still apply.
