# Phase 2.8 — Pocket Library (v0.18.0 development candidate)

## Controller-first collections
- Home remains the detected/pinned system carousel. SELECT on the system selector opens a compact pixel-styled cross-system Game Library with Recently played and Favourites tabs.
- Left/right (or L1/R1) switches tabs, up/down moves through the list, A opens the selected game's existing inspect page, X toggles favourite, B returns to the home screen. In inspect view, SELECT toggles favourite; B returns to the originating list.
- The current title displays its favourite marker and cumulative playtime on the inspect view; existing artwork, metadata, cases, and controller shortcuts are retained.
- History is private and keyed by canonical platform + ROM content SHA-1, never a metadata title or URI. Only currently indexed games appear in collections; removed games' history remains stored and reappears when the same ROM is found again.
- Recents are recorded after the first successful emulated frame, not merely upon clicking a ROM. Playtime is elapsed real gameplay time, not emulated time; quick-menu pauses, ROM loading, background/long stalls and fast-forward multiplication are excluded. Checkpoints approximately every 15 seconds, at pause and on normal exit. Abrupt process death can lose the last uncheckpointed interval.
- The existing save/state ZIP backup now also contains a validated game-history entry, if present. Old ZIPs import as before; new history entries can be imported by v0.18.0+, preserving existing records. No ROMs, BIOS, arbitrary settings, or artwork are included. Export before uninstalling a development build.

## Development APK while signing is deferred
The permanent signing workflow and master are unchanged. Phase 2.8 is built on dev/phase-2.8 from master; CI outputs a clearly labelled development APK. No signed or stable release is claimed. When the original permanent key is configured, merge the verified development changes into master and use the protected signing flow. Debug-to-debug and debug-to-release certificate differences may require a backup and reinstall.

## KPA acceptance
1. Install v0.18.0, confirm system selector remains the default home page and only detected/pinned systems show.
2. Inspect a game and press SELECT; check favourite indicator. Back to systems > SELECT > right to Favourites, confirm title, correct platform and artwork when opened.
3. Play two games on different platforms, exit normally, open Recently played and confirm newest first. Check playtime after a minute of real gameplay; pause in the quick menu and ensure paused time does not count. Fast-forward should still report elapsed real time.
4. Confirm A opens the right game's inspect view, B returns to the same list, X unfavourites from the list. Check empty and single-entry views and long list scrolling.
5. Restart the launcher; verify favourites/playtime persist. Rescan after artwork/metadata updates, and verify identity survives. If removing/re-adding a ROM, verify it disappears/reappears without losing history.
6. Export saves/states/history ZIP. Reimport into a compatible development or permanently signed v0.18+ install before launching; verify existing saves and records are not overwritten.
7. Check PS1 BIOS, graphics, quick menu, save states, audio, and scrapers as regression checks.

## Phase 2.8.1 — Cobalt palette (v0.18.1)
- Early-2000s-inspired midnight indigo, graphite/slate surfaces, icy-blue selection accents and silver-white text, replacing the muted green look.
- Gentle top-lit gradient cards and metal-like case shells; no CRT scanlines on the launcher. Original system sprites, pixel heading typography, case geometry and layouts are retained.
- Applies the shared palette to library, system selector, ROM shelves, game inspection, settings, input diagnostics, BIOS/scraper/update dialogs and in-game quick menu. In-game rendering, shader colours and overlay readability remain separate.
- KPA visual checks: contrast on selected/unselected cards, game art, small-screen footer, scrolling lists, native dialogues, quick menu and gameplay rendering. Original v0.18.0 source remains preserved.

[Illustrative Cobalt system-selector mock-up](images/cobalt-preview.png) (palette and existing sprites, not a device screenshot).

## Phase 2.8.2 — Jet Black and Pearl White (v0.18.2)
- Pure neutral black (default) / white backgrounds. Grey/chrome panel gradients, early-2000s blue selection accents, per-console jewel-colour inserts, original pixel system art and headings supply the retro identity. No launcher-wide colour wash or scanlines.
- Settings > Appearance displays both miniature theme previews. D-pad chooses, A applies immediately, B returns to Settings. The global preference is saved independently of per-platform graphics and library data.
- Both themes propagate to the system carousel, game shelf/inspect, game library, scan progress, diagnostics, native BIOS/scraper/update/hotkey dialogs and quick menu. Emulator video, aspect, shaders, save states and audio remain unchanged.
- Check visibility on the KPA panel and verify the choice survives exiting/restarting, navigating to all menus, playing games, and app updates with compatible signing. Check API key input and the quick menu in both themes, plus white text contrast on dark and dark text contrast on light.

[Illustrative side-by-side appearance preview](images/neutral-preview.png) (mock-up, not an Android screenshot).
