# Permanent signing and in-app updates

Starting with v0.24.5, master is the validated development baseline and all master CI builds require the permanent signing key. Android requires a matching signing identity and package ID for in-place upgrades. Earlier CI APKs used ephemeral debug keys. A new permanent key cannot replace a differently signed installed APK. Keep the old APK installed until you have verified your backups and obtained the first signed APK.

## One-time key setup (repository owner)

On a trusted Windows PC, install Java (JDK 17 or later, with keytool on PATH) and GitHub CLI. Sign in with the repository owner account:

```powershell
gh auth login
Invoke-WebRequest https://raw.githubusercontent.com/SHAD0WDEM0N/PocketLauncher/master/scripts/setup-signing.ps1 -OutFile "$env:TEMP\PocketLauncher-setup-signing.ps1"
```

Review the script before executing it. Run:

```powershell
& "$env:TEMP\PocketLauncher-setup-signing.ps1"
```

The script creates a PKCS12 key outside the repo if no signing credentials exist, validates the password, pins the SHA-256 public certificate in the repository variable `POCKETLAUNCHER_SIGNER_SHA256`, uploads the two encrypted GitHub Actions secrets `POCKETLAUNCHER_KEYSTORE_BASE64` and `POCKETLAUNCHER_KEYSTORE_PASSWORD`, and dispatches Android CI. Never paste credentials into chat, commit the keystore, or regenerate it. Keep the key in `%USERPROFILE%\.pocketlauncher-signing\pocketlauncher.p12` and its password in secure offline backups. If secrets already exist and you don't have the original key, the script stops rather than silently replacing it.

Master builds verify the pinned identity before spending time compiling, sign and verify the APK, then upload `PocketLauncher-SIGNED-ARM64`. Missing or mismatched signing credentials fail the build; no debug APK is offered as a master update. PR/develop builds remain debug-only and must not be installed over the permanently signed app. Use signed master candidates for every device test going forward. Master CI compiles the release APK once, runs unit and native regressions, verifies ARM64 libraries for all six cores (including PPSSPP), and checks the embedded signing certificate. A failed signing check never falls back to an ephemeral debug key.

## One-time migration from development APK

1. Close any game normally so battery saves and memory cards flush.
2. On the currently installed development APK, open Settings > PocketLauncher update > Export game saves / states, and save the ZIP to Downloads or an SD card. Check that it exists outside app-private storage; copy it to a PC as an extra backup and inspect the ZIP entries. **Do not uninstall** until your backup is verified.
3. If available, make an additional full debug application-files backup with adb, e.g. Windows PowerShell from a backup directory:

    adb devices
    cmd.exe /d /c "adb exec-out run-as com.example.pocketlauncher tar -cf - files shared_prefs > PocketLauncher-debug-backup.tar"
    tar -tf PocketLauncher-debug-backup.tar

   Verify the tar contents. Keep it private; it may include BIOS, metadata, artwork and settings. It is a reference/emergency backup, not a supported automatic restore into the release APK.
4. Download the first `PocketLauncher-SIGNED-ARM64` artifact from Actions, unzip it, and try installing `PocketLauncher-ARM64.apk` normally. If Android reports a signing conflict, verify the backups again, then uninstall only PocketLauncher and install the signed APK once.
5. Before launching ROMs, use Settings > PocketLauncher update > Import game saves / states and select the exported ZIP. Re-select the original ROM folder, relink manually mapped systems, and reimport your owned PlayStation BIOS if needed. Check state and battery saves. No external ROM files are deliberately removed by uninstalling this app, but private artwork/cache/settings/BIOS and storage permissions may need to be restored or recreated. The save export includes supported battery RAM, RTC, non-PSP save states, game history, the shared PS1 card and PSP Memory Stick in-game saves. It excludes PSP emulator save states, BIOS and arbitrary app files. Make a normal in-game save in each PSP title you want to keep before exporting. An ADB backup of the development APK is an additional private reference, not an automatic restore tool.
6. On future updates, install the new signed APK directly over the current signed app without uninstalling. Version codes must increase.

## Stable release & in-app updates

Every master CI build automatically produces a signed candidate; it does not automatically publish. After KPA testing, run Actions > PocketLauncher signed release on master, with publish checked, to publish a stable release using the same permanent key. Keep incrementing versionCode/versionName. The stable workflow checks the same pinned certificate and does not publish debug or unsigned APKs.

Settings > PocketLauncher update > Check GitHub for updates checks the public latest stable release, downloads the named ARM64 APK, verifies package name, increasing version code, version name, same signing certificate and GitHub SHA-256 digest when available. Android requires installation confirmation and may ask you to allow installs from PocketLauncher. Return to the updater and choose Install downloaded update if permission was needed. No silent update and no download from Actions ZIP artifacts.
