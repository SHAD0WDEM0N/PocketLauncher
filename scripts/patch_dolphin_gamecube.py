#!/usr/bin/env python3
"""Zero the Wii AES keys built into Dolphin (PocketLauncher is GameCube only).

Keys are located by the entry they are assigned to, so this file holds none of them.
"""
import pathlib
import re
import sys

ENTRY = re.compile(
    r"(m_key_entries\[HANDLE_(?:COMMON|NEW_COMMON|SD)_KEY\] = \{TYPE_SECRET_KEY,\s*"
    r"ObjectSubType::AES128,\s*)\{\{((?:\s*0x[0-9a-fA-F]{2},?){16})\s*\}\}")


def patch(text):
    keys = [bytes(int(v, 16) for v in re.findall(r"0x([0-9a-fA-F]{2})", m.group(2)))
            for m in ENTRY.finditer(text)]
    if len(keys) != 4:
        raise ValueError(f"expected 4 built-in keys, found {len(keys)}; review upstream IOSC.cpp")
    return ENTRY.sub(r"\1std::vector<u8>(AES128_KEY_SIZE)", text), keys


def main(source, keys_out):
    path = pathlib.Path(source) / "Source/Core/Core/IOS/IOSC.cpp"
    text, keys = patch(path.read_text())
    path.write_text(text)
    pathlib.Path(keys_out).write_bytes(b"".join(keys))


if __name__ == "__main__":
    main(*sys.argv[1:])
