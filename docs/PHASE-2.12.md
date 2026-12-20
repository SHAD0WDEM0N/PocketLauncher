# Phase 2.12 — Quick Access and modern typography (v0.22.0)

The user-verified v0.21.1 remains on `verified/phase-2.11.1`. The stable signing branch remains unchanged.

- The three original home cards and their outline artwork stay in place. SELECT (or the touchable footer hint) opens Quick Access, a matching three-card screen: Recently played, Favourites, Continue playing.
- Recently played combines existing retro play history with native app launches recorded from this build onwards. Only successful Android launch requests count; it does not request Android usage-access permissions or infer app playtime.
- Favourites shares existing ROM and app favourites; hidden or uninstalled apps and removed ROMs never appear. X toggles favourites in the list.
- Continue playing indexes completed slot 1–10 files under the installed core's pinned state namespace and ROM/disc identity. Newest state per game is shown with its slot and date. A attempts to load that existing state on the core owner thread before running gameplay. No automatic state creation, overwrite or silent fresh start. Invalid/rejected states report an error and can still be launched normally from Recently played or Retro.
- X on Quick Access or SELECT in its list opens the Android text-input search dialog. Query matches names, systems, or package names, including unplayed entries.
- Y or the sort control cycles Recommended, A–Z, Recently played and Most played/opened. The latter sorts retro games by recorded playtime and Android apps by number of launches, separately. All navigation remains usable without selecting PocketLauncher as default home.
- Pixel display typography is replaced by the system sans-serif with moderate semibold headings and title case. Existing layouts, controller glyphs, themes, system art and all five emulator cores are retained.

## KPA acceptance

- [ ] Install and open APK; check the three dashboard cards and readable modern typography in both themes.
- [ ] SELECT opens Quick Access; choose each card, B returns to the cards/home.
- [ ] Play a ROM and launch a native app; both appear in Recently played after return.
- [ ] Favourite retro and Android entries; X toggles favourite; hidden apps stay out of Quick Access.
- [ ] Save a game manually in the quick menu in multiple slots; Continue playing displays the latest.
- [ ] Resume the latest state in GB/GBA and PS1 (with BIOS); normal launching from Recent still starts normally.
- [ ] Delete a state or remove a ROM; stale entries disappear; rejected states show a clear error without a fresh boot.
- [ ] Search by title/system/app using the Android keyboard; filters and all sort orders work.
- [ ] D-pad, analogue and touch scroll smoothly, including long lists.
- [ ] Existing ROM scanning, graphics, hotkeys, settings, app catalogue, Home role, saves and artwork still work.

CI runs unit tests, builds the ARM64 debug APK and assembles Android instrumentation tests. Physical resume and visual tests remain pending. Permanent release signing is unchanged.
