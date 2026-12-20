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
