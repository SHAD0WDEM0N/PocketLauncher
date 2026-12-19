# PocketLauncher Phase 2.4 — v0.14.0
Development candidate, following KPA verification of Phase 2.3 (23/23). The verified 0.13.0 branch is unchanged.

- Three built-in pinned ARM64 Libretro cores: mGBA (unchanged), FCEUmm (NES), Snes9x (SNES).
- Local uncompressed .nes, .sfc and .smc ROMs; NES magic validation and SNES header/extension detection. No ROMs bundled. FDS, archives, multiplayer and special peripherals are not part of this phase.
- Explicit predefined core routing. FCEUmm needs a real path; a temporary private cache file is removed after the session. Other cores receive bytes as before.
- Independent display, shortcut and face-button mapping presets for all five platforms. Physical quick-menu chords are unchanged.
- Per-core pinned state namespace; original mGBA battery files and state paths retained. Backup allowlist extended.
- NES/SNES Libretro and TheGamesDB mapping and Twilight slug matching; actual network provider coverage needs device testing.
- GPU/Canvas renderer and audio pipeline retained.

## Core licensing
FCEUmm redistributes under its upstream license (see bundled Copying, NTSC license and pinned source link). Snes9x is **non-commercial use only**, not a permissively licensed commercial core. This is a non-commercial development build. See the bundled Snes9x license before any distribution; obtain appropriate rights or select an alternative before commercial use. Pinned source and build instructions are available alongside the APK.

## KPA checklist
1. Scan an existing directory with GB/GBC/GBA and NES/SNES games; five collections, original art / data intact.
2. NES: boot, audio, D-pad, A/B, Start/Select, return to launcher; battery-backed game and ten state slots.
3. SNES: boot, audio, D-pad, A/B/X/Y, shoulders, Start/Select; battery save, states, fast forward.
4. Switch repeatedly between all three cores; verify no black screen, crash, audio bleed or save crossover.
5. Verify GPU / Canvas, all shaders, original/integer/stretch and shader intensity; profiles and shortcuts persist independently.
6. Quick menu Left+B; change face-button preset, close/reopen, confirm shortcut is still physical Left+B.
7. Rescan and scrape NES/SNES artwork; verify old artwork retained. Export/import old and new save paths (without overwriting existing saves).
8. Signed update requires the original permanent key and matching installed certificate; do not uninstall without verified backups.
