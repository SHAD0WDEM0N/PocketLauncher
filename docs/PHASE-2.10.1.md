# Phase 2.10.1 — Dashboard artwork (v0.20.1)

Phase 2.10 (v0.20.0) was confirmed working on KPA and preserved on `verified/phase-2.10`.

## Changes
- Retro: original classic wired controller, dark D-pad, steel-grey shell, coloured face buttons.
- Games & Apps: four raised, colour-coded tiles representing games, media, apps and music.
- Settings: original steel-blue gear with a teal bearing.
- All artwork is native 48×48 RGBA pixel art with transparent backgrounds, bundled in drawable-nodpi and enlarged without texture filtering. The existing selection border, dashboard dimensions, labels and input behaviour are unchanged.
- Source artwork is reproducible with `python scripts/generate_dashboard_sprites.py` (Pillow).
- No app permissions, ROM scanning, emulator, scraping, save or settings changes.

## KPA visual and functional regression checks
- [ ] APK installs and opens on the home dashboard.
- [ ] New Retro, Games & Apps and Settings icons are crisp, distinct, and unclipped.
- [ ] Icons remain legible on Jet Black and Pearl White, selected and unselected.
- [ ] Left/right and A navigation, B return and START settings still work.
- [ ] Retro opens existing systems; Android apps open normally; Settings opens native Android Settings.
- [ ] Existing library, preferences, saves, cached artwork and emulator graphics profiles are retained.

This is a development build; the permanent signing migration is unchanged.
