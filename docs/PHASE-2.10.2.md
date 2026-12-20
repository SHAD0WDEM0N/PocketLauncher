# Phase 2.10.2 — Dashboard artwork refinement (v0.20.2)

KPA feedback: the real dashboard icons appeared too small and pale compared with the first enlarged preview.

- Icon slot is now up to 110 scaled dp (previously 73) and capped to 58% of card height (previously 43%). Full-height cards use approximately 109 versus 73 scaled dp, an approximately 49% increase in visual size.
- Original 48×48 sprites redesigned with bold navy outlines, cool steel and saturated blue/teal/amber/violet colour details. Games & Apps symbols have thicker silhouettes; the controller has larger controls; the gear has a clearer inner bearing.
- Shorter icon-to-title gap; the three card dimensions, titles, subtitles, status/footer, navigation and theme palettes are otherwise unchanged.
- Pixel-art scaling keeps `FilterQuality.None`, with transparency and no network assets.
- Previous development build remains recoverable at `backup/phase-2.10.1`.

## KPA checks

- [ ] Artwork is noticeably larger, without clipping or crowding labels.
- [ ] All three icons read clearly on black and white themes and when focused.
- [ ] D-pad, analogue, A/B and START work as before.
- [ ] Existing ROMs, favourite/hidden apps, saves and settings retained.

The reference artwork is previewed at representative on-device card proportions rather than as a magnified icon mockup. Actual KPA display appearance still needs physical verification.
