# Phase 2.9.1 — Box collection polish (v0.19.1)

Following successful KPA installation and feedback on the v0.19.0 media views, the library uses only the platform-specific physical boxes (PlayStation jewel cases). The existing scrapers supply cover artwork, not cartridge or disc labels, so those alternative views and R2 switching have been removed. The former per-system media choice is no longer read or written; an upgrade automatically shows boxes, without modifying ROMs, artwork or saves.

## Inspection
- A opens inspection, A plays, B returns, X manually matches artwork, and SELECT favourites.
- Only the inspected box gently sways left/right and bobs vertically. A 5.6-second seamless cycle uses ±12 degrees yaw, 3–7 degrees pitch, and ±1.2% canvas translation. The cover always faces the viewer.
- D-pad/left stick, Y and R2 no longer rotate, reset or switch the inspected model. D-pad/stick browsing, L1/R1 system navigation and in-game controller controls are unchanged.
- Animates only in the foreground inspection screen. The animation state is read in the existing Canvas draw pass, not in layout or bitmap generation.
- Existing Jet Black/Pearl White themes, all nine box profiles, background scraping, game history, game saves, BIOS and gameplay OpenGL/Canvas graphics remain unchanged.

## KPA acceptance
1. Install v0.19.1. Check the system selector and existing artwork, saves, graphics and collection settings.
2. Open GB/GBC/GBA and at least one landscape box (SNES), plus PS1. R2 does nothing on the shelf or inspection; only boxes/jewel cases are displayed. Verify artwork remains undistorted.
3. Inspect a game for two or more animation cycles. Check gentle horizontal and vertical movement, no full spin, front cover always visible and no visible jump at the cycle boundary.
4. Press D-pad/stick directions, Y and R2 in inspection: game selection and animation stay unchanged. A launches, B returns to the same game, X matches, SELECT favourites. In the shelf verify normal scrolling/wrap.
5. Open/exit a game, switch themes, launch while scraping, and verify BIOS and save states/gameplay continue normally.

Permanent signing remains deferred; this is a development APK. Back up before uninstalling if the prior certificate is incompatible. The original v0.19.0 implementation is preserved in backup/phase-2.9.
