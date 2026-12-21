# Phase 2.16 — tester diagnostics and licence review

Development branch: `dev/phase-2.16-diagnostics`. Candidate version v0.25.1 (58). The signed v0.25.0 master candidate and Play Protect appeal are unchanged; this branch is a development build, not a public release or a signed in-place update.

## Tester report

From launcher Settings (START), open **Tester diagnostics**. The preview includes app version, device manufacturer/model, Android version and API, primary ABI, physical display mode and refresh rate, density, advertised GLES support, last actual observed GL identity and GPU-test result, latest retro session (system/core revision, renderer, disc access mode, scale, shader, viewport, FPS/speed, audio status and bounded diagnostic event categories).

- A / Copy: explicitly copy the previewed report.
- X / Share: from launcher Settings only, open the Android share sheet.
- D-pad up/down: scroll; B / Close: dismiss.
- From an active game, Quick menu → Display & graphics → Overlay → Tester report (copy). Sharing is deliberately not offered there because launching another Android Activity stops the current gameplay session.
- Run the existing GPU diagnostics test if GPU identity has not been measured, then return to the report. Software GLES presentation and PSP native GLES also record an observed driver identity.
- Recent measurements and categorical errors are process-local only; closing the process loses them. They are sampled once per existing gameplay performance interval even when the overlay is disabled. The report does not contain raw logcat, ROM names, filenames, paths, game hashes, user IDs, API keys, device serials, saves, or network details. Nothing is uploaded automatically. Review the preview before copying/sharing.
- The report is a point-in-time snapshot. Measurements are not made while paused, and missing fields are explicitly noted. A crash which terminates the process cannot be recovered from this in-memory report.

## Acceptance

- Open report with an empty library; model/API/display/version display correctly. Missing GPU/game data is clear.
- D-pad scroll, A copy, B close; paste into a text editor and verify contents; X share opens the Android share chooser without automatic submission.
- Run GPU test, return to Settings, verify real GPU identity and result; test cancellation.
- Launch GB/GBA, SNES, PS1 and PSP, allow a few seconds for measurement, copy report in quick menu, exit normally. Check system/core, renderer, scaling, FPS/speed, storage mode and PSP resolution. Disable the overlay and confirm report still samples. Reopen game and confirm last session resets.
- Switch software renderer to Canvas and back; verify measured renderer. Confirm direct SD-disc launch and compatibility-copy mode when appropriate.
- Copy from quick menu, close report, resume without losing session; no external activity must launch from gameplay.
- Run existing controller, save-state, audio/graphics and quick-menu regressions. Check report contains no ROM paths or credentials, and process restart clears session data.
- Do not uninstall the permanently signed v0.25.0 to install a debug artifact. Device testing of a signed candidate follows authorisation after the current Play Protect appeal.

## Licensing

See [the updated licence inventory](LICENSING.md). Snes9x and Genesis Plus GX restrictions remain an unresolved release blocker. Source review is not legal sign-off. No core replacement or public binary release is part of this phase.
