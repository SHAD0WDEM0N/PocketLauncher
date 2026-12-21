#!/usr/bin/env python3
"""Report compiled inputs and assert the native Libretro ABI. Not a licence decision."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sys

REQUIRED_SYMBOLS = {
    "retro_api_version", "retro_set_environment", "retro_set_video_refresh",
    "retro_set_audio_sample", "retro_set_audio_sample_batch", "retro_set_input_poll",
    "retro_set_input_state", "retro_set_controller_port_device", "retro_init",
    "retro_deinit", "retro_get_system_info", "retro_get_system_av_info",
    "retro_load_game", "retro_unload_game", "retro_run", "retro_get_memory_data",
    "retro_get_memory_size", "retro_serialize_size", "retro_serialize", "retro_unserialize",
}
# Android public system libraries; never assume a shared C++ or other helper
# is packaged. Any new dependency needs deliberate investigation.
ANDROID_SYSTEM_LIBS = {"libc.so", "libm.so", "libdl.so", "liblog.so", "libandroid.so",
                       "libGLESv2.so", "libGLESv3.so", "libEGL.so", "libz.so", "libstdc++.so"}
RESTRICTED = re.compile(
    r"\bnon[-\s]?commercial\b|\bnot\s+for\s+commercial\b|"
    r"\bcommercial\s+(?:use|distribution)\s+(?:is\s+)?(?:prohibited|forbidden|not\s+permitted)\b|"
    r"\bGPL[-\s]?2(?:\.0)?[-\s]only\b", re.I)
SOURCE_SUFFIXES = {".c", ".cc", ".cpp", ".cxx", ".h", ".hh", ".hpp", ".hxx", ".inc", ".inl", ".s", ".asm"}

def validate_elf(report):
    if not re.search(r"Class:\s+ELF64\b", report) or not re.search(r"Machine:\s+AArch64\b", report) or not re.search(r"Type:\s+DYN\b", report):
        raise ValueError("Expected an ELF64 AArch64 shared object")
    if re.search(r"\bTEXTREL\b", report):
        raise ValueError("Text relocations are not allowed")
    symbols = set()
    for line in report.splitlines():
        fields = line.split()
        if len(fields) >= 8 and re.fullmatch(r"\d+:", fields[0]) and fields[6] != "UND" and fields[4] in ("GLOBAL", "WEAK"):
            symbols.add(fields[7].split("@", 1)[0])
    missing = REQUIRED_SYMBOLS - symbols
    if missing:
        raise ValueError("Missing defined Libretro ABI: " + ", ".join(sorted(missing)))
    needed = set(re.findall(r"\(NEEDED\).*?\[([^]]+)\]", report))
    if needed - ANDROID_SYSTEM_LIBS:
        raise ValueError("Unexpected dynamic dependencies: " + ", ".join(sorted(needed - ANDROID_SYSTEM_LIBS)))
    load_align = []
    for line in report.splitlines():
        fields = line.split()
        if fields and fields[0] == "LOAD":
            try:
                load_align.append(int(fields[-1], 0))
            except ValueError as exc:
                raise ValueError("Unexpected LOAD alignment format") from exc
    if not load_align or min(load_align) < 16384:
        raise ValueError("Expected 16 KiB-compatible LOAD segment alignment")
    return {"elf": "ELF64 AArch64 ET_DYN", "abi_symbols": sorted(REQUIRED_SYMBOLS),
            "dynamic_dependencies": sorted(needed), "load_segment_alignments": load_align,
            "text_relocations": False}

def path_inside(raw, root, base):
    path = Path(raw)
    if not path.is_absolute():
        path = base / path
    try:
        return path.resolve().relative_to(root)
    except ValueError:
        return None

def sha(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()

def inspect_sources(src, build, report_dir):
    configured = set()
    for row in json.loads((build / "compile_commands.json").read_text()):
        rel = path_inside(row["file"], src, Path(row["directory"]))
        if rel is not None:
            configured.add(rel)
    actual = set()
    for line in (report_dir / "compiled-dependencies.txt").read_text(errors="replace").splitlines():
        if line.startswith((" ", "\t")):
            rel = path_inside(line.strip(), src, build)
            if rel is not None and (src / rel).is_file():
                actual.add(rel)
    selected = sorted(actual | configured)
    (report_dir / "source-inputs.txt").write_text(
        "\n".join(f"{rel.as_posix()}\t{'observed dependency' if rel in actual else 'configured only'}" for rel in selected) + "\n")
    hits = []
    for rel in selected:
        if rel.suffix.lower() not in SOURCE_SUFFIXES:
            continue
        p = src / rel
        if not p.is_file():
            continue
        # Deliberately a keyword triage; comments may contain false positives.
        for i, line in enumerate(p.read_text(errors="replace").splitlines(), 1):
            if RESTRICTED.search(line):
                hits.append({"source": rel.as_posix(), "line": i, "text": line.strip()[:250]})
    # Hash, rather than distribute, the source tree's embedded-resource candidates.
    resources = []
    for folder in ("resources", "fonts"):
        for p in sorted((src / folder).rglob("*")):
            if p.is_file() and not p.is_symlink() and p.suffix.lower() in {".zip", ".png", ".bin", ".po", ".ttf"}:
                resources.append({"path": p.relative_to(src).as_posix(), "bytes": p.stat().st_size, "sha256": sha(p)})
    notices = sorted(p.relative_to(src).as_posix() for p in src.rglob("*")
                     if p.is_file() and not p.is_symlink() and
                     re.match(r"^(license|copying|copyright|notice)(?:[._-]|$)", p.name, re.I))
    return {"configured_translation_units": len(configured), "observed_source_dependencies": len(actual),
            "keyword_review_candidates": hits, "resource_candidates": resources, "notice_paths": notices}

def main():
    parser = argparse.ArgumentParser()
    for name in ("source", "build", "core", "report"):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    try:
        report = validate_elf((args.report / "elf.txt").read_text())
        report.update(inspect_sources(args.source.resolve(), args.build.resolve(), args.report))
        report.update({"core_sha256": sha(args.core), "core_size": args.core.stat().st_size,
                       "build_gate": "PASS", "licence_gate": "PENDING_MANUAL_REVIEW",
                       "limitations": "Configured units and observed Ninja dependencies are evidence, not an exhaustive legal audit. Resource candidates include unused assets. No runtime, GPU or gameplay test; no binary or APK distributed."})
        (args.report / "probe.json").write_text(json.dumps(report, indent=2) + "\n")
    except (ValueError, OSError, KeyError, json.JSONDecodeError) as exc:
        print(f"Flycast probe failed: {exc}", file=sys.stderr)
        return 1
    print("Native ARM64 Libretro ABI, dynamic dependency and 16 KiB alignment check PASS")
    print("Manual licensing gate remains pending")
    return 0

if __name__ == "__main__":
    sys.exit(main())
