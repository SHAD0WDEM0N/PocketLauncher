# Phase 2.4.1 — v0.14.1

KPA feedback: five platform cards were squeezed together, and initial imports were held behind slow online metadata/cover requests.

- The system selector has three large visible cards, centred selection, shared scrolling position, smooth wrap and readable two-line labels. All five platforms remain accessible.
- Local ROM discovery, hashing and persistence complete before any HTTP calls. Cached metadata/art and game selection are retained. Matching results checkpoint per platform and cover batches. A failed/aborted online stage leaves the saved local library playable.
- Automatic metadata requests fetch only the No-Intro catalog per unmatched platform, reuse previously cached auxiliary fields, and parse large DAT catalogs line by line. Auto artwork is limited to a 60-second network budget after platform metadata. Explicit scraper providers remain accessible for deferred/missing covers.
- Online status is a compact in-layout panel rather than obscuring the selected card. Press Y on the collection/system selector to stop optional matching; Start still opens settings. Blocking network reads can take several seconds to unwind.
- No changes to emulator core binaries, save locations, graphics settings or signing.

KPA: import NES/SNES with network available and with Wi-Fi disabled; confirm counts appear before matching, play while matching, skip online, relaunch and verify persistence. Test wrap across all five systems, labels and no center overlay, all three scraper providers and existing games.
