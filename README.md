# PocketLauncher

**One install. One home screen. One unified console experience.**

PocketLauncher is an all-in-one, controller-first Android home app with built-in retro emulators. It brings your native Android games, everyday Android apps and retro game collection together in one place, turning your handheld into a dedicated gaming console.

Set PocketLauncher as your default Android Home app and make it the starting point for everything you do on your handheld. Launch your installed Android games and apps normally, or play supported retro ROMs directly inside PocketLauncher — **no separately installed emulator apps required for supported systems.**

Unlike a conventional emulator frontend that simply hands a ROM to another app, PocketLauncher includes its own integrated emulation experience, complete with local save states, in-game saves, graphics settings, shaders, controller shortcuts and a quick menu.

**Current development test candidate: v0.26.1 · Phase 2.16 · Replacement-core validation (not a public release)**

[What it can do](#features) · [Supported systems](#supported-systems) · [Tested devices](#device-compatibility) · [Roadmap](#roadmap) · [Report an issue](https://github.com/SHAD0WDEM0N/PocketLauncher/issues)

## Why we're making PocketLauncher

We want Android handhelds to feel like dedicated consoles from the moment you press Home. Today, setting one up for gaming can involve a home launcher, several separate emulators, different menus and controller settings, multiple save locations and a lot of configuration. PocketLauncher aims to combine those pieces into a single, consistent experience.

| From your PocketLauncher home | What you can do |
| --- | --- |
| **Retro** | Browse your ROM collection and play supported consoles with emulators built into PocketLauncher. |
| **Games & Apps** | Launch installed Android games and everyday apps, including launchable apps that aren't games, with their original icons. |
| **Recently played** | Return to the retro games you've been playing and resume a compatible saved state. |
| **Settings** | Access Android device settings and configure PocketLauncher's own appearance, controls and emulation preferences. |

You can browse and organise installed launchable apps, favourite them, hide them from the catalogue without uninstalling them, and switch between games and other apps without rebuilding your home screen. Native Android apps still run as normal Android applications; retro games on the supported systems run inside PocketLauncher itself.

Our end goal is a polished **one-and-done home app for Android handheld gaming**: install PocketLauncher, choose your game folders, optionally make it your default Home app, and enjoy both your Android and retro libraries from one controller-friendly interface. Spend more time playing and less time setting up.

PocketLauncher is an independent unified console frontend and Android home replacement app by Upkite Studios, not a replacement Android operating system or custom firmware.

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

### A complete Android home experience

- **Default Home app:** optionally make PocketLauncher your system Home launcher. Press your device's Android Home control to return to it.
- **Native Android games and apps:** discover installed launchable games and apps in your Android profile and launch them directly from Games & Apps. No separate app drawer or emulator launcher needed for everyday browsing.
- **Organise your Android library:** filter between games, apps, favourites and hidden entries; manually correct categories; use native app icons and smoothly scroll through your collection.
- **Controller-first interface:** navigate the dashboard, collections, app catalogue, quick menu and settings using the physical D-pad, analogue sticks and face buttons. Touch is supported where available.
- **Customisable presentation:** Jet Black and Pearl White themes, accent colours, console artwork and configurable navigation animations.
- **Access device settings:** launch native Android Settings from the dashboard and open PocketLauncher's own settings separately.

### Built-in retro emulation

- **Ten integrated systems:** play Game Boy, Game Boy Color, Game Boy Advance, NES, SNES, Mega Drive/Genesis, Master System, Game Gear, PlayStation and PSP within PocketLauncher itself.
- **No third-party emulator apps to install:** select a supported ROM or game image and launch it directly in the unified gaming experience. Supply your own game files and compatible BIOS where required.
- **Internal or SD-card storage:** scan chosen game folders and launch compatible seekable disc images directly from storage, with a compatibility-copy fallback when needed.
- **Integrated gameplay controls:** use your handheld's physical controls for games and open a consistent in-game quick menu.
- **PS1 disc management:** virtual memory cards and in-game disc switching for supported multi-disc games.

### Local saves, save states and quick menu

- **Local in-game saves:** keep battery-backed saves, virtual memory cards and PSP Memory Stick saves on your device.
- **Multiple local save-state slots:** save, load or delete compatible snapshots from the in-game quick menu. No third-party emulator or cloud account is needed for local save states.
- **Resume gameplay:** recently played games can resume from compatible saved states; automatic resume is available for supported games and normal exit paths.
- **Global and per-system shortcuts:** the factory quick-menu shortcut is Start + Select held for 250 ms; customise the global combination and hold duration or override them for individual systems.
- **Quick save, quick load and fast-forward:** configurable gameplay actions where supported by the system. Fast-forward support and behaviour can vary.
- **Save backups:** backup and restore supported save data. Save-state compatibility and portability vary by system and build; some states are local-only.

### Graphics, shaders and performance options

Fine-tune the way each supported console looks on your handheld, without opening a different emulator settings screen.

| Option | What it does |
| --- | --- |
| Original aspect ratio | Keep the game's intended proportions. |
| Fullscreen stretch | Fill the available screen at the device's native display ratio. |
| Integer scaling | Use whole-pixel scaling for a crisp retro image where suitable. |
| Crop and smoothing | Choose a different fit or adjust filtering where available. |
| LCD Grid | Simulate a classic handheld LCD pixel grid. |
| Scanlines | Add a retro scanline effect. |
| DMG Green | Apply a Game Boy-inspired green display palette. |
| GBA LCD Colour | Approximate the colour of a classic Game Boy Advance LCD. |
| RGB Subpixels | Add a simulated subpixel structure. |
| CRT Curvature | Simulate aspects of a curved CRT display. |
| Shader intensity | Adjust compatible effects to suit your preference. |
| PSP internal resolution | Select higher internal rendering resolutions where supported. |
| FPS and speed overlay | Monitor game performance and rendering. |

Graphics profiles can be configured independently by system. PocketLauncher supports GPU-accelerated display of software-emulated games and hardware GPU rendering for compatible cores such as PSP, with fallback options where supported. Not every shader, rendering mode or setting applies to every system; availability and performance depend on the game and device.

### Your game collection, all in one place

- **Automatic library scanning:** detect supported systems from your game folders and show the platforms you actually use.
- **Virtual game cases:** browse a collection of platform-specific physical-style boxes and jewel cases, with front artwork and animated inspection.
- **Artwork scraping:** find and cache cover artwork using your selected artwork providers, with manual game matching and background scraping.
- **Favourites, search and recently played:** find the games you want to play, track play history and quickly return to your favourites.
- **System-specific preferences:** keep display, control, shader and other compatible settings separate for each platform.
- **Signed APK updates:** update compatible newer builds in place, retaining your library, artwork, settings and saves. The in-app GitHub updater is being validated for our upcoming public release.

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
- [Current test candidate notes](docs/PHASE-2.16-CORE-TRIAL.md) — v0.26.1 signed in-place replacement-core validation. The existing stable baseline is v0.25.0.

Once a compatible permanently signed version is installed, subsequent releases signed with the same certificate can normally be installed over it. Older development APKs signed with a different key may require a one-time migration. Back up your data before changing versions.

The built-in updater is intended to check official GitHub releases and offer user-confirmed updates. End-to-end testing will take place when the first public release is available.

## Getting started

1. Install an official PocketLauncher APK when a public test release is available.
2. Optional: open PocketLauncher Settings using START and select **Default home app** to make PocketLauncher your everyday Android Home.
3. Open **Games & Apps** to launch your installed Android games and apps.
4. Open **Retro**, select your game storage folders and scan your collection. Optionally enable your preferred artwork services.
5. Select a retro game and press A to launch it directly inside PocketLauncher. Import your own compatible BIOS files where required.
6. Open the in-game quick menu with the default Start + Select (hold 250 ms) shortcut to manage saves, graphics and other supported options.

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

## Open development, licensing and acknowledgements

PocketLauncher is being developed publicly so the handheld gaming community can follow progress, report compatibility problems and contribute improvements. We intend to keep the launcher source open, while protecting the official project's identity and release signing key. See [Contributing and repository guide](docs/CONTRIBUTING.md) for participation and repository layout.

PocketLauncher respects the work of emulator developers and the wider retro gaming community. Integrated emulator components retain their respective upstream licenses and attribution requirements. Some components (including Snes9x and Genesis Plus GX) have non-commercial distribution restrictions and are source-available, rather than open source in the strict Open Source Definition sense. Full licence compatibility and redistribution documentation is being reviewed before public distribution; see the [component licensing inventory](docs/LICENSING.md).

Earlier project documentation identifies GPL-3.0 as the intended licence for the launcher itself. The final licence text and compatibility with bundled dependencies remain part of the pre-release review. No blanket licence is granted for third-party components, artwork or branding.

- [Security and distribution review](docs/SECURITY-REVIEW.md)
- [Android Home integration notes](docs/PHASE-2.11.md)
- [Graphics and shader development notes](docs/PHASE-2.3.md)
- [Previous development history, including PSP integration and save states](https://github.com/SHAD0WDEM0N/PocketLauncher/blob/3dcb1cb38fd9039bcf07fc610a5f2759e9a6a97a/README.md)

PocketLauncher is an independent project and is not affiliated with the manufacturers, console platforms or game publishers referenced here.

---

**Made for handheld gaming enthusiasts, by a handheld gaming enthusiast.**

Thank you for being part of the journey.

## License

PocketLauncher's own source is GPL-3.0-or-later; see [LICENSE](LICENSE). Bundled emulator cores keep their own licences; see [docs/LICENSING.md](docs/LICENSING.md).
