# Permanent signing and in-app updates

The repository previously built debug APKs on ephemeral GitHub runners. Android updates require the same package name and signing certificate. A new permanent key cannot replace an old APK signed with a different debug key. Do not uninstall until backups are verified.

## One-time key setup (repository owner)

Install Java (keytool) and GitHub CLI on a trusted PC. Run gh auth login, then scripts/setup-signing.ps1 from the repository. It creates a PKCS12 key outside the repo and uploads the two GitHub Actions secrets, without printing the key or password. Do not share them. Preserve the original keystore and password offline; never regenerate for future updates. If the original installed debug signing key is available and you deliberately choose to migrate with it, contact the maintainer before creating a new key.

Open Actions > PocketLauncher signed release > Run workflow on master. Leave publish unchecked to get the permanently signed candidate APK for testing. Once verified, run again with publish checked to publish stable release. Subsequent releases must increment both versionCode and versionName. Ordinary CI artifacts are development/debug APKs, not updates for the permanently signed version. No unsigned or debug APK is published automatically.

## Preserve current game saves before first signed install

Exit the game normally first. Existing v0.12.3 is a debug APK; with USB debugging authorized, use Windows PowerShell from a backup folder:

    adb devices
    cmd.exe /d /c "adb exec-out run-as com.example.pocketlauncher tar -cf - files/libretro > PocketLauncher-libretro.tar"
    tar -tf PocketLauncher-libretro.tar

Verify the archive contains your battery.sav and slot-*.state files; do not uninstall if adb/run-as or archive validation fails. Extract on PC and create a ZIP containing only saves/ and states/ directories (retain all hash subfolders). For example:

    New-Item -ItemType Directory -Force .\migration | Out-Null
    tar -xf PocketLauncher-libretro.tar -C .\migration
    $folders = @(".\migration\files\libretro\saves", ".\migration\files\libretro\states") | Where-Object { Test-Path $_ }
    if ($folders.Count -eq 0) { throw "No save folders found" }
    Compress-Archive -Path $folders -DestinationPath .\PocketLauncher-saves.zip
    adb push .\PocketLauncher-saves.zip /sdcard/Download/

Keep the original tar and ZIP somewhere safe. After installing the permanently signed APK, import the ZIP from Start > PocketLauncher update > Import game saves / states BEFORE launching any ROM. Select your original ROM folder again, then check your states. Existing saves are never overwritten by import. Artwork, metadata, library URI grants and settings may need to be recreated after the one-time signing migration. Your ROM files outside the app are not deleted by uninstalling the app. Subsequent same-key updates retain app data. The export/import feature handles mGBA, FCEUmm and Snes9x battery RAM, RTC and states only; no keys or ROMs.

## Updating

Settings > PocketLauncher update > Check GitHub for updates. It checks the public latest stable release, downloads the named ARM64 APK, verifies package name, increasing version code, version name, same signing certificate and GitHub SHA-256 digest when available. Android still requires installation confirmation and may ask you to allow installs from PocketLauncher. Return to the updater and choose Install downloaded update if permission was needed. No silent update and no download from Actions ZIP artifacts.
