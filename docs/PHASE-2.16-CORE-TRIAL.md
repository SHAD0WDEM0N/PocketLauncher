# Phase 2.16 — restricted core replacement trial (v0.25.2, version code 59)

This branch is not a public release, and it does not alter master or replace the permanently signed v0.25.0 APK. Development app ID: `com.example.pocketlauncher.coretrial`; Android label: PocketLauncher Core Trial. Install alongside the main app, do not uninstall it or select the trial as the permanent home app. Scan a small representative set of ROMs separately. The trial's updater only exposes save backup/restore; it cannot download or install the official stable APK. No signing key is used.

## Integrated candidates
- SNES: bsnes-mercury Performance, pinned `79d7f9d`; upstream Android NDK ARM64 build. Local patch saves the eight callee-saved AArch64 SIMD register low halves on coroutine switches. The pinned source archive includes that correction. LLE/default accuracy behaviour retained; special-chip games may need user-supplied firmware. Shared HLE source provenance remains an explicit review item.
- Mega Drive: BlastEm, pinned `b910633`; upstream Android ARM64 target with generated CPU cores. Original full-path staged cartridge loading (including SMD) retained.
- Master System/Game Gear: Gearsystem, pinned `6827473`; upstream Android NDK target. Stage canonical .sms/.gg suffix and hand both ROM bytes and path to the core for reliable system selection.
- mGBA, FCEUmm, PCSX-ReARMed and PPSSPP unchanged. Existing OpenGL ES presentation, shaders, aspect modes and quick menu remain shared.

No original core library is bundled in this trial. State files and battery/RTC buffers for each replacement use distinct namespaces; legacy namespaces remain recognised by save backup/import but are not read by replacement cores. Do not move old state snapshots into new namespaces. Battery-save migration is deliberately deferred until we can test format compatibility per core. The separate app ID provides an additional boundary from the installed signed version.

## Device acceptance (pending)

Test Konkr Pocket Advance first, AYANEO Pocket Micro second. Compare the same game, display mode and renderer in the signed baseline vs trial. Let each game run at least five minutes after boot. In the quick menu, enable FPS/speed and copy the tester diagnostics.

- SNES: ordinary LoROM/HiROM, PAL/NTSC and enhancement-chip games (DSP/SuperFX/SA-1 where available with lawful firmware). Check title/video, timing, audio, controls, shader, pause/resume, manual and cold-resume state, in-game save persistence.
- Mega Drive: .md/.gen/.bin/.smd, gameplay, six-button controls where appropriate, PAL/NTSC, manual/cold state and battery save with a supported game.
- SMS/Game Gear: confirm correct systems, native aspect/video, PAL/NTSC timing where applicable, buttons, audio, save states and battery-backed title.
- Re-test GB/GBC/GBA, NES, PS1 and PSP (same cores, rendering and state/controls). Compare original vs stretch on 3:2, then 16:9 device. Inspect core names in diagnostics.
- Confirm stable app launches, existing library/settings and saves remain untouched. Do NOT import incompatible states into the trial. Only test migration later with a copy of the battery save.
- Document exact regressions and measured FPS/speed. No performance equivalence is promised until hardware tests pass.

## Publication hold

The inventory lists seven development candidates; it is not an assertion that all linked code has cleared legal review. Both original non-commercial cores are removed from the trial build recipe. Licence review, particularly GPL2-only vs GPLv3 and special-chip code provenance, must be completed before the next public APK. See [CORE-ADMISSION.md](CORE-ADMISSION.md).
