#!/usr/bin/env python3
"""Verify the signed PocketLauncher APK's declared security surface and provenance.
This is an allowlist/structural audit, not malware detection or Play Protect approval.
Run after apksigner verification with Android SDK apkanalyzer's merged manifest XML.
"""
import argparse
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import struct
import re
import xml.etree.ElementTree as ET
import zipfile

PACKAGE = "com.upkitestudios.pocketlauncher"
# Kotlin/Java namespace: component class names keep it even though the app ID differs.
NAMESPACE = "com.example.pocketlauncher"
ANDROID = "{http://schemas.android.com/apk/res/android}"
INTERNAL_PERMISSION = PACKAGE + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
EXPECTED_PERMISSIONS = {
    "android.permission.INTERNET",
    "android.permission.REQUEST_INSTALL_PACKAGES",  # user-initiated GitHub updater
    "android.permission.REQUEST_DELETE_PACKAGES",  # user-initiated uninstall, confirmed by Android
    INTERNAL_PERMISSION,
}
LIBS = {
    "libandroidx.graphics.path.so", "libpocket-engine.so",
    "libpocket_gpu_test_libretro.so", "libmgba_libretro.so",
    "libfceumm_libretro.so", "libbsnesmercury_libretro.so",
    "libblastem_libretro.so", "libgearsystem_libretro.so", "libpcsx_libretro.so", "libppsspp_libretro.so", "libflycast_libretro.so", "libmupen64_libretro.so", "libbeetlepce_libretro.so", "libbeetlengp_libretro.so", "libbeetlewswan_libretro.so", "libmelondsds_libretro.so", "libyabasanshiro_libretro.so", 
    "libdolphin_libretro.so",
}
CORE_IDS = ("mgba", "fceumm", "bsnesmercury", "blastem", "gearsystem", "pcsx", "ppsspp", "flycast", "mupen64", "dolphin", "beetlepce", "beetlengp", "beetlewswan", "melondsds", "yabasanshiro")
EXPORTED = {
    ("activity", NAMESPACE + ".MainActivity"): None,
    ("receiver", "androidx.profileinstaller.ProfileInstallReceiver"): "android.permission.DUMP",
}

def require(condition, message):
    if not condition:
        raise ValueError(message)

def attr(node, name, default=None):
    return node.get(ANDROID + name, default)

def qualify(name):
    require(bool(name), "Component has no name")
    return NAMESPACE + name if name.startswith(".") else NAMESPACE + "." + name if "." not in name else name

def sha(data):
    return hashlib.sha256(data).hexdigest()

