# Licensing inventory — public beta preparation

Publicly visible source is not, by itself, a complete licence grant. PocketLauncher is intended to remain an openly developed project; earlier documentation described GPL-3.0 as the intended launcher licence. The root licence file and combined distribution terms still need review. This document records known dependencies; it is not a new licence or a legal determination that the combined APK is cleared for distribution.

## Launcher licence and source header check (2026-12-22)

PocketLauncher's own source is licensed under the GNU GPL, version 3 or (at your option) any later version. See the root [LICENSE](../LICENSE). Third-party components keep their own licences. **This is not clearance for public APK distribution, and it is not legal advice.**

A text search of the pinned core sources found that the earlier non-commercial cores (Snes9x, Genesis Plus GX) are no longer built. It was not a file-by-file audit of every linked dependency. Open points before a public release:

- PPSSPP: several compiled headers say "version 2.0" without "or later" (for example `Common/ArmEmitter.cpp`, `Common/CPUDetect.cpp`, `Core/ELF/PrxDecrypter.h`), while the README says "GPL 2.0 (and later)". PPSSPP also compiles GPLv3 xBRZ. Confirm the intended grant with upstream.
- PPSSPP reply received 2026-12-22 (relayed by the project owner), on the version 2.0 header question: "I believe so yes. PPSSPP is a bit of a mix of GPL2+ and GPL3+ but so far I haven't heard any objections. You must of course release the source to your combined emulator, if that's what you're doing and not just a frontend." PocketLauncher loads cores in-process, so treat it as a combined program: give everyone who receives an APK the complete corresponding source (launcher, cores, patches, build scripts). This is encouraging, not a formal grant from every contributor. Keep the original message.
- Mupen64Plus-Next (N64) reply received 2026-12-22 from maintainer [m4xw](https://github.com/m4xw), relayed by the project owner: it is GPL 2+, and an early GPL 3.0+ attribution was wrong and has been fixed. GPL 2 or later is compatible with this launcher's GPL-3.0-or-later. GLideN64's grant still needs confirming with its author. Keep the original message.
- bsnes-mercury: GPLv3. Confirm provenance of the DSP3/DSP4/ST0010 code shared with Snes9x authors.
- bsnes-mercury reply received 2026-12-22, relayed by the project owner: "The code is taken from older versions of bsnes, from before the chips were dumped and switched to LLE+dump." This explains the origin but does not state a licence grant. At the pinned commit, `dsp3emu.c`, `dsp4emu.c` and `st0010/opcodes.cpp` carry copyright lines for contributors beyond byuu. Still open: did they agree to GPL distribution? Owner decided on 2026-12-22 to remove it: the next build applies `scripts/patch_bsnes_hle.py` (inert stubs). PocketLauncher runs these chips by low-level emulation from user-supplied firmware (the core default `bsnes_chip_hle=LLE` is never changed), so the removed code was not being executed. Cx4 high-level emulation (`sfc/chip/cx4`) was removed the same way. Builds up to v0.28.0 still contain it. Related and still unreviewed: `sfc/chip/cx4/cx4.cpp` (Mega Man X2/X3) credits "anomie, Overload, zsKnight, Nach, byuu". Keep the original message.
- Follow-up on 2026-12-22 from contributor hizzlekizzle in libretro/bsnes-mercury, shown by the project owner: "According to byuu/Near, all of bsnes' code was their own copyright. If a rightsholder disagrees, they're welcome to challenge that." and "Note: none of this should be construed as legal advice." This is byuu's claim as reported; no grant from the other named authors was produced. The chip code stays removed from v0.29.0 onward.
- Flycast: compiles GPLv3 xBRZ; review the remaining bundled dependencies.
- Confirm that complete corresponding source, including patches, stays available for every distributed APK. CI artifacts expire after 30 days.

## GameCube (Dolphin), added in v0.31.0

Pinned [libretro/dolphin](https://github.com/libretro/dolphin/tree/e322f66d9cca0396cdfa540878f6bac3beb0d1c5), GPL-2.0-or-later with bundled components under their own terms. Only GameCube is offered. `scripts/patch_dolphin_gamecube.py` zeroes the Wii common keys and SD key before compiling, and the build fails if they appear in the library. No GameCube BIOS or game is bundled. The source archive is made from the patched tree. Bundled third-party code has not been audited file by file.

## Previously signed v0.25.0 emulator components (historical)

| Component | Licence material / restrictions | Exact pinned source |
| --- | --- | --- |
| mGBA | MPL-2.0 (see upstream LICENSE). | [Source](https://github.com/mgba-emu/mgba/tree/26b7884bc25a5933960f3cdcd98bac1ae14d42e2) |
| FCEUmm | GNU GPL version 2 licence text and additional component notices. | [Licence](https://github.com/libretro/libretro-fceumm/blob/fb919fb6fa881aaa6279b765d480220579e5c606/Copying) |
| Snes9x | Custom non-commercial terms; source-available, not an unrestricted open-source licence. | [Licence](https://github.com/libretro/snes9x/blob/af870e0e46e02c64818d02db221040cc06d4aafc/LICENSE) |
| Genesis Plus GX | Custom non-commercial terms and source obligations for modifications. | [Licence](https://github.com/libretro/Genesis-Plus-GX/blob/51348f65738b0c75f4b8b4488fbc67645e3769af/LICENSE.txt) |
| PCSX-ReARMed | GNU GPL version 2 licence text and additional dependency notices. | [Licence](https://github.com/libretro/pcsx_rearmed/blob/e18c57469424764a191275868fa292da5899cb42/COPYING) |
| PPSSPP | GPL-family terms and included third-party notices; see upstream and submodules, including the local state bridge. | [Licence](https://github.com/hrydgard/ppsspp/blob/e49c0bd8836a8a8f678565357773386f1174d3f5/LICENSE.TXT) |

The upstream source repositories, build recipes and exact revisions are recorded in the build scripts. Version 2 GPL text alone does not determine whether a particular source file is GPL-2.0-only or GPL-2.0-or-later; review source headers and exceptions. The non-commercial terms of Snes9x and Genesis Plus GX are not equivalent to OSI-approved open source (see the [Open Source Definition](https://opensource.org/osd)).

## Phase 2.16 review (2026-12-21)

**Public combined APK release remains blocked by licence compatibility questions.** The exact pinned source and selected primary source headers were checked, not just repository labels. Earlier v0.25.0 signed artifact remains the internal test candidate; this review does not claim legal clearance.

| Component | Additional evidence | Pre-release action |
| --- | --- | --- |
| mGBA | [MPL 2.0 text](https://github.com/mgba-emu/mgba/blob/26b7884bc25a5933960f3cdcd98bac1ae14d42e2/LICENSE). MPL includes provisions for larger works and secondary licensing, subject to conditions. | Preserve covered source, notices and build recipe; check dependency headers and secondary-licence conditions. Archive exact source in CI. |
| FCEUmm | [src/fceu.c](https://github.com/libretro/libretro-fceumm/blob/fb919fb6fa881aaa6279b765d480220579e5c606/src/fceu.c) explicitly offers GPLv2 or later. | Check remaining linked code and the NTSC library. Preserve source and notices. |
| Snes9x | [Pinned licence](https://github.com/libretro/snes9x/blob/af870e0e46e02c64818d02db221040cc06d4aafc/LICENSE) restricts use/distribution to non-commercial purposes and separately describes personal-use and commercial-promotion limits. | Obtain compatible permissions from relevant rights holders or evaluate a replacement before combined distribution. Free downloads alone do not resolve GPL compatibility. |
| Genesis Plus GX | [Pinned licence](https://github.com/libretro/Genesis-Plus-GX/blob/51348f65738b0c75f4b8b4488fbc67645e3769af/LICENSE.txt) restricts commercial products/activity and imposes source and notice obligations. | Obtain compatible permissions or evaluate replacements before combined distribution. |
| PCSX-ReARMed | [frontend/libretro.c](https://github.com/libretro/pcsx_rearmed/blob/e18c57469424764a191275868fa292da5899cb42/frontend/libretro.c) explicitly offers GPLv2 or later. | Review other source headers and included dependencies/submodules, not only this file. |
| PPSSPP | [Core/Core.cpp](https://github.com/hrydgard/ppsspp/blob/e49c0bd8836a8a8f678565357773386f1174d3f5/Core/Core.cpp) explicitly offers GPLv2 or later. | Preserve the exact patched source, submodules, build recipe and runtime asset notices. Review all linked dependencies and firmware-like assets. |

The native host uses in-process dynamic loading and core callbacks/data structures; treating the cores as entirely independent works simply because they are separate shared libraries is not a safe assumption. The [FSF GPL FAQ on plug-ins](https://www.gnu.org/licenses/gpl-faq.html#GPLPlugins) explains the FSF's interpretation of this boundary. A GPL-3.0 launcher licence is a possible direction, not a compatibility conclusion about the entire APK. A proper licence review should confirm the rights and terms in all compiled components, or obtain specialised legal advice.

### Libretro API and core licences

[Libretro's licence guidance](https://docs.libretro.com/development/licenses/) distinguishes the MIT-licensed API from individual core licences. A core implementing the API is not necessarily MIT-licensed or unrestricted. Its table lists Snes9x (including older variants), Genesis Plus GX and PicoDrive as non-commercial. Switching to an older Snes9x core or PicoDrive is therefore not a licensing solution. Keeping the combined launcher free of charge does not by itself establish compatibility with GPL terms.

### Replacement candidates (development integration)

The following are development candidates. The core trial branch attempts integration of all three; successful builds, device tests and legal review are separate requirements. Preserve the unified in-process Libretro experience; users should not need separate emulator apps.

| Platform | Proposed candidate | Evidence inspected |
| --- | --- | --- |
| SNES | bsnes-mercury (performance profile first; balanced/accuracy optional) | [Pinned source](https://github.com/libretro/bsnes-mercury/tree/79d7f9de218b6ffa65a80bbdc5828532bc239232), GPLv3 licence text, Android NDK target under target-libretro/jni, AArch64 libco implementation, serialization and battery-save API. |
| Mega Drive / Genesis | BlastEm | [Pinned Libretro source](https://github.com/libretro/blastem/tree/b910633a2564a167939891c1c66b8b8de0c6f22f), GPLv3 COPYING, Makefile.libretro explicitly supports android-arm64 and selects NEW_CORE=1 for the generated CPU implementations. Serialization and Genesis SRAM support are present. |
| Master System / Game Gear | Gearsystem | [Pinned source](https://github.com/drhelius/Gearsystem/tree/68274737200a1a1af361c74a433731edc3bd6dad), GPLv3 licence text, platforms/libretro/jni Android NDK build, .sms/.gg support, serialization and save memory accessors in platforms/libretro/libretro.cpp. Build only the Libretro target and audit its dependency inputs. |

BlastEm also advertises Master System and Game Gear support, but its examined Libretro save-memory accessor appears focused on Genesis storage. Do not assume 8-bit battery save persistence without separate runtime testing. Gearsystem is the proposed first trial for those systems.

SNES fallback options include [Mesen-S](https://github.com/libretro/mesen-s/tree/9e4fdeb9b336470bc96beb8765b2e79c86a2da1e) (GPLv3 licence text, Android NDK target) and [modern bsnes](https://github.com/libretro/bsnes/tree/63ee22f7af8f5d1ada295c2c98fd7bf261fa62a7) (Android NDK target; review individual component licences). All candidates still require complete dependency and source-licence review.

### Proposed implementation and acceptance order

1. Trial bsnes-mercury performance on the isolated development branch. Confirm actual ARM64 compilation, runtime loading, game speed, audio, inputs, OpenGL presentation, shaders, aspect modes, quick menu, reset, save-state round-trip and battery-save persistence.
2. Trial BlastEm for Mega Drive, then Gearsystem for Master System/Game Gear with the same checks.
3. Maintain the original core-specific save-state namespaces and preserve all existing user data. Never assume switch-compatible serialized states. Back up and test battery save migration with copies before enabling any automatic migration.
4. Test the Konkr Pocket Advance and AYANEO Pocket Micro, then the other planned devices. No full-speed or APK compatibility claim can be made until device tests pass.
5. Review the final combination of exact source revisions, dependency licences, runtime assets and source-distribution obligations before choosing and publishing the launcher licence or a public combined APK.

The v0.25.0 signed master build and signing credentials are unchanged. The trial replaces both restricted cores in its proposed APK inventory. The replacement namespaces prevent legacy save-state or battery/RTC overwrite. See [Phase 2.16 core trial](PHASE-2.16-CORE-TRIAL.md) and [core admission policy](CORE-ADMISSION.md).

### Distribution checklist

- [x] Record the exact source revisions selected by the build scripts.
- [x] Review selected primary file headers and the two non-commercial licences.
- [ ] Review all compiled dependencies, rights and compatibility; agree a final launcher licence with the project owner.
- [ ] Resolve the incompatible/non-commercial terms through permissions, compatible replacements or other reviewed distribution arrangements.
- [ ] Confirm corresponding source completeness and durable access, including all patches, submodules, recipes, launcher source and third-party attribution.
- [ ] Review runtime assets, font, Android dependencies and scraping terms.
- [ ] Verify the public release package against the final licensing plan.

## Before the next public APK distribution

- Verify rights for the launcher source, select a compatible licence and add the actual top-level licence text with appropriate copyright notices.
- Review GPL version compatibility, the host's in-process linking to each core, and the compatibility of non-commercial terms with the combined distribution. Do not assume that publishing source alone resolves these issues.
- Audit complete corresponding-source requirements, modifications and dependencies, and ensure required source is available for each distributed binary for the required duration. Short-lived CI artifacts alone may not be sufficient.
- Preserve upstream copyright and licence notices in the source and binary distribution; verify all bundled assets and dependencies, including fonts and emulator runtime assets.
- Do not distribute proprietary game ROMs, BIOS or user save data. Review artwork-provider terms.
- If needed, obtain permission from applicable rights holders or replace incompatible components before distributing the combined APK.

Keep public beta binary publication on hold until these checks and the Play Protect investigation are resolved. This does not prevent sharing the development repository or inviting factual compatibility feedback.

## Official identity

Keep the permanent release signing key private. Official APKs should come from the project's own GitHub releases and be verified against their published checksum and certificate. A fork is not automatically an official release; source licences do not transfer the project's signing identity or automatically grant trademark rights.

## PC Engine, Neo Geo Pocket and WonderSwan (Mednafen-derived cores)

| System | Pinned source | Declared licence | Still to check |
| --- | --- | --- | --- |
| PC Engine | [libretro/beetle-pce-fast-libretro](https://github.com/libretro/beetle-pce-fast-libretro/tree/2e08e70fdb558ad865b738d48ffab5b03c4716e7) | GPL-2.0 text; sampled headers say version 2 or later | CD support code (libchdr, lzma, tremor, zlib) file by file |
| Neo Geo Pocket / Color | [libretro/beetle-ngp-libretro](https://github.com/libretro/beetle-ngp-libretro/tree/a50d5ac288a81f2104ddf43195a4efdd15c72227) | GPL-2.0 text; sampled headers say version 2 or later | Z80 and TLCS-900h sources. Local change: `scripts/patch_ngp_save.py` |
| WonderSwan / Color | [libretro/beetle-wswan-libretro](https://github.com/libretro/beetle-wswan-libretro/tree/4b01295838ea89e3f1355bbe4cb5cf98aa6108cd) | GPL-2.0 text; sampled headers say version 2 or later | CPU core and sound sources |

No BIOS or game is bundled. All three are marked `candidate` in `core-inventory.json`, which blocks a public release until reviewed.


## Nintendo DS (melonDS DS)

[JesseTG/melonds-ds](https://github.com/JesseTG/melonds-ds/tree/f394adbacb5722ee97c1b37c8064da9a25818310) is GPL-3.0 and is built with melonDS pinned to commit `16f127dbb587a73371827ce79689c5d237c4b59b`. It uses melonDS's replacement BIOS and firmware, so no Nintendo files are bundled or needed. The sources of its compiled-in dependencies are archived with each signed build.

This is a first-pass check of the licence file, not a full review. The dependencies (melonDS, libslirp, fmt, zlib, glm, libretro-common and others) still need checking one by one before a public release.

## Sega Saturn (YabaSanshiro)

The [`yabasanshiro` branch of libretro/yabause](https://github.com/libretro/yabause/tree/848ad362e946dee15ff6f9fa66a61366913eda8e) is GPL-2.0-or-later going by the source headers sampled. No Saturn BIOS is bundled; users import their own. This is a first-pass check, not a full review of its bundled parts.
