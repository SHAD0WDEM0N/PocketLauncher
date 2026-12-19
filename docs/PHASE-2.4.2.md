# Phase 2.4.2 — v0.14.2

KPA-verified v0.14.1 preserved on verified/phase-2.4.1. No emulator-core, library, artwork or save-path changes.

Quick menu > Display & graphics > Overlay:
- FPS counter: native core steps per second.
- Speed counter: measured core FPS divided by the native FPS reported by the loaded core, expressed as a percentage. Works with 50 Hz, fractional refresh and fast forward; actual speed can be lower than the requested speed.
- Rendered FPS: newly presented gameplay frames per second; distinct from core FPS and not the display hardware refresh rate.
- Detailed diagnostics: existing verbose report, including renderer, audio and input diagnostics.

Independent per-platform preferences; all off by default. Small translucent top-right overlay, hidden while quick menu is open. Measurement windows reset across pauses, resumes and fast-forward transitions. Reset display restores defaults for the current platform, including overlay toggles.

## KPA checks
- Each toggle independently shows only the requested values; disable all and confirm the screen is clean.
- Normal speed roughly 100%, fast forward roughly 200% if the device can keep up; display/render FPS may be capped below core FPS.
- Pause in quick menu, then resume and wait a second; readings exclude time spent paused.
- Verify overlay preferences persist across relaunches independently on GB, GBC, GBA, NES and SNES, and reset only the current platform.
- Test OpenGL ES and Canvas, existing shaders and save states.
