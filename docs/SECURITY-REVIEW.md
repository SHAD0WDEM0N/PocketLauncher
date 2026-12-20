# Phase 2.15.1 — public test security review

## Status
The first permanently signed v0.24.5 APK showed a Google Play Protect “Harmful app blocked” warning on the Konkr Pocket Advance. Do not disable Play Protect for public testers. The developer opted to retain the user-initiated GitHub updater while investigating, rather than remove functionality before establishing the cause.

On 2026-12-20 the exact signed v0.24.5 and v0.24.7 CI artifacts were retrieved and inspected locally. Both matched their supplied SHA-256 file and reported the same permanent signature in CI's successful apksigner verification. The binary manifests were decoded and compared; both have the same permission set, exported component inventory, SDK levels and source notices. Both passed the new structural security gate. This does not establish that either build is malware-free, explain the Play Protect warning, or establish a Google Play Protect approval.

| Item | v0.24.5 (reported blocked) | v0.24.7 (tested upgrade) |
|---|---|---|
| Version code | 54 | 56 |
| CI run | [50682216076](https://github.com/SHAD0WDEM0N/PocketLauncher/actions/runs/50682216076) | [50688160287](https://github.com/SHAD0WDEM0N/PocketLauncher/actions/runs/50688160287) |
| APK SHA-256 | `7a00860f2e30704f4894d10e76e92c07b7a70568d7dc60580e6fbca70f7334a5` | `a537e4f57c73cb6720210fb6370ef0042bbfda1d2761b535fe97592c31be8bff` |

Package: `com.example.pocketlauncher`. ARM64, min SDK 26, target SDK 36. Public signer certificate SHA-256: `9247c0ba3682411498adf478bf5b3c35f9407a43a63997ac43f7ed295d9dd37f` (this is the certificate hash, NOT an APK hash).

## Findings
- Merged manifest declares INTERNET, REQUEST_INSTALL_PACKAGES (explicitly retained for user-confirmed self-updates from GitHub), and the app-specific signature-protected AndroidX dynamic receiver permission. No SMS, contacts, microphone, location, accessibility service, broad storage or overlay permission was found.
- The main launcher activity intentionally accepts launcher/home intents. AndroidX ProfileInstallReceiver is exported with the privileged DUMP permission. Both diagnostic activities and both providers are non-exported; update FileProvider covers only the app's private updates cache via temporary URI grants.
- Release is not debuggable, backup is disabled, target SDK is modern. No cleartext or custom network-security override was present.
- Network use reviewed in updater and scraper clients: HTTPS official GitHub release endpoint and constrained download redirects; current updater checks package, version, installed signing identity and checksum when GitHub supplies it, and hands off to Android's confirmation UI. Scraper API key storage uses AES-GCM with AndroidKeyStore. Artwork scraping may send game title or metadata to selected third-party providers; this needs clear disclosure in public release documentation.
- Six native emulator cores are compiled from fixed upstream source revisions, with source notices and licenses packaged. Nine ARM64 ELF libraries were found (six cores, native host, GPU test, AndroidX graphics path). APK and PPSSPP runtime ZIP CRC checks passed. No embedded installers or game disc images were found in the checked ZIP entries. Native libraries were inventoried and hashed, not exhaustively reverse-engineered or scanned.
- The updater's installer permission is a sensitive permission and Google Play restricts its use for self-updates; this is an off-Play GitHub distribution. Presence alone does not establish that it caused the warning. If offering Google Play distribution later, review the policy and use a Play-compatible update mechanism.
- Before public release, review all upstream license obligations (including non-commercial restrictions on Snes9x/Genesis Plus GX), privacy disclosures, and source distribution. No ROMs or user-provided BIOS files should be distributed.

## Automated security gate
Signed CI and manual release workflows now run `scripts/audit_signed_apk.py` against the actual signed APK and SDK APK Analyzer's merged manifest XML, after apksigner verification. It checks the precise permission and exported-component allowlists, custom signature permission, providers, SDK/runtime flags, APK ZIP integrity, expected ARM64 ELF libraries, pinned core notices and bundled PSP asset archive. Seven negative/positive fixture tests guard the policy. An unexpected library, permission, or exported entry requires explicit review and an intentional gate update. Signed artifacts include a machine-readable audit report and merged manifest. A gate pass is not a Play Protect verdict.

## Google review
Official guidance: https://developers.google.com/android/play-protect/warning-dev-guidance
Appeal form: https://support.google.com/googleplay/android-developer/contact/protectappeals
The form requests the SHA-256 of the APK submitted to VirusTotal. Use the exact version which produced the warning, not a different build or the signer fingerprint. VirusTotal public submissions can be shared with security partners and customers; only the owner should approve that distribution. Upload the APK only, never the signing key, password, ROMs or saves. No sample was sent to VirusTotal and no appeal has been submitted.

Suggested appeal text (review and adapt to match observed warning):

> PocketLauncher is an Android controller-first game library and local emulator frontend under development by Upkite Studios. Our permanently signed v0.24.5 candidate displayed a Play Protect "Harmful app blocked" warning on a Konkr Pocket Advance. We request review of the exact APK identified by the supplied hash. Source: https://github.com/SHAD0WDEM0N/PocketLauncher . The application requests Internet access for selected artwork services and GitHub update checks. Its install-package permission is used only for user-initiated updates, downloaded from the project's official GitHub release and checked against the installed signing certificate before presenting Android's confirmation. There is no silent install. The build uses pinned upstream emulator sources. We reviewed the merged manifest and APK inventory and are happy to address any underlying security issue. Please reassess this classification.

If later v0.25.0 or other candidate is flagged, use its own APK hash and describe that specific observation. Keep public release on hold until testing and the security warning have been addressed.
