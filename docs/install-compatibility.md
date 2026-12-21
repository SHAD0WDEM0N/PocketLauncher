# Fresh-install compatibility investigation

**Status: confirmed packaging defect; device installation failure not yet reproduced.**

The owner's AYANEO Pocket Micro reports "App not installed / package appears invalid" on a fresh installation of v0.27.1. Both GitHub signed artifacts have intact APK ZIPs and matching published SHA-256 hashes. Their CI certificate reports contain the same permanent RSA signer and verified v2/v3 signatures.

| Version | Action run | APK SHA-256 |
| --- | --- | --- |
| 0.27.1 | 50840845622 | 9368c14c876ac77b48e486fc766252e1b3fd4b402ff12013bc6ff07325d56f12 |
| 0.27.2 | 50873112604 | 46ae8415328f7f3c50f63172242fa9fbb087202ac1dbff38279f7dcaba1b9dee |

Both use com.example.pocketlauncher, ARM64 only, min SDK 26, target SDK 36; neither is a debug/test-only APK. ZIP entry data offsets are 16 KiB aligned. However, the actual ELF PT_LOAD alignment of four libraries is only 4096 bytes: libmgba_libretro.so, libppsspp_libretro.so, libpocket-engine.so, libpocket_gpu_test_libretro.so.

The fix explicitly targets 16 KiB ELF alignment with the existing NDK 27, preserves 4 KiB compatibility, and adds a fail-closed APK-level check to signing. This does not establish that the Pocket Micro has a 16 KiB kernel or that alignment accounts for its error. Runtime assumptions also need hardware testing.

Reference: https://developer.android.com/guide/practices/page-sizes

For diagnostics on the affected device (USB debugging, trusted PC):
```powershell
adb shell getprop ro.product.cpu.abilist
adb shell getprop ro.build.version.sdk
adb shell getconf PAGE_SIZE
adb install "C:\path\to\PocketLauncher-ARM64.apk"
```
Record the actual INSTALL_FAILED_* or INSTALL_PARSE_FAILED_* reason. Compare the SHA-256 of the APK on the PC with the corresponding published hash. Do not disable Play Protect. Keep the package name and permanent signer unchanged. Test fresh install and in-place upgrade separately on the actual handheld.

The validation workflow builds an unsigned APK only for CI inspection and uploads text reports, not APKs. This avoids distributing unapproved cores; no change to the public release or existing saves.

## Regression checks

Five automated fixture tests cover valid 16 KiB ELF/ZIP alignment, rejection of 4 KiB binaries, unaligned ZIP offsets, malformed ELF, and invalid segment virtual addresses. The checker also rejected all four affected binaries in both original v0.27.1 and v0.27.2 artifacts. A green CI result will establish binary alignment, not physical device installation.
