# Phase 2.12.1 — Home recents and case favourites (0.22.1)

- Keep Retro, Games & apps and Settings on Home. Add Recently played only when an indexed retro game has history or a complete compatible state, or a visible Android game launched from the launcher has history. No separate Quick access, Continue playing or retro Favourites screen. SELECT still opens optional universal search directly.
- A in Recently played loads the newest complete compatible manual or automatic state; a game with no state opens normally. B returns to Home. Android games launch normally; PocketLauncher cannot restore their process state. Android's existing app management/favourites filter is unchanged.
- X toggles favourites on the ROM shelf; SELECT still toggles inside inspection. Existing favourites now show a gold highlight star at the projected upper-right corner of the case. No modification to cover artwork stored on disk.
- On a graceful stop after gameplay, save a dedicated atomic `resume.state` under the existing core/ROM namespace. Slots 1–10 are unchanged. Resume is identity checked, and invalid states fail explicitly; open via Retro to start normally instead. This is not crash recovery and unsupported serialization can fail without replacing the previous good state. Save transfer includes the dedicated file.
- Home and app styling, per-platform settings, ROM data, artwork and emulator functionality remain unchanged.

KPA validation: fresh library hides card; old played/saved games appear; direct launch with no state; exit and resume exact position; manual slots unchanged; X/SELECT star appears on shelf and inspection; B returns Home; missing ROM and hidden apps excluded; both themes and controller navigation; test PS1 separately, including disc switching.