def audit(apk, manifest):
    root = ET.parse(manifest).getroot()
    require(root.tag == "manifest" and root.get("package") == PACKAGE, "Unexpected app package")
    app = root.find("application")
    require(app is not None, "Application missing")
    require(attr(app, "debuggable", "false") == "false", "Debuggable release APK")
    require(attr(app, "testOnly", "false") == "false", "Test-only release APK")
    require(attr(app, "allowBackup") == "false", "Unexpected Android backup setting")
    # Target 36 uses Android's HTTPS-only default; reject any override.
    require(attr(app, "usesCleartextTraffic", "false") == "false", "Cleartext traffic explicitly allowed")
    require(attr(app, "networkSecurityConfig") is None, "Review custom network security configuration")
    sdk = root.find("uses-sdk")
    require(sdk is not None and int(attr(sdk, "minSdkVersion", "0")) >= 26
            and int(attr(sdk, "targetSdkVersion", "0")) >= 36, "Unexpected Android SDK levels")
    permissions = {attr(n, "name") for n in root if n.tag.startswith("uses-permission")}
    require(permissions == EXPECTED_PERMISSIONS,
            f"Permission allowlist changed: added {sorted(permissions-EXPECTED_PERMISSIONS)}, removed {sorted(EXPECTED_PERMISSIONS-permissions)}")
    declarations = root.findall("permission")
    require(len(declarations) == 1 and attr(declarations[0], "name") == INTERNAL_PERMISSION,
            "Unexpected custom permissions")
    protection = attr(declarations[0], "protectionLevel")
    require(protection in ("signature", "2", "0x2", "0x00000002"), "Internal permission is not signature-protected")

    components = []
    exported = {}
    for n in app:
        if n.tag not in ("activity", "activity-alias", "service", "provider", "receiver"):
            continue
        name = qualify(attr(n,"name"))
        flag = attr(n,"exported")
        require(flag in ("true","false"), f"Component must declare exported explicitly: {name}")
        permission = attr(n,"permission")
        record = {"type":n.tag,"name":name,"exported":flag=="true","permission":permission}
        if n.tag == "provider":
            record["authorities"] = attr(n, "authorities")
            record["grant_uri_permissions"] = attr(n, "grantUriPermissions", "false") == "true"
        components.append(record)
        if flag == "true":
            exported[(n.tag,name)] = permission
    require(exported == EXPORTED, f"Exported component allowlist changed: {exported}")
    providers = [c for c in components if c["type"] == "provider"]
    expected_providers = {
        ("androidx.core.content.FileProvider", PACKAGE+".updates", True, False),
        ("androidx.startup.InitializationProvider", PACKAGE+".androidx-startup", False, False),
    }
    require({(c["name"],c["authorities"],c["grant_uri_permissions"],c["exported"]) for c in providers} == expected_providers,
            "Review changed provider authority or exposure")

    native = []
    sources = {}
    with zipfile.ZipFile(apk) as z:
        names = z.namelist()
        require(len(names) == len(set(names)), "Duplicate APK ZIP entries")
        require(z.testzip() is None, "Corrupt APK ZIP entry")
        for entry in z.infolist():
            name = entry.filename
            p = PurePosixPath(name)
            require(not p.is_absolute() and ".." not in p.parts and "\\" not in name,
                    f"Unsafe APK ZIP path: {name}")
            require(not (entry.flag_bits & 1), f"Encrypted APK ZIP entry: {name}")
            require(not name.lower().endswith((".apk",".aab")), f"Unexpected bundled installer: {name}")
        found = {n for n in names if n.startswith("lib/") and n.endswith(".so")}
        require(found == {"lib/arm64-v8a/"+lib for lib in LIBS}, f"Native library allowlist changed: {sorted(found)}")
        for n in sorted(found):
            data=z.read(n)
            # ELF64, little endian, ET_DYN, EM_AARCH64.
            require(len(data)>=64 and data[:6]==b"\x7fELF\x02\x01"
                    and struct.unpack_from("<HH",data,16)==(3,183),f"Unexpected native ELF: {n}")
            native.append({"path":n,"size":len(data),"sha256":sha(data)})
        asset_path="assets/ppsspp-system.zip"
        require(asset_path in names and z.getinfo(asset_path).file_size <= 64*1024*1024,
                "Missing or unexpectedly large PSP runtime archive")
        with zipfile.ZipFile(io.BytesIO(z.read(asset_path))) as assets:
            asset_names=assets.namelist()
            require(len(asset_names)==len(set(asset_names)) and assets.testzip() is None,
                    "Invalid PSP runtime ZIP")
            require(not any(PurePosixPath(n).is_absolute() or ".." in PurePosixPath(n).parts or
                            n.lower().endswith((".apk",".aab",".iso",".cso",".chd",".cue",".pbp")) for n in asset_names),
                    "Unexpected installer/disc image or unsafe path in PSP runtime archive")
        for core in CORE_IDS:
            path="assets/licenses/"+core+"-source.txt"
            require(path in names,f"Missing source notice: {core}")
            source=z.read(path).decode("utf-8")
            require(re.search(r"https://github\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/tree/[0-9a-f]{40}\b",source) is not None, f"Unpinned source notice: {core}")
            sources[core]=source.strip()
    return {
        "package": PACKAGE,
        "version_name": attr(root,"versionName"),
        "version_code": int(attr(root,"versionCode")),
        "min_sdk": int(attr(sdk,"minSdkVersion")),
        "target_sdk": int(attr(sdk,"targetSdkVersion")),
        "apk_sha256": sha(Path(apk).read_bytes()),
        "permissions": sorted(permissions),
        "sensitive_permission_retained": "android.permission.REQUEST_INSTALL_PACKAGES (user-initiated GitHub update installation)",
        "components": components,
        "native_libraries": native,
        "core_source_notices": sources,
        "zip_crc_ok": True,
        "ppsspp_asset_entries": len(asset_names),
        "security_surface_gate": "PASS",
        "limitations": "Structural and manifest audit only; signature verified separately by apksigner. This is not a malware scan, vulnerability assessment, or Google Play Protect approval."
    }

def main():
    p=argparse.ArgumentParser()
    p.add_argument("apk",type=Path)
    p.add_argument("manifest",type=Path)
    p.add_argument("output",type=Path)
    args=p.parse_args()
    try:
        report=audit(args.apk,args.manifest)
        args.output.write_text(json.dumps(report,indent=2)+"\n",encoding="utf-8")
    except (ValueError,OSError,zipfile.BadZipFile,ET.ParseError) as e:
        p.exit(1,f"APK security surface audit failed: {e}\n")
    print("APK security surface audit PASS (not Play Protect approval)")

if __name__=="__main__":
    main()
