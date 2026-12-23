#!/usr/bin/env bash
# Sign a release candidate with the one permanent owner-controlled key.
set -euo pipefail
umask 077
: "${KEYSTORE:?Configure POCKETLAUNCHER_KEYSTORE_BASE64}"
: "${PASSWORD:?Configure POCKETLAUNCHER_KEYSTORE_PASSWORD}"
: "${SIGNER_SHA256:?Configure POCKETLAUNCHER_SIGNER_SHA256}"
expected=$(printf '%s' "$SIGNER_SHA256" | tr '[:upper:]' '[:lower:]' | tr -d ':')
[[ "$expected" =~ ^[0-9a-f]{64}$ ]] || { echo "::error::Invalid expected signer fingerprint"; exit 1; }
key=$(mktemp "${RUNNER_TEMP:-/tmp}/pocketlauncher-signing.XXXXXXXX")
cert=$(mktemp "${RUNNER_TEMP:-/tmp}/pocketlauncher-certificate.XXXXXXXX")
aligned=$(mktemp "${RUNNER_TEMP:-/tmp}/pocketlauncher-aligned.XXXXXXXX")
trap 'rm -f "$key" "$cert" "$aligned"' EXIT
printf '%s' "$KEYSTORE" | base64 --decode > "$key"
keytool -exportcert -keystore "$key" -storetype PKCS12 -alias pocketlauncher -storepass:env PASSWORD -file "$cert" >/dev/null
actual=$(sha256sum "$cert" | cut -d ' ' -f1)
[[ "$actual" == "$expected" ]] || { echo "::error::Signing key does not match the pinned PocketLauncher certificate"; exit 1; }
echo "Permanent signing certificate verified: $actual"
if [[ "${1:-}" == "--check" ]]; then exit 0; fi

tool="$ANDROID_HOME/build-tools/36.0.0"
mkdir -p dist
"$tool/zipalign" -f -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk "$aligned"
"$tool/apksigner" sign --ks "$key" --ks-type PKCS12 --ks-key-alias pocketlauncher --ks-pass env:PASSWORD --key-pass env:PASSWORD --out dist/PocketLauncher-ARM64.apk "$aligned"
"$tool/apksigner" verify --verbose --print-certs dist/PocketLauncher-ARM64.apk > dist/signing-certificate.txt
mapfile -t signers < <(sed -n 's/^Signer #[0-9][0-9]* certificate SHA-256 digest: //p' dist/signing-certificate.txt)
[[ ${#signers[@]} -eq 1 && "${signers[0],,}" == "$expected" ]] || { echo "::error::APK certificate differs from permanent signer"; exit 1; }
"$tool/zipalign" -c -P 16 4 dist/PocketLauncher-ARM64.apk
"$tool/aapt" dump badging dist/PocketLauncher-ARM64.apk > dist/package.txt
python3 - <<'PY'
import pathlib, re, zipfile
apk = pathlib.Path("dist/PocketLauncher-ARM64.apk")
badging = pathlib.Path("dist/package.txt").read_text()
assert "name='com.upkitestudios.pocketlauncher'" in badging, badging
version = re.search(r"versionName='([0-9]+\.[0-9]+\.[0-9]+)'", badging)
assert version, badging
pathlib.Path("dist/version.txt").write_text("v"+version.group(1)+"\n")
with zipfile.ZipFile(apk) as z:
    files = set(z.namelist())
    libs = [p for p in files if p.startswith("lib/") and p.endswith(".so")]
    assert libs and all(p.startswith("lib/arm64-v8a/") for p in libs), libs
    for core in ("pocket-engine", "mgba_libretro", "fceumm_libretro", "bsnesmercury_libretro", "blastem_libretro", "gearsystem_libretro", "pcsx_libretro", "ppsspp_libretro", "mupen64_libretro", "flycast_libretro", "dolphin_libretro", "melondsds_libretro", "yabasanshiro_libretro", "beetlepce_libretro", "beetlengp_libretro", "beetlewswan_libretro", "pocket_gpu_test_libretro"):
        assert "lib/arm64-v8a/lib"+core+".so" in files, libs
    for retired in ("snes9x_libretro", "genesis_libretro"):
        assert "lib/arm64-v8a/lib"+retired+".so" not in files, libs
    for license in ("mgba-MPL-2.0.txt", "fceumm-Copying.txt", "bsnesmercury-GPL-3.0.txt", "blastem-GPL-3.0.txt", "gearsystem-GPL-3.0.txt", "pcsx-GPL-2.0.txt", "silkscreen-OFL.txt", "melondsds-GPL-3.0.txt", "yabasanshiro-GPL-2.0.txt", "beetlepce-GPL-2.0.txt", "beetlengp-GPL-2.0.txt", "beetlewswan-GPL-2.0.txt", "ppsspp-LICENSE.txt", "mupen64-GPL-2.0.txt", "mupen64-source.txt", "ppsspp-source.txt", "flycast-LICENSE.txt", "flycast-source.txt", "dolphin-COPYING.txt", "dolphin-source.txt"):
        assert "assets/licenses/"+license in files, license
    assert "assets/ppsspp-system.zip" in files, "Missing PPSSPP runtime assets"
    assert "assets/dolphin-sys.zip" in files, "Missing Dolphin support files"
PY
python3 scripts/check_apk_alignment.py dist/PocketLauncher-ARM64.apk > dist/native-alignment.json
(cd dist && sha256sum PocketLauncher-ARM64.apk > PocketLauncher-ARM64.apk.sha256)
echo "Permanent ARM64 APK and certificate verification PASS"
