# PocketLauncher

> **Android-first, controller-first retro gaming operating system.**  
> Designed to feel like a dedicated handheld console, not a generic Android app.

---

## 🎮 The Vision

Most Android retro gaming frontends act as external application dispatchers—kicking you out into separate emulator apps, losing UI consistency, and cluttering the experience.

**PocketLauncher** takes a console-first approach:

```
PocketLauncher (Jetpack Compose UI)
       │
       ▼
Native libretro Host Runtime (C++ / JNI)
       │
       ▼
Direct libretro Cores (mGBA / FCEUmm / Snes9x / Genesis Plus GX)
       │
       ▼
Games (GB / GBC / GBA / NES / SNES / Mega Drive / Master System / Game Gear)
```

PocketLauncher handles the entire experience under one unified roof:
- **Zero app switching**: Runs game emulation directly inside the host runtime.
- **Unified state**: Save states, playtime tracking, game library management, and controller mapping remain integrated.
- **Distraction-free**: MinUI / NextUI simplicity paired with Analogue OS-inspired presentation.

---

## 🎯 Target Hardware

Engineered and optimized for dedicated Android retro handhelds:
- **Konkr Pocket Advance**: Primary test device (Phase 2.3 verified).
- **Retroid Pocket G2**: Secondary test hardware.
- **Mangmi Pocket Air Y**: Low-overhead target ensuring maximum performance and battery longevity.
- **Universal Android Handhelds & Controllers**: Retroid, Ayn, Anbernic, Logitech G Cloud, Razer Kishi, Backbone One, and Bluetooth gamepads.

---

## 🕹️ Systems & Cores

Phase 2.4 (v0.14.0 development candidate) expands the verified Game Boy host:
- **GB / GBC / GBA:** pinned mGBA (unchanged).
- **NES:** pinned FCEUmm (.nes).
- **SNES:** pinned Snes9x (.sfc / .smc).

Original GPU/Canvas rendering, artwork and save files remain supported. See [Phase 2.4 notes](docs/PHASE-2.4.md) for KPA tests, upstream source and licensing information. Snes9x is non-commercial only. No game ROMs are included.

---

## ✨ Features

- **Console Operating System Feel**: Choose Jet Black or Pearl White, with silver-edged panels and blue focus, crisp status bar (clock, battery, Wi-Fi), and contextual bottom button legend (`A` Select, `B` Back, `X` Search, `Y` System).
- **Controller-First Navigation**: 100% operable via physical D-pad, face buttons (A/B/X/Y), bumpers/triggers (L1/R1/L2/R2), and Start/Select. Zero touch required.
- **Hardware Input Diagnostic**: Built-in visual hardware controller test screen displaying real-time button actuation, stick deflection, and keycodes.
- **Native JNI Engine**: C++20 / C++17 foundation (`libpocketlauncher.so`) built with CMake and Android NDK for minimal input latency and high frame pacing consistency.

---

## 🚀 Releases

### **PocketLauncher 0.2 (First New Model Release)**
- **Phase 0: Foundation Architecture**
  - Modern Jetpack Compose UI architecture with customizable Console Theme tokens.
  - Native JNI bridge (`PocketEngine` / `native-lib.cpp`) with native runtime version reporting.
  - `PocketInput` unified controller event routing and button mapping.
  - Integrated Hardware Input Diagnostic Screen (`Settings -> Input Test`).
  - Native build support for `arm64-v8a`, `armeabi-v7a`, and `x86_64`.

