# Phase 2.13.1 — Automatic store shortcut and colour hardware art (0.23.1)

Base: tested Phase 2.13 (0.23.0).

## App Store shortcut
- Auto is the default (START → Personalisation → App Store shortcut).
- Check the installed, visible launcher components for Google Play and Aurora Store. Resolve the Android marketplace-link intent, with a visible Google Play fallback and then Aurora. Android’s chooser or an unsupported handler is not treated as a store.
- Explicit Play or Aurora mode only shows that selected store; neither store installed means no visible store card. Disabled removes the automatically managed pin; user-created pins remain independent.
- Existing manual pins are not duplicated or taken over. The automatic pin respects the same twelve-pin limit, uses the application icon and can be reordered. Switching auto-managed stores replaces the old pin at its original position. Missing/hidden stores never display; if no replacement exists the saved slot remains available for reinstall.
- Unpinning the selected store disables automatic pinning until explicitly re-enabled. No app installs, no extra Android permissions and no changes to Android's defaults.

## Colour hardware
- Nine original multi-colour vector illustrations, softened silhouettes, contrasting displays, hardware-specific colours and restrained shading.
- Colour hardware replaces the Phase 2.13 default outline style on upgrade. Classic pixel preferences remain intact; both outline and pixel styles remain selectable.
- These are launcher illustrations, not screenshots or official logos. All artwork is embedded in the APK.

## KPA checks
- Existing v0.23.0 preferences, pins, games, graphics and saves survive upgrade.
- Installed store appears automatically within the home carousel; launch using A; reorder/unpin and restart.
- Change store shortcut mode; disable/re-enable; verify no duplicates.
- Compare Colour hardware on Jet Black and Pearl White; compare Outline and Classic pixel.
- Check Recently played, resume, quick menu and normal gameplay.
