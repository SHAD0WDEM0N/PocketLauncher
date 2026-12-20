# Phase 2.11.1 — App catalogue scroll optimisation and controller glyphs (v0.21.1)

Device-verified v0.21.0 is preserved on `verified/phase-2.11`. Master and permanent signing remain unchanged.

- Replace the cancel/restart tween with one frame-clock-driven scroll owner that reads live focus targets.
- Limit per-frame speed, reveal only the required part of the row, and stop at catalogue boundaries (no first/last wraparound). Retro carousel and tab navigation keep their existing wrap behaviour.
- Preserve touch scrolling and fling; after a touch scroll settles, align controller selection to a visible app without opening it.
- Reuse cached icons immediately, preload neighbouring rows asynchronously, and keep the bounded 8 MiB icon cache. Cache panel gradients and isolate focus state per tile so unrelated cards do not redraw on each direction press.
- Controller footers now show circular A/B/X/Y buttons with subtle red/yellow/blue/green accents adapted to the selected appearance, a shaped directional pad, and pill-shaped Start/Select buttons. Shoulder labels remain unchanged. No card layout, control mappings or system artwork changed.

## Device acceptance checklist

- [ ] APK installs; existing default-home selection and application icon remain correct.
- [ ] Games & Apps moves one row at a time; holding down/up remains smooth, and reversing responds immediately.
- [ ] Scrolling stops at first/last row without wrapping unexpectedly.
- [ ] Returning to a recently visited row shows cached app icons immediately.
- [ ] Touch drag/fling is uninterrupted; after settling, A opens the highlighted visible app.
- [ ] Filters, favourites, hidden apps, app management and native app launching still work.
- [ ] Controller hints are legible on both Jet Black and Pearl White, with circular face buttons and D-pad artwork.
- [ ] Retro system/game navigation, quick menu, saves, settings, system Home and artwork remain intact.

CI checks JVM unit tests and assembles the ARM64 APK and instrumentation APK. Physical UI motion and glyph legibility must be verified on KPA.
