# Phase 2.15.1 — security review and global quick menu shortcut
v0.25.0 (version code 57). Preserve the signed v0.24.7 renderer and save namespaces. See [security review](SECURITY-REVIEW.md).

Settings > Quick menu shortcut now lists Global default first. Systems without their own shortcut/hold time inherit the global values (factory default D-pad Left + B, 750 ms). Any existing per-system overrides remain; set a different per-system chord or hold time if desired. Use global shortcut removes that system's overrides. Apply global shortcut to all systems clears the known systems' overrides only after confirmation. The physical hotkey tracking and hold behaviour are unchanged.

Acceptance:
- In-place install from v0.24.7 retains data and permanent signing.
- Set global shortcut and hold time; launch two formerly uncustomised systems and verify both inherit.
- Change one system only; verify global remains active on other systems. Use global shortcut restores inheritance.
- Apply global to all systems prompts confirmation and makes custom systems follow global. Test cancel and confirm.
- Check disable, default reset, hold time, controller gameplay, quick-menu close and existing saves.
- Check if Play Protect warning appears on this exact build; report wording and device. Do not switch off Play Protect for public distribution.
- Confirm normal updater check (no published release yet), GPU/Canvas and PSP. Do not publish the APK yet.
