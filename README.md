# PocketLauncher

**One install. One home screen. One unified console experience.**

PocketLauncher is a controller-first Android home app for gaming handhelds, with the emulators built in. It puts your retro collection, your Android games and your everyday apps in one place, so a handheld behaves like a dedicated console.

**Status: private testing · latest test build v0.32.0 · no public release yet**

[What it is](#what-it-is) · [Purpose](#why-we-are-making-it) · [End goal](#the-end-goal) · [Current state of emulation](#current-state-of-emulation) · [Features](#features) · [Devices](#device-compatibility) · [Roadmap](#roadmap) · [Report an issue](https://github.com/SHAD0WDEM0N/PocketLauncher/issues)

## What it is

PocketLauncher is three things in one app:

1. **A home screen.** Set it as your default Home app, or open it like any other app.
2. **A games library.** It scans your game folders, shows each game as a virtual case with cover art, and tracks favourites and recently played.
3. **An emulator.** Games on supported systems run inside PocketLauncher, using [Libretro](https://www.libretro.com/) cores. **No separate emulator apps are needed for those systems.**

| From the home screen | What you can do |
| --- | --- |
| **Retro** | Browse your collection and play it with the built-in emulators. |
| **Games & Apps** | Launch, organise, favourite or hide your installed Android games and apps. |
| **Recently played** | Jump back into a game, resuming from a saved state where available. |
| **Settings** | Open Android settings, or change PocketLauncher's appearance, controls, sound and emulation options. |

PocketLauncher is an independent project by Upkite Studios. It is not an operating system or custom firmware, and Android apps still run as normal Android apps.

## Why we are making it

Setting up an Android handheld for retro gaming usually means a home launcher or frontend, several emulator apps, different menus and controller settings in each, saves scattered across folders and a lot of configuration. We want to replace all of that with one consistent experience, so you spend your time playing instead of setting up.

## The end goal

PocketLauncher is intended as a successor to the RetroArch plus Daijishō style of setup: **a single app that is both the frontend and the emulators.**

- Install one APK, choose your game folders and play.
- Every supported system built in, with no third-party emulator apps.
- One quick menu, one set of controls and one place for saves across all systems.
- A home screen that looks and feels like a console, on any suitable Android handheld.
- Open source, free to follow, and safe for testers to install.

## Current state of emulation

Sixteen systems are built in. "Working" means the owner has run games on real hardware. It does not mean every game works, and performance depends on the device.

| System | Core | State |
| --- | --- | --- |
| Game Boy / Color / Advance | mGBA | ✅ Working |
| NES | FCEUmm | ✅ Working |
| SNES | bsnes-mercury | ✅ Working. Games with special chips need your own chip firmware, imported under BIOS |
| Mega Drive / Genesis | BlastEm | ✅ Working |
| Master System / Game Gear | Gearsystem | ✅ Working |
| PlayStation | PCSX-ReARMed | ✅ Working, with memory cards and disc switching |
| PSP | PPSSPP | ✅ Working, with save states and resume |
| Dreamcast | Flycast | ✅ Working. Needs your own BIOS. No automatic resume yet |
| Nintendo 64 | Mupen64Plus-Next | 🟡 Working, with save states and resume. Some games show graphical glitches |
| GameCube | Dolphin | 🟡 New. Gameplay and memory card saves work in early testing. Save states, resume and shaders arrive in v0.32.0 and are still to be tested |
| PC Engine / TurboGrafx-16 | Beetle PCE Fast | ✅ Working. Cartridge (`.pce`) games only; no CD games |
| Neo Geo Pocket / Color | Beetle NeoPop | ✅ Working |
| WonderSwan / Color | Beetle Cygne | ✅ Working. Select turns the screen for vertical games |
| Nintendo DS | melonDS DS | ✅ Working. Touch screen works as the stylus; LT changes the screen layout and RT swaps the screens (both remappable) |
| Sega Saturn | YabaSanshiro | 🧪 Ready to test. Needs your own BIOS; .cue or .chd discs |

**GameCube notes**

- GameCube only. Wii is not supported, and the Wii console keys are removed from the core when it is built.
- Disc formats: `.iso`, `.gcm`, `.rvz`, `.wia` and `.ciso`.
- On handhelds without analogue sticks, the D-pad can act as the Control Stick. There is no substitute for the C-stick.


## Features

### A complete Android home experience

- **Default Home app:** optionally make PocketLauncher your system Home launcher. Press your device's Android Home control to return to it.
- **Native Android games and apps:** discover installed launchable games and apps in your Android profile and launch them directly from Games & Apps. No separate app drawer or emulator launcher needed for everyday browsing.
- **Organise your Android library:** filter between games, apps, favourites and hidden entries; manually correct categories; use native app icons and smoothly scroll through your collection.
- **Controller-first interface:** navigate the dashboard, collections, app catalogue, quick menu and settings using the physical D-pad, analogue sticks and face buttons. Touch is supported where available.
- **Customisable presentation:** Jet Black and Pearl White themes, accent colours, console artwork and configurable navigation animations.
- **Sound:** menu sounds and quiet background music, each with its own on/off switch.
- **Access device settings:** launch native Android Settings from the dashboard and open PocketLauncher's own settings separately.

### Built-in retro emulation

- **Sixteen integrated systems:** see [current state of emulation](#current-state-of-emulation).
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
| Internal resolution | Render PSP, N64 and GameCube games at a higher resolution where the device can manage it. |
| FPS and speed overlay | Monitor game performance and rendering. |

Graphics profiles can be configured independently by system. PocketLauncher supports GPU-accelerated display of software-emulated games and hardware GPU rendering for PSP, Dreamcast, N64 and GameCube. Not every shader, rendering mode or setting applies to every system; availability and performance depend on the game and device.

### Your game collection, all in one place

- **Automatic library scanning:** detect supported systems from your game folders and show the platforms you actually use.
- **Virtual game cases:** browse a collection of platform-specific physical-style boxes and jewel cases, with front artwork and animated inspection.
- **Artwork scraping:** find and cache cover artwork using your selected artwork providers, with manual game matching and background scraping.
- **Favourites, search and recently played:** find the games you want to play, track play history and quickly return to your favourites.
- **System-specific preferences:** keep display, control, shader and other compatible settings separate for each platform.
- **Signed APK updates:** update compatible newer builds in place, retaining your library, artwork, settings and saves. The in-app GitHub updater will be validated with the first public release.

## Device compatibility

PocketLauncher is intended for Android gaming handhelds, especially those with built-in physical controls. The table reflects real testing by the project owner so far, rather than a list of devices assumed to be compatible.

| Device | Status | Notes |
| --- | --- | --- |
| KONKR Pocket Advance | ✅ Tested — confirmed working | Primary test device; 3:2 display, no analogue sticks. In-place updates keep libraries, artwork and saves. |
| AYANEO Pocket Micro | ✅ Tested — confirmed working | Owner testing. |
| AYANEO Pocket S 1K | ✅ Tested — confirmed working | Owner testing; 16:9 display. |
| Retroid Pocket G2 | 🟡 Pending testing | Planned compatibility, rendering and controller validation. |
| Mangmi Air Y | 🟡 Pending testing | Planned compatibility, rendering and controller validation. |

Current APKs are ARM64 and require Android 8.0 or later. Meeting the minimum requirements is not a guarantee of compatibility or emulation performance.

**Your device isn't listed? We would love to hear from you.** The goal is to support as many suitable Android handhelds as possible, including different screen shapes, GPUs and controller layouts. Community feedback will help us identify problems we cannot reproduce on our own hardware.

## Downloads and updates

There is **no public download yet**. Test builds are private drafts and should not be shared. When the first public test release is ready it will appear on the [GitHub Releases page](https://github.com/SHAD0WDEM0N/PocketLauncher/releases).

What has to happen first:

- **N64 graphics licence:** confirmation is awaited for GLideN64, which the N64 core uses.
- **Licence review:** bundled components are still being checked. See the [licensing inventory](docs/LICENSING.md).
- **Play Protect:** Android may warn about, or fail to complete a scan of, the APK. This has not been cleared by Google.
- **More devices:** testing beyond the primary handheld.

Builds signed with the same certificate install over each other and keep your data. Back up your saves before changing versions.

## Getting started

1. Install an official PocketLauncher APK when a public test release is available.
   (Testers with a private build can start here.)
2. Optional: open PocketLauncher Settings using START and select **Default home app** to make PocketLauncher your everyday Android Home.
3. Open **Games & Apps** to launch your installed Android games and apps.
4. Open **Retro**, select your game storage folders and scan your collection. Optionally enable your preferred artwork services.
5. Select a retro game and press A to launch it directly inside PocketLauncher. Import your own compatible BIOS files where required.
6. Open the in-game quick menu with the default Start + Select (hold 250 ms) shortcut to manage saves, graphics and other supported options.

PocketLauncher does not include game ROMs, disc images or proprietary BIOS files. Users must supply their own lawfully obtained game files.

## Roadmap

### Done

- [x] Sixteen built-in systems, including Dreamcast, N64 and GameCube.
- [x] Library scanning, cover art, favourites and recently played.
- [x] Saves, save states, resume and one quick menu.
- [x] Permanent APK signing and in-place updates.
- [x] Menu sounds and background music.

### Next

- [x] PC Engine, Neo Geo Pocket and WonderSwan working on real hardware.
- [ ] Test GameCube save states, resume and shaders on real hardware.
- [ ] Improve GameCube and N64 compatibility and performance.
- [ ] Test the Retroid Pocket G2 and Mangmi Air Y, and keep checking 16:9 layouts.

### Before the first public release

- [ ] Finish the licence review, including the GLideN64 confirmation.
- [ ] Resolve the Play Protect warning.
- [ ] Publish installation, privacy and licence information.
- [ ] Publish the first signed test release and validate the in-app updater.

### Later

- [x] Nintendo DS working on real hardware.
- [ ] Sega Saturn: built in, waiting for testing on real hardware.
- [ ] Keep refining the collection interface, accessibility and save management.

This is a direction, not a fixed schedule. Stability for existing users comes before adding systems.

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

PocketLauncher's own source is licensed under **GPL-3.0-or-later**; see [LICENSE](LICENSE). Bundled emulator cores and their components keep their own licences and credit, listed in [docs/LICENSING.md](docs/LICENSING.md) and inside the app under Settings → Licences. The licence review needed before public distribution is not finished.

PocketLauncher exists because of the work of emulator developers and the wider retro gaming community. No licence is granted for third-party components, artwork or branding. See [Contributing and repository guide](docs/CONTRIBUTING.md) to take part.

- [Security and distribution review](docs/SECURITY-REVIEW.md)
- [Android Home integration notes](docs/PHASE-2.11.md)
- [Graphics and shader development notes](docs/PHASE-2.3.md)
- [Previous development history, including PSP integration and save states](https://github.com/SHAD0WDEM0N/PocketLauncher/blob/3dcb1cb38fd9039bcf07fc610a5f2759e9a6a97a/README.md)

PocketLauncher is an independent project and is not affiliated with the manufacturers, console platforms or game publishers referenced here.

---

**Made for handheld gaming enthusiasts, by a handheld gaming enthusiast.**

Thank you for being part of the journey.
