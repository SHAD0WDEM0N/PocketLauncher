#!/usr/bin/env python3
"""Remove the DSP-3, DSP-4, ST-0010 and Cx4 high-level emulation code from pinned bsnes-mercury.

Its GPL grant from all named authors is unconfirmed (see docs/LICENSING.md). The chips are
replaced with inert stubs. PocketLauncher runs these chips by low-level emulation from
user-supplied firmware (core default bsnes_chip_hle=LLE), so the removed code never ran.
"""
from pathlib import Path
import subprocess
import sys

STUB = """#include <sfc/sfc.hpp>

namespace SuperFamicom {{

{name} {var};

void {name}::init() {{}}
void {name}::load() {{}}
void {name}::unload() {{}}
void {name}::power() {{}}
void {name}::reset() {{}}
uint8 {name}::read(unsigned) {{ return 0x80; }}
void {name}::write(unsigned, uint8) {{}}

}}
"""

ST0010 = """#include <sfc/sfc.hpp>

#define ST0010_CPP
namespace SuperFamicom {

ST0010 st0010;

#include "serialization.cpp"

void ST0010::init() {}
void ST0010::load() {}
void ST0010::unload() {}
void ST0010::power() { reset(); }
void ST0010::reset() { memset(ram, 0x00, sizeof ram); }
uint8 ST0010::read(unsigned addr) { return ram[addr & 0xfff]; }
void ST0010::write(unsigned addr, uint8 data) { ram[addr & 0xfff] = data; }

}
"""

CX4 = """#include <sfc/sfc.hpp>

#define CX4_CPP
namespace SuperFamicom {

Cx4 cx4;

#include "serialization.cpp"

void Cx4::init() {}
void Cx4::load() {}
void Cx4::unload() {}
void Cx4::power() { reset(); }
void Cx4::reset() { memset(ram, 0x00, sizeof ram); memset(reg, 0x00, sizeof reg); }
uint8 Cx4::read(unsigned) { return 0x00; }
void Cx4::write(unsigned, uint8) {}

}
"""

REMOVED = (
    "sfc/chip/cx4/data.cpp",
    "sfc/chip/cx4/functions.cpp",
    "sfc/chip/cx4/oam.cpp",
    "sfc/chip/cx4/opcodes.cpp",
    "sfc/chip/dsp3/dsp3emu.c",
    "sfc/chip/dsp4/dsp4emu.c",
    "sfc/chip/dsp4/dsp4emu.h",
    "sfc/chip/st0010/opcodes.cpp",
    "sfc/chip/st0010/data.hpp",
)


def main(root: Path) -> None:
    stubs = {
        "sfc/chip/dsp3/dsp3.cpp": STUB.format(name="DSP3", var="dsp3"),
        "sfc/chip/dsp4/dsp4.cpp": STUB.format(name="DSP4", var="dsp4"),
        "sfc/chip/st0010/st0010.cpp": ST0010,
        "sfc/chip/cx4/cx4.cpp": CX4,
    }
    for path, text in stubs.items():
        if not (root / path).is_file():
            raise SystemExit(f"Unexpected bsnes-mercury layout: {path}")
        (root / path).write_text(text)
    # git rm keeps the removed files out of the corresponding-source archive too.
    subprocess.run(["git", "-C", str(root), "rm", "-q", "-f", "--ignore-unmatch", "--", *REMOVED], check=True)


if __name__ == "__main__":
    main(Path(sys.argv[1]))
