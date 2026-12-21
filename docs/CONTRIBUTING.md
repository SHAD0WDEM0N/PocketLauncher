# Contributing to PocketLauncher

PocketLauncher is a publicly developed Android handheld project. We welcome constructive feedback, real-device compatibility reports and proposed improvements.

## Where things belong

| Location | Purpose |
| --- | --- |
| `app/src/main/java/com/example/pocketlauncher/` | Launcher, library, Android app catalogue, controls, graphics settings, saves and updates. |
| `app/src/main/cpp/` | Integrated native emulation host and GPU rendering. |
| `app/src/main/res/` and `app/src/main/assets/` | Application resources and runtime data. |
| `app/src/test/`, `app/src/androidTest/`, `tests/` | Regression tests and device-test support. |
| `scripts/` | Reproducible core builds, APK signing and validation helpers. |
| `.github/workflows/` | Build and release automation. |
| `docs/` | Development milestones, test notes, signing and release guidance. |
| `third_party/` (local/generated) | Pinned upstream core checkouts created by the build scripts, not committed as nested repositories. |

Keep pull requests small and focused. Behaviour changes should be tested on the relevant systems and include regression coverage where possible. The v0.25.0 signed release candidate remains preserved as a tested artifact; avoid broad changes to rendering, native state handling, app identity or the signing process during release validation.

## Reporting issues

Use [GitHub Issues](https://github.com/SHAD0WDEM0N/PocketLauncher/issues) with the device, Android and PocketLauncher versions; the affected system or feature; reproducible steps; and relevant screenshots or diagnostics.

Do not commit ROMs, BIOS files, game saves, local IDE or agent-session files, APK signing credentials, API keys or build outputs. The official signing key is owner-controlled and must never be shared. The automated signed-APK audit is a release gate, not a substitute for security review.

## Contributions and licences

We intend to keep the launcher open to community development. Respect the rights and licence conditions of all upstream components. Do not introduce code or assets with unclear redistribution rights; identify third-party source and applicable licences in contributions. The [licensing inventory](LICENSING.md) describes the items still under review before public binary distribution.

Community builds are not official PocketLauncher releases. Never distribute a build under the impression that it is the owner-signed official APK.

Before any new emulator core or revision can enter a combined APK, follow the [core admission policy](CORE-ADMISSION.md) and update the [pinned inventory](core-inventory.json). Candidate status is not approval for public release; the CI publication gate requires review and the final launcher licence.
