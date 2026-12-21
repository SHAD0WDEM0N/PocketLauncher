# Licensing inventory — public beta preparation

Publicly visible source is not, by itself, a complete licence grant. PocketLauncher is intended to remain an openly developed project; earlier documentation described GPL-3.0 as the intended launcher licence. The root licence file and combined distribution terms still need review. This document records known dependencies; it is not a new licence or a legal determination that the combined APK is cleared for distribution.

## Integrated emulator components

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

### Replacement candidates to evaluate (not implemented)

- **SNES:** [bsnes](https://github.com/libretro/libretro-core-info/blob/master/bsnes_libretro.info), described by Libretro as GPLv3. Test ARM64 availability, performance, game compatibility and required firmware before considering migration.
- **Sega Mega Drive / Master System / Game Gear:** [BlastEm](https://github.com/libretro/libretro-core-info/blob/master/blastem_libretro.info), described by Libretro as GPLv3 and covering those cartridge systems; [Gearsystem](https://github.com/drhelius/Gearsystem/blob/master/LICENSE) (GPLv3 licence text) can be evaluated separately for 8-bit Sega platforms. Verify actual code/dependency licences, Android build support and save behaviour. Neither is approved or integrated here.

A core replacement is not an automatic drop-in for existing save states. Preserve the existing test candidate and state namespaces, test battery save compatibility/migration and do not silently reinterpret incompatible snapshots. No cores, pinned revisions or save formats have changed in Phase 2.16.

### Distribution checklist

- [x] Record the exact source revisions selected by the build scripts.
- [x] Review selected primary file headers and the two non-commercial licences.
- [ ] Review all compiled dependencies, rights and compatibility; agree a final launcher licence with the project owner.
- [ ] Resolve the incompatible/non-commercial terms through permissions, compatible replacements or other reviewed distribution arrangements.
- [ ] Confirm corresponding source completeness and durable access, including all patches, submodules, recipes, launcher source and third-party attribution.
- [ ] Review runtime assets, font, Android dependencies and scraping terms.
- [ ] Verify the public release package against the final licensing plan.

## Before the first public APK

- Verify rights for the launcher source, select a compatible licence and add the actual top-level licence text with appropriate copyright notices.
- Review GPL version compatibility, the host's in-process linking to each core, and the compatibility of non-commercial terms with the combined distribution. Do not assume that publishing source alone resolves these issues.
- Audit complete corresponding-source requirements, modifications and dependencies, and ensure required source is available for each distributed binary for the required duration. Short-lived CI artifacts alone may not be sufficient.
- Preserve upstream copyright and licence notices in the source and binary distribution; verify all bundled assets and dependencies, including fonts and emulator runtime assets.
- Do not distribute proprietary game ROMs, BIOS or user save data. Review artwork-provider terms.
- If needed, obtain permission from applicable rights holders or replace incompatible components before distributing the combined APK.

Keep public beta binary publication on hold until these checks and the Play Protect investigation are resolved. This does not prevent sharing the development repository or inviting factual compatibility feedback.

## Official identity

Keep the permanent release signing key private. Official APKs should come from the project's own GitHub releases and be verified against their published checksum and certificate. A fork is not automatically an official release; source licences do not transfer the project's signing identity or automatically grant trademark rights.
