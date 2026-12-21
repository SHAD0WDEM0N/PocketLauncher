# Phase 2.17.2 — Dreamcast CDI images (v0.27.2)

Owner device QA for v0.27.1 on Konkr Pocket Advance: 10/10 reported pass, including signed update, icon, title cleanup, artwork, per-system remapping, persistence, existing games and save states.

- Register DiscJuggler .cdi (case-insensitive) as Dreamcast in the automatic scanner and explicit Dreamcast folder. Never treat CDI as a PS1 image or playlist component.
- Create a safe single-member disc plan; preserve the extension through direct file descriptor/VFS access or compatibility staging. No conversion or removal of the source image.
- Check the little-endian final eight bytes of seekable CDI images for v2, v3 or v3.5 container signatures and a bounded session-table offset. Streaming providers defer validation to the completed compatibility copy; the scan does not unnecessarily read the entire image. The existing Flycast parser still validates sessions and tracks.
- Remove CDI extension and dump tags from display/scraping names, retaining meaningful title/disc qualifiers and region. Existing GDI/CHD identity, saves and controller profiles are unaffected.
- Pinned Flycast revision remains ec8e7148994762bc5f6778add4f460558a19c96a; the existing libretro core already advertises and implements CDI. User-provided real BIOS still required. No added core or bundled game, no change of signer or release channel. Existing pending public-distribution core review remains.

Device QA: update over v0.27.1, rescan SD card with a known-good self-boot CDI in the Dreamcast folder and another in the main root, boot each and inspect sound, controls, frame rate, artwork and names, test VMU/save states, repeat existing GDI/CHD/PS1 regression. Check no permanent ROM copy when seekable SD storage is provided. A valid DiscJuggler container is not a guarantee that every non-self-boot, unusual or corrupted image can boot. 
