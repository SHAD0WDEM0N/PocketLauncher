# Phase 2.5 — Sega cartridges (v0.15.0 development candidate)

## Scope
- MD: .md, .gen, .smd, and .bin with an identifiable Mega Drive cartridge header.
- SMS: .sms; GG: .gg. Sega cartridges limited to 16 MiB.
- Genesis Plus GX pinned to [51348f6](https://github.com/libretro/Genesis-Plus-GX/tree/51348f65738b0c75f4b8b4488fbc67645e3769af), built from source via the NDK.
- Real private temporary files satisfy the core's full-path and extension-based hardware selection. The existing ROM bytes are hashed for saves; no ROM files are altered.
- Separate settings for MD, SMS, GG; period/fps and aspect from the core. Existing saves, artwork, profiles and hotkeys retained.
- Sega catalog mappings for Libretro, TheGamesDB, and Twilight provider aliases. Online availability and game matching must be verified on-device.
- Three visible system cards, eight systems accessible by the same wrapping carousel.
- Sega CD, 32X, SG-1000 and compressed archives are out of scope.
- Genesis Plus GX is non-commercial only; see the bundled upstream LICENSE.txt and corresponding source archive. No ROMs or BIOS included.

## KPA acceptance checklist
- Install over previous compatible signed APK. Confirm existing games, artwork, profiles and save states.
- Rescan folder with Sega ROMs; check that SMS, GG and MD imports appear separately and unrelated .bin files are skipped.
- Boot at least two games per system; confirm video, audio, directions, face buttons, pause/start, and any needed MD extra buttons.
- Confirm PAL/NTSC speed and FPS overlay, original aspect ratio, shader intensity, Canvas fallback, fast forward, quick menu, save/load states and battery saves after restart.
- Confirm settings change only for selected platform; verify three-card carousel wraps and online scraping is cancellable without losing local imports.
