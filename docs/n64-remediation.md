# Phase 2.18 — commercial-use licensing remediation

No signed or publicly distributed N64 APK is authorized by this engineering trial. Owner requested a single signed APK only after a commercial-compatible core is ready. The existing signed app identity and signing certificate must be preserved.

## Preferred GLES3 configuration
Pinned Mupen64Plus-Next: 8623e490a8773fcb6c10f424cebbdb0ac44e88ea.
The upstream root/GLideN64 declare GPLv2; the known conflicting xBRZ implementation and its headers (GPLv3 with MAME-specific exception) and legacy GraphicBuffer PrivateApi code/headers (GPLv3+) are now removed from the build. The Android 26+ public buffer path is retained; no loss of ordinary GLES3 GPU rendering, N64 HLE RSP, AArch64 dynarec, or internal-resolution options is intended. xBRZ texture enhancement is disabled, and stale options map to none.

The patch requires exact source anchors, preserves upstream notices, records the applied diff, rejects excluded sources/headers in compiler dependency lists and linked objects, and emits hashes and licence evidence for the actual selected inputs. Never waive these checks simply to make a build pass.

Still pending: full file-level grant/dependency/asset review, including the GPLv2-only versus later LGPL/GPL notices in inherited GLideN64 code; corresponding source and patch availability; compatibility with the launcher and existing core terms. This is not legal clearance. The existing public-release admission gate remains intact.

## Independently licensed fallback
emuforge/n64emu (distinct from the similarly named Libretro n64emu): https://github.com/emuforge/n64emu/tree/5245826f5be908b0fb9e9d9ae6583945d216f9ff
- Root MPL-2.0; attributed ported components MIT, ISC, BSD-2-Clause; cargo-deny allowlist excludes GPL/LGPL dependencies. Upstream describes original implementation with documented ports and no Nintendo firmware dumps.
- Includes an upstream Libretro adapter, Vulkan 1.1 rendering, save states, standard cartridge formats, and Android support. Its Libretro adapter reads frames back into XRGB8888, so it would need PocketLauncher's software-frame presentation bridge, not the Mupen GLES context bridge. Rendering internally remains GPU-driven where supported. ARM64 CPU dynarec is not yet supported (fast dynarec is x86-64 Unix); on handhelds this may be slower.
- Pin forge dependencies at 9a49aa96e80d63b17812534e32d61b8567406c26, audit Android-target actual cargo graph and embedded assets, compile and benchmark privately before admission. MPL allows commercial redistribution with source/notice obligations; no final binary approval implied.
- Ares ISC and Gopher64 GPLv3 remain alternatives if GLES route cannot be cleared.

## One APK for the handheld range
Konkr Pocket Advance, AYANEO Pocket Micro, AYANEO Pocket S 1K and Retroid Pocket G2: target arm64-v8a, Android API 26+, same package and permanent signer, 4/16 KiB native memory-page compatibility. The separate install-compatibility validation must pass and be incorporated. Device-specific APKs, debug package IDs and signing-key rotations are not the approach.

Test fresh installation and upgrade independently (including Pocket Micro's v0.27.1 invalid-package failure), and N64 GPU/audio/controls/save states/performance on actual devices before public release. No installer error is assumed to be fixed solely by ELF alignment.