Download the standalone APK directly from the [Releases](https://github.com/SHAD0WDEM0N/PocketLauncher/releases) page.

---

## 🛠️ Building from Source

### Prerequisites
- **Android Studio Ladybug (2024.2.1)** or newer
- **JDK 17** or **JDK 21**
- **Android SDK API 36** (minimum SDK 26 / Android 8.0)
- **Android NDK** (r27 / r28)
- **CMake 3.22.1+**

### Build Commands
```bash
# Clone the repository
git clone https://github.com/SHAD0WDEM0N/PocketLauncher.git
cd PocketLauncher

# Build Debug APK
./gradlew assembleDebug

# Build Release APK
./gradlew assembleRelease
```

The compiled APK will be located in:
`app/build/outputs/apk/debug/app-debug.apk`

---

## 🗺️ Roadmap

- [x] **Phase 0**: Foundation, JNI Bridge, Console Theme, Input Test & Mapping
- [ ] **Phase 1**: Hardware Input Abstraction, custom remapping, stick deadzones
- [ ] **Phase 2**: Libretro C Host integration & audio/video frame buffer pipe
- [ ] **Phase 3**: mGBA core compilation & first in-launcher GBA boot
- [ ] **Phase 4**: Game Library Scanner, ROM metadata, and cover art caching
- [ ] **Phase 5**: Save state manager & playtime logging
- [ ] **Phase 6**: Quick Resume & suspend state

---

## 📄 License

GPL-3.0 License. See `LICENSE` for details.
All libretro cores remain the intellectual property of their respective authors under their respective open-source licenses.

### Phase 2.5 — Sega cartridges (v0.15.0)

Mega Drive / Genesis, Master System and Game Gear join the existing five platforms using Genesis Plus GX. Original per-platform profiles, GPU and Canvas rendering, overlays and background library scraping are retained. See [Phase 2.5 notes](docs/PHASE-2.5.md). Genesis Plus GX is non-commercial only; no game ROMs or BIOS are included.

### Phase 2.6 — PlayStation (v0.16.0)

Adds PCSX-ReARMed, CHD/PBP/BIN-CUE/M3U disc loading, BIOS import, virtual memory cards, digital/DualShock controls and in-game disc switching. See [Phase 2.6 notes](docs/PHASE-2.6.md) for supported formats, staging storage and testing. No BIOS or game images bundled.

### Phase 2.7 — Pocket Retro (v0.17.0)

Original 64×48 pixel console artwork, Silkscreen display typography, phosphor-green focus, clean square selection panels, and the existing 3D collection carousel. The launcher now shows only detected or manually pinned systems; Manage systems can link a dedicated ROM folder to a supported console. See [Phase 2.7 notes](docs/PHASE-2.7.md).

### Phase 2.7.1 — BIOS management (v0.17.1)

Settings > BIOS > PlayStation shows installed BIOS files and the existing verified importer. This platform selection is independent of the visible library and can be extended as future BIOS importers are implemented.

### Phase 2.7.2 — permanent signing (v0.17.2)

Master CI produces permanently signed ARM64 candidates using the same owner-controlled signing certificate on every build. See [one-time signing setup and migration](docs/SIGNING.md). Stable releases use the same key and can be installed through the in-app updater.

### Phase 2.8 — Pocket Library (v0.18.0 development candidate)

Controller-first Recently played and Favourites accessible via SELECT on the system selector, persistent per-game playtime, and game-history backup/restore. All supported platforms share the same library view; no changes to emulation cores or save formats. See [Phase 2.8 notes](docs/PHASE-2.8.md).

### Phase 2.8.1 — Cobalt (v0.18.1)

An early-2000s-inspired indigo and ice-blue colour direction with cool metallic panels, original pixel console art and the existing slimline layout. The updated palette extends through launcher screens, native menus and the quick menu without affecting emulation shaders.

### Phase 2.8.2 — Neutral / chrome appearance (v0.18.2)

Settings > Appearance offers Jet Black and Pearl White with actual black/white backdrops, chrome-edged hardware cards and console-specific colour inserts. The choice persists across restarts and applies to system navigation, library, settings, native dialogs and the quick menu. Gameplay rendering settings do not change.

### Phase 2.9 — Collector Mode (v0.19.0)

Introduced platform-specific physical packaging and optional media models. See [Phase 2.9 notes](docs/PHASE-2.9.md).

### Phase 2.9.1 — Box collection polish (v0.19.1)

All consoles now use their physical box or jewel-case presentation exclusively, matching the existing box-art scrapers. Inspection has a subtle automatic front-facing sway and bob, with no manual rotation or R2 media switch. The shelf, cached artwork, game metadata, gameplay and controller launch/back/match/favourite actions are retained. See [Phase 2.9.1 KPA tests](docs/PHASE-2.9.1.md).

### Phase 2.10 — Home dashboard and Android collection (v0.20.0)

Three destinations: Retro, Games & Apps, and native Android Settings. The apps library discovers installed launcher activities, with game/app filtering, favourites, hidden apps, manual categorisation and original icons. START opens PocketLauncher Settings. Default Android Home role is deferred until dashboard testing. See [Phase 2.10 notes](docs/PHASE-2.10.md).

### Phase 2.10.1 — Dashboard artwork (v0.20.1)

The three home destinations have original, full-colour 48×48 pixel artwork with shaded plastic, a steel gear, contrasting outlines and coloured controls. Sprites are bundled locally and displayed with nearest-neighbour scaling; Jet Black and Pearl White share the same artwork. Home layout, app discovery, navigation and emulation remain unchanged. [Test notes](docs/PHASE-2.10.1.md).

### Phase 2.10.2 — Dashboard artwork refinement (v0.20.2)

Larger, high-contrast 48×48 original sprites tuned for small handheld screens. On a full-height dashboard, icons now occupy about 58% of card height instead of the previous 39%; artwork is centred and scaled with nearest-neighbour filtering. The same three destinations, card layout, themes and controls are retained. See [Phase 2.10.2 test notes](docs/PHASE-2.10.2.md).

### Phase 2.10.3 — Simple pixel icons (v0.20.3)

The three home icons now use original, low-resolution 32×32 pixel sprites: a dark twin-stick controller, a cartridge/disc with a small app-grid badge, and a steel gear with crossed tools. Integer nearest-neighbour scaling gives even, clearly visible pixels. The dashboard keeps its existing dimensions, icon slots, text, themes and navigation. See [Phase 2.10.3 test notes](docs/PHASE-2.10.3.md).

### Phase 2.10.4 — Selected home icons (v0.20.4)

Owner-selected original concept sprites: R2 (classic controller), A2 (four app tiles), and S1 (gear and tools). The exact 32×32 transparent PNGs are bundled, with unchanged integer nearest-neighbour display, dashboard structure, themes and navigation. See [Phase 2.10.4 test notes](docs/PHASE-2.10.4.md).

### Phase 2.10.5 — Minimal home outline icons (v0.20.5)

The dashboard switches from pixel-art PNGs to modern, locally bundled vector outlines: a rounded gamepad, four simple circles, and a softly rounded cog. Cool blue-grey and mint outlines adapt to Jet Black and Pearl White. The existing layout, retro font, controls and all emulator functionality are retained. See [Phase 2.10.5 test notes](docs/PHASE-2.10.5.md).

### Phase 2.11 — Android home integration and smooth app catalogue (v0.21.0)

Opt-in default Android home app via system selection, original adaptive PocketLauncher application icon and continuously animated Games & Apps grid scrolling. Existing dashboard and system artwork remain unchanged. See [Phase 2.11 test notes](docs/PHASE-2.11.md).

### Phase 2.11.1 — App catalogue polish and controller glyphs (v0.21.1)

Continuous frame-clock-driven focus scrolling with bounded endpoints, preloaded app icons and touch/controller focus coordination. Original controller-shaped button hints replace boxed letters. See [Phase 2.11.1 test notes](docs/PHASE-2.11.1.md).

### Phase 2.12 — Quick Access and modern typography (v0.22.0)

SELECT from the dashboard opens unified recent games/apps, favourites and explicit resume from existing save states. Search and usage-aware sorting stay local, and the launcher uses readable system sans-serif headings instead of pixel typography. See [Phase 2.12 test notes](docs/PHASE-2.12.md).

### Phase 2.12.1 — Home recents
The conditional Recently played dashboard card replaces the Quick Access hub and resumes the latest compatible manual or automatic state. Favourite ROMs display a gold star on their cases. See [Phase 2.12.1](docs/PHASE-2.12.1.md).

### Phase 2.12.2 — Three-card carousel and resume fix
Recently played is permanent, scrolls into the three-card dashboard and shows only five recent games. GB Super Game Boy borders are disabled and cold state restoration is fixed at the JNI boundary. See [Phase 2.12.2](docs/PHASE-2.12.2.md).

## Phase 2.13 (development)

Optional pinned Android shortcuts, home layout, accent colours, navigation animation controls and modern system icons. See [Phase 2.13](docs/PHASE-2.13.md).

## Phase 2.13.1 (development)

Automatic Play Store/Aurora shortcuts and colourful hardware illustrations. See [Phase 2.13.1](docs/PHASE-2.13.1.md).

## Phase 2.13.2 (development)

More recognisable original-hardware-inspired colour illustrations for all nine systems. See [Phase 2.13.2](docs/PHASE-2.13.2.md).

## Phase 2.13.3 (development)

Game Boy Advance artwork refined against the original AGB-001. See [Phase 2.13.3](docs/PHASE-2.13.3.md).

## Phase 2.13.4 (development)

Game Boy Advance casing silhouette refined with the original AGB-001 front profile. See [Phase 2.13.4](docs/PHASE-2.13.4.md).

## Phase 2.13.5 (development)

Cross-platform artwork reliability, direct Libretro cover lookup and a smaller box-art index. See [Phase 2.13.5](docs/PHASE-2.13.5.md).

## Phase 2.14.1 (development)

GLES 3.x Libretro hardware-rendering foundation and opt-in GPU diagnostic. No new gameplay core yet. See [Phase 2.14.1](docs/PHASE-2.14.1.md).

### Phase 2.14.2 — PSP native GPU bring-up (v0.24.1, development)

- PPSSPP v1.19.3 ARM64 Libretro core, pinned source and bundled redistributable replacement assets; no user BIOS required.
- Verified PSP ISO and CISO v1 CSO detection, separate from PS1 disc handling. Files are staged from the selected storage provider with progress/cancellation and sampled identity revalidation.
- Native OpenGL ES hardware rendering through the previously validated GPU host, 1×/2× internal resolution (takes effect on next launch), aspect/scaling and smoothing, existing controller/quick menu and performance overlay.
- PSP uses in-game Memory Stick saves. Save states, automatic state resume, PSP save transfer, PSP-specific shaders, fast-forward, Vulkan and other PSP image formats are deferred. Existing software cores retain their current display options and state namespaces.
- Device acceptance: PSP scan, boot, graphics/audio, controls, quick menu, resolution, in-game save persistence, repeat launch; regressions for GPU diagnostics, PS1, GB/GBC/GBA, other systems and artwork.

### Phase 2.14.4 — PSP save states and automatic resume (v0.24.4, development)

- PSP quick menu now includes ten manual slots, save/load/delete and a separate automatic resume slot on explicit Exit to collection. Recent games can resume a valid slot after PPSSPP's boot-ready signal.
- The pinned upstream GLES core uses a small local state bridge: pause on the owner thread, allocate the exact serialized bytes inside the core, resume the thread, and discard old audio on load. PSP states allow up to 128 MiB, are atomic and store a content identity and SHA-256 checksum; other cores retain their existing formats and limits.
- PSP states are private to this build and not imported or exported by the backup ZIP. The upstream pointer reader is not a bounded parser. In-game Memory Stick saves still participate in backup. A forced close/background termination is not guaranteed to save a PSP state.
- Device acceptance: save/load in gameplay, different slots, deletion, explicit exit/relaunch via recent games, direct SD-card ISO/CSO, audio/graphics after restore and previous core regression.

### Phase 2.14.3.1 — PSP disc-ID boxart matching (v0.24.3, development)

- PSP Redump serial lookup matches the full retail title from PARAM.SFO DISC_ID, even with abbreviated embedded titles and renamed ISO/CSO files. Existing entries are upgraded in place from the original SD-card file.
- Embedded menu icons are not counted as box covers, and the case uses a labelled fallback design until genuine portrait boxart is found. Libretro settings now include a PSP-only missing-cover sweep.
- Includes the refined PSP-3000 colour and outline system icons. Direct disc access and save identities are unchanged.

### Phase 2.14.3 — direct disc access and PSP library improvements (v0.24.2, development)

- PSP and PS1 use a read-only Libretro VFS for seekable Storage Access Framework descriptors; only small local descriptor files and empty aliases are created. Non-seekable storage uses the previous compatibility-copy path, and direct-load errors offer an explicit compatibility retry. No new broad storage permissions.
- PSP title, region and identifier come from the image's PARAM.SFO; embedded ICON0 artwork is a fallback, replaceable by online box art. Rescans update unmatched titles while keeping content identity and existing data.
- PSP 1×–4× internal resolution, best-effort muted 2× fast-forward, and Memory Stick SAVEDATA backup/restore (bounded paths, never overwrites existing saves).
- Device acceptance includes SD-card direct boot for ISO/CSO and PS1 CHD/CUE/BIN/playlist, artwork/rename, disc switching, and existing save/graphics regressions. PSP save states and automatic resume remain gated pending direct-I/O acceptance and hardware-state testing.
