#!/usr/bin/env python3
"""Enforce pinned core admission and explicit review before publishing.
This is an inventory gate, not a legal analysis or automated licence approval.
"""
import argparse
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]

def verify(root=ROOT, release=False, built=True):
    inventory = json.loads((root / "docs/core-inventory.json").read_text())
    if inventory.get("schema") != 1:
        raise ValueError("Unexpected core inventory schema")
    rows = inventory["cores"]
    if not rows:
        raise ValueError("Core inventory is empty")
    ids, platforms = set(), set()
    expected_libraries = set()
    expected_notices = set()
    assets = root / "app/src/main/assets/licenses"
    out = root / "app/src/main/jniLibs/arm64-v8a"
    archives = root / "build/core-sources"
    for row in rows:
        core, pin, repo = row["id"], row["revision"], row["repo"]
        if not re.fullmatch(r"[a-z0-9]+", core) or core in ids:
            raise ValueError("Invalid or duplicate core: " + core)
        if not re.fullmatch(r"[0-9a-f]{40}", pin) or not re.fullmatch(r"[\w.-]+/[\w.-]+", repo):
            raise ValueError("Unpinned or invalid upstream: " + core)
        ids.add(core)
        for platform in row["systems"]:
            if platform in platforms:
                raise ValueError("Duplicate system mapping: " + platform)
            platforms.add(platform)
        if row["status"] not in ("candidate", "reviewed") or not row.get("review", "").strip():
            raise ValueError("Missing documented licence review: " + core)
        # Reject restricted declarations even for trial integrations; candidate status permits CI only.
        if re.search(r"non[\s-]*commercial|unknown|proprietary|noassertion", row["license"], re.I):
            raise ValueError("Restricted/unresolved declared licence: " + core)
        if release and row["status"] != "reviewed":
            raise ValueError("Public release blocked: outstanding licence review for " + core)
        notice = row["notice"]
        if not re.fullmatch(r"[\w.-]+\.txt", notice):
            raise ValueError("Invalid primary licence filename: " + core)
        lib = f"lib{core}_libretro.so"
        source = f"{core}-source.txt"
        expected_libraries.add(lib)
        expected_notices.add(source)
        if built:
            if not (assets / notice).is_file() or not (assets / notice).stat().st_size:
                raise ValueError("Missing primary licence: " + notice)
            source_notice = (assets / source).read_text()
            if f"https://github.com/{repo}/tree/{pin}" not in source_notice:
                raise ValueError("Unexpected core source revision: " + core)
            if not (archives / f"{core}-{pin}.tar.gz").is_file():
                raise ValueError("Missing corresponding source archive: " + core)
    # Match registry, JNI libraries and licences; the GPU diagnostic is built by CMake, not a third-party core.
    registry = (root / "app/src/main/java/com/example/pocketlauncher/engine/CoreRegistry.kt").read_text()
    actual_ids = set(re.findall(r'^\s+[A-Z][A-Z0-9_]*\("([a-z0-9]+)","[^"]+",(?:true|false)\)', registry, re.M))
    if ids != actual_ids:
        raise ValueError(f"Core registry/inventory mismatch: {ids} != {actual_ids}")
    if built:
        actual_libs = {p.name for p in out.glob("lib*_libretro.so")}
        actual_notices = {p.name for p in assets.glob("*-source.txt")}
        if expected_libraries != actual_libs or expected_notices != actual_notices:
            raise ValueError("Unexpected or missing core library/source notice")
    if release and not (root / "LICENSE").is_file():
        raise ValueError("Public release blocked: missing final launcher LICENSE")
    print("Pinned core inventory PASS" + (" (release review status checked)" if release else " (development only)"))

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--release", action="store_true")
    parser.add_argument("--inventory-only", action="store_true")
    args = parser.parse_args()
    try:
        verify(release=args.release, built=not args.inventory_only)
    except (ValueError, OSError, KeyError, TypeError) as exc:
        sys.exit(f"Core inventory gate FAILED: {exc}")
