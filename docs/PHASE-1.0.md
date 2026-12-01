# PocketLauncher 2.0 — Phase 1.0
Primary target: AYANEO Pocket S 1K, 1920x1080 landscape, ARM64. UI uses responsive dp rather than forcing physical resolution.
Secondary targets deferred: Pocket Micro 1, Mangmi Air Y, Retroid Pocket G2 and Pocket 4 Pro.
One design direction: Pocket Collection, inspired by Beacon navigation and AYASPACE 2 Android Pocket Museum. No extra themes.
Legacy source: legacy/phase-0.
Baseline verifies app boot, immersive landscape, D-pad menu, A/B settings diagnostic, JNI readiness. JNI readiness is not emulation readiness; no core or ROM execution yet.
Build: GitHub Actions Android CI; artifact PocketLauncher-Phase1.0-ARM64.
