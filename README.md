# PocketLauncher

**A controller-first gaming experience for Android handhelds.**

PocketLauncher is an independent project by Upkite Studios that aims to turn an Android gaming handheld into a dedicated, console-like experience. Browse your game collection, launch retro games, manage saves and open your installed Android games — all from one unified interface, designed around physical controls.

**Current development version: v0.25.0 · Phase 2.15.1 · First public beta in preparation**

[Supported systems](#supported-systems) · [Tested devices](#device-compatibility) · [Roadmap](#roadmap) · [Report an issue](https://github.com/SHAD0WDEM0N/PocketLauncher/issues)

## Why we're making PocketLauncher

Android handhelds are incredibly capable, but getting them set up for retro gaming often means managing several emulators, switching between apps, configuring controls and display settings repeatedly, and maintaining separate game libraries.

We want to make that experience simpler.

Our end goal is a polished, self-contained gaming launcher that feels like the natural home screen of a handheld console, rather than a collection of separate Android applications. PocketLauncher brings game discovery, artwork, emulation, controller navigation and save management together, so you can spend more time playing and less time configuring.

The project is built around four priorities:

- **One place to play:** launch supported retro systems directly inside PocketLauncher, without switching between separate emulator apps.
- **Designed for handhelds:** intuitive physical-controller navigation, readable menus, responsive layouts and minimal distractions.
- **Make your collection your own:** attractive virtual game cases, cover artwork, favourites, recently played games and per-system preferences.
- **Keep things simple:** consistent controls, reliable saves and easy updates, while respecting the capabilities of different devices.

PocketLauncher is an Android launcher and gaming frontend, not a replacement Android operating system or custom firmware.

## Current project status

The project is in active development, approaching its first public beta. The current internal release candidate, **v0.25.0**, includes ten integrated retro systems, a unified game library and Android app launcher, and permanently signed APKs.

Latest development milestones:

- Native PSP gameplay, artwork matching, save states and resume support.
- Direct access to compatible SD-card game images, with a compatibility fallback where necessary.
- Rendering improvements for software-rendered and hardware-rendered games.
- Global quick-menu shortcuts with optional per-system overrides.
- Successful in-place signed APK updates, retaining game libraries, artwork, settings and saves on the Konkr Pocket Advance.
- Automated APK signing, integrity and security checks.

**Known issue:** Google Play Protect has displayed an installation warning on the Konkr Pocket Advance. The exact v0.25.0 APK returned no malicious detections on VirusTotal, and an appeal has been submitted to Google. This does not establish Play Protect clearance. Public beta distribution remains on hold while the warning is investigated; testers should not be asked to disable their security protection.

## Supported systems

These systems are currently integrated and have been working in development testing. Compatibility varies by game and device; this is not a guarantee that every title works.

| System | Status |
| --- | --- |
| Nintendo Game Boy (GB) | ✅ Tested / working |
| Nintendo Game Boy Color (GBC) | ✅ Tested / working |
| Nintendo Game Boy Advance (GBA) | ✅ Tested / working |
| Nintendo Entertainment System (NES) | ✅ Tested / working |
| Super Nintendo Entertainment System (SNES) | ✅ Tested / working |
| Sega Mega Drive / Genesis | ✅ Tested / working |
| Sega Master System | ✅ Tested / working |
| Sega Game Gear | ✅ Tested / working |
| Sony PlayStation (PS1 / PSX) | ✅ Tested / working |
| Sony PlayStation Portable (PSP) | ✅ Tested / working |

### Upcoming systems

We want to expand the built-in emulation library without compromising the stability or speed of the existing systems.

| System | Planned status |
| --- | --- |
| Sega Dreamcast | Next integration target |
| Nintendo 64 (N64) | Planned after Dreamcast |
| Nintendo DS | Planned for future development |
| Sega Saturn | Under consideration |

Future systems are subject to performance, controller support and compatibility testing. No release dates or device-specific performance guarantees have been announced.

## Features

- **Unified home dashboard:** Retro, Games & Apps, recently played and device settings.
- **Controller-first navigation:** use the D-pad, analogue sticks and buttons to browse games, menus and settings.
- **Integrated emulation:** start supported retro games directly from the library.
- **Game collection:** scan selected storage folders, display detected systems, search, favourite games and track play history.
- **Physical-style game cases and cover artwork:** automated artwork scraping, cached covers, manual matching and a collection-style presentation.
- **Quick menu:** configure a global shortcut or override it for individual systems; manage game options without leaving gameplay.
- **Save management:** in-game saves, manual save states and automatic resume where supported. Availability varies by system.
- **Display and performance options:** original aspect ratio, fullscreen stretch, integer scaling, compatible shaders, GPU-accelerated display and hardware emulation where supported, FPS and speed counters.
- **System-specific settings:** keep different display, control and performance preferences for different platforms.
- **Android game and app launcher:** browse installed apps and optionally set PocketLauncher as the Android home app.
- **Personalisation:** Jet Black and Pearl White appearance options, accent colours and navigation animation preferences.
- **Signed updates:** install compatible newer signed APKs over the previous signed version without resetting your setup.

## Device compatibility

PocketLauncher is intended for Android gaming handhelds, especially those with built-in physical controls. The table reflects real testing by the project owner so far, rather than a list of devices assumed to be compatible.

| Device | Status | Notes |
| --- | --- | --- |
| KONKR Pocket Advance | ✅ Tested — confirmed working | Primary test device; 3:2 display. v0.25.0 gameplay, shortcuts and in-place update confirmed; Play Protect warning under review. |
| AYANEO Pocket Micro | ✅ Tested — confirmed working | Earlier hands-on compatibility testing; latest release candidate still to be revalidated. |
| AYANEO Pocket S 1K | 🟡 Pending testing | Planned 16:9 interface, scaling, performance and controller validation. |
| Retroid Pocket G2 | 🟡 Pending testing | Planned compatibility, rendering and controller validation. |

Current APKs are ARM64 and require Android 8.0 or later. Meeting the minimum requirements is not a guarantee of compatibility or emulation performance.

**Your device isn't listed? We would love to hear from you.** The goal is to support as many suitable Android handhelds as possible, including different screen shapes, GPUs and controller layouts. Community feedback will help us identify problems we cannot reproduce on our own hardware.

## Downloads and updates

The first public test release is being prepared. When it is ready, download the official signed APK from the [GitHub Releases page](https://github.com/SHAD0WDEM0N/PocketLauncher/releases).

- [Official releases](https://github.com/SHAD0WDEM0N/PocketLauncher/releases) — public downloads and release notes when available.
- [GitHub Actions](https://github.com/SHAD0WDEM0N/PocketLauncher/actions) — internal development and verification builds; not recommended as the public distribution channel.
- [Current release candidate notes](docs/PHASE-2.15.1.md) — v0.25.0 development changes.

Once a compatible permanently signed version is installed, subsequent releases signed with the same certificate can normally be installed over it. Older development APKs signed with a different key may require a one-time migration. Back up your data before changing versions.

The built-in updater is intended to check official GitHub releases and offer user-confirmed updates. End-to-end testing will take place when the first public release is available.

## Getting started

1. Install an official PocketLauncher APK when a public test release is available.
2. Open Retro and select your game storage folders using the library settings.
3. Scan your collection and optionally enable your preferred artwork services.
4. Select a game and press A to launch. Import your own compatible BIOS files where required.
5. Open the in-game quick menu with the default D-pad Left + B shortcut, or customise it in settings.

PocketLauncher does not include game ROMs, disc images or proprietary BIOS files. Users must supply their own lawfully obtained game files.

## Roadmap

### Before the first public beta

- [x] Integrated handheld and classic console systems, including PSP.
- [x] Game library scanning, artwork, favourites and recent games.
- [x] Integrated saves and quick-menu controls.
- [x] Permanent APK signing and successful in-place update testing.
- [x] Global and per-system quick-menu shortcuts.
- [ ] Resolve the Play Protect warning.
- [ ] Revalidate Pocket Micro and test Pocket S 1K and Retroid Pocket G2.
- [ ] Validate 3:2, 16:9 and other display layouts.
- [ ] Complete public installation guidance, privacy information, license notices and distribution review.
- [ ] Publish the first signed public test release and validate the in-app updater.

### After the first public beta

- [ ] Improve compatibility, performance, controller handling and artwork matching based on tester feedback.
- [ ] Integrate additional systems, starting with Dreamcast and then Nintendo 64.
- [ ] Explore Nintendo DS and Sega Saturn support.
- [ ] Continue refining the collection interface, accessibility, save management and the overall console experience.

This roadmap is a direction of travel, not a fixed schedule. Stability and the experience of existing users take priority over adding systems quickly.

## Feedback and testing

Feedback is welcome! Help shape PocketLauncher by reporting bugs, compatibility issues and suggestions through [GitHub Issues](https://github.com/SHAD0WDEM0N/PocketLauncher/issues). If your device works well, we would appreciate a positive compatibility report too.

When reporting an issue, please include:

- Device model and Android version.
- PocketLauncher version.
- Affected system or feature, and the game title if relevant.
- What happened, what you expected, and steps to reproduce.
- Whether the issue affects other games or platforms.
- Screenshots or relevant diagnostic output, if available.

Please do not share ROMs, BIOS files, private API keys, signing keys or personal information in public reports.

## Development transparency

PocketLauncher is a passion project directed and tested by its creator, with AI assistance used in its development — including code, troubleshooting, documentation and design exploration. Changes are reviewed and iteratively tested on physical handhelds. As an early-stage project, bugs and compatibility limitations are expected, and we welcome constructive feedback.

## Licensing and acknowledgements

PocketLauncher respects the work of emulator developers and the wider retro gaming community. Integrated emulator components retain their respective upstream licenses and attribution requirements. Some components have non-commercial distribution restrictions. Full licensing and redistribution documentation is being reviewed before public distribution.

The earlier project documentation identifies GPL-3.0 as the intended license for the launcher itself; the complete repository license and component notices remain part of the pre-release review.

- [Security and distribution review](docs/SECURITY-REVIEW.md)
- [PSP integration notes](docs/PHASE-2.14.2.md)
- [PSP save-state notes](docs/PHASE-2.14.4.md)
- [Previous development history](https://github.com/SHAD0WDEM0N/PocketLauncher/blob/3dcb1cb38fd9039bcf07fc610a5f2759e9a6a97a/README.md)

PocketLauncher is an independent project and is not affiliated with the manufacturers, console platforms or game publishers referenced here.

---

**Made for handheld gaming enthusiasts, by a handheld gaming enthusiast.**

Thank you for being part of the journey.
