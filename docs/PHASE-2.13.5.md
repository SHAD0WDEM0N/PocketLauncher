# Phase 2.13.5 — artwork reliability (0.23.5)

- Automatic covers are attempted across systems in round-robin order, including unmatched ROMs, within the existing approximate 60-second cover budget.
- Exact region-preserving filenames are tried against the Libretro cover CDN and raw repository before using the GitHub tree API. Search only the Named_Boxarts subtree rather than the entire repository; keep stale usable indexes and retry unavailable indexes on a new manual scan.
- TwilightBoxart's own identification and cover fallback behaviour is unchanged; it benefits from the improved Libretro original-resolution lookup. TheGamesDB remains unchanged.
- Existing valid artwork, metadata, ROM identities, BIOS, saves, graphics settings and core binaries are unchanged.
- No ROM bodies are sent to providers.

## KPA test
1. Install development APK; keep existing data.
2. Settings → Scraper settings → Libretro → Find missing covers. Test at least one missing cover per installed platform, including NES, SNES, Sega and PS1. Confirm existing GB/GBC/GBA covers remain.
3. Try TwilightBoxart as a regression check. Read Last scraper report if a title still fails; filenames/regions and network availability matter.
4. Rescan / refresh artwork and verify non-GB systems receive artwork attempts. Confirm game launches, quick menu and save-state resume remain functional.

The fix removes identified code-level failure modes, but live provider availability and specific game matches require device testing.
