#!/usr/bin/env python3
"""Structural evidence only: ABI, linked features, actual dependency lists and licence candidates."""
from pathlib import Path
import json
import re
import subprocess
import sys

REQUIRED_EXPORTS = {
    "retro_init", "retro_deinit", "retro_api_version", "retro_get_system_info",
    "retro_get_system_av_info", "retro_set_environment", "retro_set_video_refresh",
    "retro_set_audio_sample", "retro_set_audio_sample_batch", "retro_set_input_poll",
    "retro_set_input_state", "retro_set_controller_port_device", "retro_load_game",
    "retro_unload_game", "retro_run", "retro_get_memory_data", "retro_get_memory_size",
    "retro_serialize_size", "retro_serialize", "retro_unserialize",
}
ALLOWED_NEEDED = {
    "libc.so", "libm.so", "libdl.so", "liblog.so", "libEGL.so",
    "libGLESv3.so", "libGLESv2.so", "libandroid.so", "libz.so",
}
EXCLUDED_INPUTS = re.compile(
    r"(?:mupen64plus-rsp-(?:paraLLEl|cxd4)|mupen64plus-video-(?:paraLLEl|angrylion)|"
    r"lib(?:dxtn|png|z)\.a)(?:[/\s(:]|$)", re.IGNORECASE)
RISK = re.compile(
    r"non[- ]?commercial|not for commercial|commercial (?:use|distribution)|"
    r"all rights reserved|version 2 only|GPL-2\.0-only|"
    r"version 2[. ]*(?:of the (?:GNU General Public License|License))?\s*(?:only|$)|"
    r"not be distributed|permission required|proprietary|copyright Nintendo",
    re.IGNORECASE)
NOTICE_NAME = re.compile(r"^(?:licen[cs]e|copying|notice|copyright|gpl-license|lgpl-license|font-license)(?:[._-].*|s)?$", re.I)
TEXT_SUFFIXES = {".c", ".cc", ".cpp", ".h", ".hpp", ".s", ".asm", ".inc", ".inl", ".glsl", ".txt", ".md", ".ini"}
BINARY_SUFFIXES = {".a", ".so", ".bin", ".rom", ".n64", ".v64", ".z64", ".dll", ".lib", ".ttf", ".otf", ".png", ".zip"}

def validate_elf(text):
    if not re.search(r"Class:\s+ELF64\b", text) or not re.search(r"Machine:\s+AArch64\b", text):
        raise ValueError("Not Android ARM64 ELF64")
    if not re.search(r"Type:\s+DYN\b", text):
        raise ValueError("Not a shared library")
    alignments = [int(line.split()[-1], 16) for line in text.splitlines()
                  if line.strip().startswith("LOAD ")]
    if not alignments or any(n < 16384 for n in alignments):
        raise ValueError("LOAD segment not aligned to 16 KiB")
    exports = set()
    for line in text.splitlines():
        if re.search(r"\b(?:GLOBAL|WEAK)\s+DEFAULT\s+\d+\s+retro_", line):
            exports.add(line.split()[-1].split("@")[0])
    missing = sorted(REQUIRED_EXPORTS - exports)
    if missing:
        raise ValueError("Missing Libretro exports: " + ", ".join(missing))
    needed = set(re.findall(r"\(NEEDED\).*?\[([^]]+)\]", text))
    if not needed or needed - ALLOWED_NEEDED:
        raise ValueError("Unexpected dynamic dependencies: " + str(sorted(needed - ALLOWED_NEEDED)))
    if not needed.intersection({"libEGL.so", "libGLESv3.so", "libGLESv2.so"}):
        raise ValueError("No GLES/EGL dynamic dependency")
    if "TEXTREL" in text:
        raise ValueError("Text relocations present")
    return {"needed": sorted(needed), "exports": sorted(exports), "load_alignments": alignments}

def validate_link_map(text):
    if EXCLUDED_INPUTS.search(text):
        raise ValueError("Excluded renderer, RSP, or prebuilt archive is linked")
    for wanted in ("GLideN64", "mupen64plus-rsp-hle", "new_dynarec", "linkage_arm64", "glsym_es3"):
        if wanted not in text:
            raise ValueError("Expected compiled input missing from link map: " + wanted)

def tracked_files(root):
    output = subprocess.check_output(["git", "-C", str(root), "ls-files", "-z"])
    return [root / name.decode("utf-8") for name in output.split(b"\0") if name]

def main(src, obj, link_map, report):
    src, obj, link_map, report = map(Path, (src, obj, link_map, report))
    report.mkdir(parents=True, exist_ok=True)
    result = {"schema": 1, "licence_gate": "PENDING_MANUAL_REVIEW",
              "abi": "arm64-v8a", "renderer": "GLideN64 GLES3", "rsp": "HLE", "cpu": "AArch64 dynarec"}
    try:
        result.update(validate_elf((report / "elf.txt").read_text()))
        validate_link_map(link_map.read_text(errors="replace"))
        deps = sorted(obj.rglob("*.d"))
        if not deps:
            raise ValueError("Missing NDK compiler dependency evidence")
        (report / "compiled-dependencies.txt").write_text("\n".join(
            str(f.relative_to(obj)) + "\n" + f.read_text(errors="replace") for f in deps))
        # Keep exact compiler input paths alongside the linked-object map. Gather
        # all tracked licence texts and textual flags (review must narrow to actual
        # compiled/include inputs; a flagged comment is NOT a licence finding).
        files = [f for f in tracked_files(src) if f.is_file() and not f.is_symlink()]
        notice_dir = report / "licences"
        notice_count = 0
        flags = []
        binaries = []
        for f in files:
            relative = f.relative_to(src).as_posix()
            if f.suffix.lower() in BINARY_SUFFIXES:
                binaries.append({"path": relative, "bytes": f.stat().st_size})
            if NOTICE_NAME.fullmatch(f.name) and f.stat().st_size <= 1024 * 1024:
                target = notice_dir / relative
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(f.read_bytes())
                notice_count += 1
            if f.suffix.lower() not in TEXT_SUFFIXES or f.stat().st_size > 4 * 1024 * 1024:
                continue
            for number, line in enumerate(f.read_text(errors="replace").splitlines(), 1):
                if RISK.search(line):
                    flags.append({"path": relative, "line": number, "text": line.strip()[:300]})
        if not notice_count:
            raise ValueError("No tracked licence notices collected")
        (report / "licence-text-flags.json").write_text(json.dumps(flags, indent=2))
        (report / "tracked-binary-assets.json").write_text(json.dumps(binaries, indent=2))
        result.update(licence_notices=notice_count, review_flags=len(flags),
                      compiled_dependency_files=len(deps), tracked_binary_assets=len(binaries), structural_status="PASS")
    except Exception as error:
        result.update(structural_status="FAIL", error=str(error))
        raise
    finally:
        (report / "summary.json").write_text(json.dumps(result, indent=2) + "\n")

if __name__ == "__main__":
    main(*sys.argv[1:])
