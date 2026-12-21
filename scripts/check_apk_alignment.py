#!/usr/bin/env python3
"""Reject ARM64 libraries that cannot be directly mapped on 16 KiB Android."""
import argparse
import json
import struct
import sys
import zipfile

PAGE = 16384


def elf_load_alignments(data):
    if len(data) < 64 or data[:6] != b"\x7fELF\x02\x01":
        raise ValueError("expected little-endian ELF64")
    if struct.unpack_from("<H", data, 18)[0] != 183:
        raise ValueError("expected AArch64 ELF")
    phoff = struct.unpack_from("<Q", data, 32)[0]
    phentsize, phnum = struct.unpack_from("<HH", data, 54)
    if phentsize < 56 or not phnum or phoff + phentsize * phnum > len(data):
        raise ValueError("invalid program header table")
    alignments = []
    for i in range(phnum):
        kind, _, offset, vaddr, _, filesz, memsz, align = struct.unpack_from(
            "<IIQQQQQQ", data, phoff + i * phentsize
        )
        if kind != 1:
            continue
        alignments.append(align)
        if (align < PAGE or align & (align - 1)
                or offset % PAGE != vaddr % PAGE
                or filesz > memsz or offset + filesz > len(data)):
            raise ValueError(f"incompatible PT_LOAD segment (alignment={align})")
    if not alignments:
        raise ValueError("no PT_LOAD segment")
    return alignments


def inspect_apk(path):
    results = []
    with open(path, "rb") as raw, zipfile.ZipFile(raw) as apk:
        libs = [i for i in apk.infolist()
                if i.filename.startswith("lib/") and i.filename.endswith(".so")]
        if not libs:
            raise ValueError("no native libraries")
        if len({i.filename for i in libs}) != len(libs):
            raise ValueError("duplicate native libraries")
        for info in libs:
            record = {"path": info.filename, "errors": []}
            try:
                if not info.filename.startswith("lib/arm64-v8a/"):
                    raise ValueError("unexpected ABI")
                raw.seek(info.header_offset)
                header = raw.read(30)
                if len(header) != 30 or header[:4] != b"PK\x03\x04":
                    raise ValueError("invalid local ZIP header")
                name_len, extra_len = struct.unpack_from("<HH", header, 26)
                offset = info.header_offset + 30 + name_len + extra_len
                record["zip_data_offset"] = offset
                if info.compress_type != zipfile.ZIP_STORED:
                    record["errors"].append("native library is compressed")
                if offset % PAGE:
                    record["errors"].append("ZIP data offset is not 16 KiB aligned")
                record["elf_load_alignments"] = elf_load_alignments(apk.read(info))
            except (ValueError, struct.error, zipfile.BadZipFile) as exc:
                record["errors"].append(str(exc))
            results.append(record)
    return {"page_size": PAGE, "libraries": results,
            "pass": all(not x["errors"] for x in results)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk")
    args = parser.parse_args()
    try:
        report = inspect_apk(args.apk)
    except (OSError, ValueError, zipfile.BadZipFile) as exc:
        print(str(exc), file=sys.stderr)
        return 1
    print(json.dumps(report, indent=2))
    return 0 if report["pass"] else 1


if __name__ == "__main__":
    sys.exit(main())
