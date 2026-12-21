# Phase 2.17 — Dreamcast integration candidate (v0.27.0)

This branch is for the owner's upgrade testing only; it is not a public release or compatibility claim. The same ARM64 package and release signer as v0.26.1 are required. Existing core pins and state namespaces are unchanged.

- Pinned Flycast source build: ec8e7148994762bc5f6778add4f460558a19c96a. The unmodified source probe passed ARM64 ABI, required exports, and 16 KiB ELF alignment. The patched build is independently gated.
- The retail-disc build removes embedded arcade flash, printer images/fonts and BIOS-derived font resources from its generated resource library. HLE BIOS, arcade and ELF boot are rejected. No Dreamcast BIOS or ROM bundled; import a verified user dump (2 MiB, MD5 e10c53c2f8b90bab96ead2d368858623).
- GDI entries and their validated BIN/RAW tracks are grouped. CHD is shared with PS1, so use Settings > Manage systems > Dreamcast, or a Dreamcast-named folder under the main library root.
- Prefer read-only seekable SD storage VFS aliases, with the existing bounded compatibility-copy fallback.
- Native GLES rendering at 640×480, aspect modes, audio, controller including trigger axes, shared VMU files, and experimental manual states (64 MiB maximum). Automatic Dreamcast resume is intentionally disabled until manual states and surface lifecycle have passed device QA. No Dreamcast shaders or resolution selector yet.
- UPnP and DCNet disabled; no support claimed for online or arcade play.
- Full dependency and combined distribution review still required. Candidate status is not legal approval; the public release gate remains closed.

## Owner QA
1. Upgrade from v0.26.1 without uninstalling. Confirm existing library, art, settings, saves and state slots.
2. Import own verified Dreamcast BIOS via Settings > BIOS. Scan a GDI folder and explicitly mapped CHD folder; confirm tracks don't appear as games and PS1 CHDs stay PS1.
3. Boot one GDI and one CHD. Confirm first frame, audio, controls, trigger pressure, 4:3 original and native stretch, FPS and renderer diagnostics. If direct access fails, report whether compatibility copy repairs it.
4. Hold Start + Select for 250 ms; resume and exit. Reopen, load an in-game VMU save and test manual slots only after gameplay.
5. Test a second game, and repeat GB/GBC/GBA, NES, SNES, MD, SMS, GG, PS1 and PSP smoke tests. Review crash or diagnostic output before public release.
