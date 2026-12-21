# Phase 2.16 — signed core replacement test update (v0.26.1, version code 60)

This is a test candidate for maintainer validation, not an official GitHub Release. Actions artifacts follow repository access rules; do not promote this build to a public release. Master and its public release remain unchanged. The signed release variant uses `com.example.pocketlauncher` and the existing permanent certificate, so it can update the installed signed app without uninstalling or rescanning. The previous v0.25.2 isolated debug APK is superseded for this maintainer test. Use only the APK inside `PocketLauncher-SIGNED-UPDATE-ARM64`; the core-source archive is not an installer. The separate debug ID remains for other development runs.

Before installation, back up supported saves in the existing app. Do not uninstall the installed app or erase app data if Android reports a conflict. The update retains existing data but replacement-core save states and battery/RTC data are isolated and do not automatically migrate. This prevents incompatible snapshots from overwriting earlier saves. Resume with a normal launch on changed systems. Unchanged cores retain their existing namespaces. The factory quick menu shortcut is now Start + Select held for 250 ms; explicit existing global and per-system settings remain intact. Restore factory default and apply global to all systems if desired.

## Integrated candidates
- SNES: bsnes-mercury Performance, pinned `79d7f9d`; upstream Android NDK ARM64 build. Local patch saves the eight callee-saved AArch64 SIMD register low halves on coroutine switches. The pinned source archive includes that correction. LLE/default accuracy behaviour retained; special-chip games may need user-supplied firmware. Shared HLE source provenance remains an explicit review item.
- Mega Drive: BlastEm, pinned `b910633`; upstream Android ARM64 target with generated CPU cores. Original full-path staged cartridge loading (including SMD) retained.
- Master System/Game Gear: Gearsystem, pinned `6827473`; upstream Android NDK target. Stage canonical .sms/.gg suffix and hand both ROM bytes and path to the core for reliable system selection.
- mGBA, FCEUmm, PCSX-ReARMed and PPSSPP unchanged. Existing OpenGL ES presentation, shaders, aspect modes and quick menu remain shared.

No original core library is bundled in this trial. State files and battery/RTC buffers for each replacement use distinct namespaces; legacy namespaces remain recognised by save backup/import but are not read by replacement cores. Do not move old state snapshots into new namespaces. Battery-save migration is deliberately deferred until we can test format compatibility per core. The permanent app ID intentionally keeps the original files on-device; only the replacement-core namespaces provide the separation.

## Device acceptance (pending)

Test Konkr Pocket Advance first, AYANEO Pocket Micro second. Record baseline performance before updating if possible; compare the same game, display mode and renderer in this signed candidate. Let each game run at least five minutes after boot. In the quick menu, enable FPS/speed and copy the tester diagnostics.

- SNES: ordinary LoROM/HiROM, PAL/NTSC and enhancement-chip games (DSP/SuperFX/SA-1 where available with lawful firmware). Check title/video, timing, audio, controls, shader, pause/resume, manual and cold-resume state, in-game save persistence.
- Mega Drive: .md/.gen/.bin/.smd, gameplay, six-button controls where appropriate, PAL/NTSC, manual/cold state and battery save with a supported game.
- SMS/Game Gear: confirm correct systems, native aspect/video, PAL/NTSC timing where applicable, buttons, audio, save states and battery-backed title.
- Re-test GB/GBC/GBA, NES, PS1 and PSP (same cores, rendering and state/controls). Compare original vs stretch on 3:2, then 16:9 device. Inspect core names in diagnostics.
- Confirm Android offers an update, the installed library/settings remain, and unchanged-core saves and states still load. Check replacement cores create fresh states and that legacy backup files remain available. Do NOT import incompatible states into new namespaces. Only test migration later with a copy of the battery save.
- Document exact regressions and measured FPS/speed. No performance equivalence is promised until hardware tests pass.

## Publication hold

The inventory lists seven development candidates; it is not an assertion that all linked code has cleared legal review. Both original non-commercial cores are removed from the trial build recipe. Licence review, particularly GPL2-only vs GPLv3 and special-chip code provenance, must be completed before the next public APK. See [CORE-ADMISSION.md](CORE-ADMISSION.md).
