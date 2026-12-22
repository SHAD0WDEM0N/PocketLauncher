# N64 integration — experimental, redistribution not approved

Base: signed Dreamcast CDI candidate v0.27.2. This branch adds the N64 host integration, not a public release. Master and the previously tested signed APK remain unchanged.

## Core admission
Mupen64Plus-Next pinned at `8623e490a8773fcb6c10f424cebbdb0ac44e88ea`. ARM64, NDK 27, GLES3 GLideN64, HLE RSP, AArch64 dynarec, no Vulkan/ParaLLEl/Angrylion. Source probe succeeded (Actions run 50883329014); the report examined linked symbols, compile dependencies, selected flags, and notice files. No linked prebuilt archives were detected. Actual upstream source contains GPL-2-era notices and GPL-3-era components (including xBRZ and Android GraphicBuffer). The upstream info/documentation differs on the declared GPL version. Open source alone does not resolve GPL version compatibility. Do not publish or merge this branch until the actual selected linked sources, licence grants and complete corresponding source obligations are resolved. Normal core-inventory admission intentionally still fails because this candidate is not admitted.

## Integration scope
- Cartridge formats: z64, v64, n64. Header magic, bounded 4 KiB to 64 MiB read, word-order normalization and canonical SHA-1/CRC. No rewriting the user's SD card ROM.
- GLES GPU renderer, 4:3 default, 1x–4x internal resolution (relaunch); whole-screen/stretch settings remain per platform.
- Per-system controls, A/B labels, Z trigger, L/R and C buttons, left/right analogue axes. Default Start+Select shortcut inherits the global setting; no changes to other platforms.
- SRAM/EEPROM/FlashRAM/Controller Pak backing memory stored in the N64-specific namespace; manual save slots supported by the host. Saved slots and the automatic state written on a confirmed exit can be resumed from Quick Access (awaiting physical-device testing).
- Cartridge only; no 64DD, Transfer Pak, archived ROMs or multiplayer in this phase. No commercial ROMs or BIOS included.

## Local personal testing only
On a Linux build host with Java 17, Android SDK 36/build-tools 36.0.0, NDK 27.0.12077973, CMake 3.22.1 and network access, check out this research branch and run:
```bash
bash scripts/build_mgba_android.sh
bash scripts/build_console_cores_android.sh
bash scripts/build_ppsspp_android.sh
bash scripts/build_flycast_android.sh
bash scripts/probe_n64_android.sh --local-private-build
./gradlew testDebugUnitTest assembleRelease --no-daemon
```
For a same-app test, zip-align the unsigned release and sign locally with the existing PocketLauncher PKCS12 key, alias pocketlauncher, and verify the signing certificate fingerprint against the existing official APK before installing over it. Keep credentials and APK on your own device. Do not run the normal release workflow, upload this APK, or share it externally. Backup existing data before any experimental installation. The public verification workflow only uploads the review report (no APK or core).
 
## Device acceptance (not yet verified)
Konkr Pocket Advance: scan each N64 byte order, boot two or more legally obtained games, inspect graphics/FPS/audio, analog controls & C buttons, remap a button, open Start+Select quick menu, manual state save/load, in-game save persistence, resolution and aspect; exit/relaunch another N64 title and check GB/GBC/GBA, SNES, NES, MD/SMS/GG, PS1, PSP and Dreamcast regressions. AYANEO Pocket S 1K and Micro remain useful extra device checks.
