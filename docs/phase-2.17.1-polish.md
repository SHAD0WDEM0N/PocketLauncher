# Phase 2.17.1 — Dreamcast titles, controller profiles and console art (v0.27.1)

The owner confirmed Dreamcast games boot and play on the Konkr Pocket Advance (including Crazy Taxi). Manual states/VMU persistence and other devices are still pending explicit confirmation.

- Clean the display titles of previously indexed and newly scanned Dreamcast discs. Remove GoodDump version/publisher/TV/region/checksum tags, preserve legitimate title qualifiers and disc numbers, preserve the original content URI, filename, disc plan, hash, history and existing artwork. Prefer regional cover guesses and exact-title index matching. The games are not moved or renamed.
- Original full-colour Dreamcast console drawing and matching outline; non-outline styles use the detailed colour drawing as for PSP.
- Quick menu > Controls > Remap controls. Select a physical button and choose a core input, or Unassigned. Occupied destinations swap automatically. Persist per platform using the existing platform preference namespace; raw navigation and quick-menu hotkeys remain unchanged.
- Existing preset selections are migrated. New Dreamcast profiles default to matching A/B and X/Y printed labels; other platforms retain their previous standard layout. Presets and confirmed reset are available. Proportional Dreamcast analogue trigger values follow remapped trigger destinations. Stick axes remain unchanged. Core inputs unsupported by a system are identified as unused.
- Same package, signer, build core revisions and state namespaces as v0.27.0. No public release or new core is admitted.

QA: update in place; verify titles without rescan; rescan missing Dreamcast artwork; inspect both icon styles; verify Dreamcast A/B and X/Y, triggers, remap one button, restart and launch a second game, validate another system remains unchanged, reset Dreamcast mapping, confirm quick-menu shortcut and navigation still work. Smoke-test each existing core. 
