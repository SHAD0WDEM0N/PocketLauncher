#!/usr/bin/env python3
"""Remove the DSP-3, DSP-4 and ST-0010 high-level emulation code from pinned bsnes-mercury.

Its GPL grant from all named authors is unconfirmed (see docs/LICENSING.md). The chips are
replaced with inert stubs, so the few games that need them do not run without chip firmware.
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

REMOVED = (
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
    }
    for path, text in stubs.items():
        if not (root / path).is_file():
            raise SystemExit(f"Unexpected bsnes-mercury layout: {path}")
        (root / path).write_text(text)
    # git rm keeps the removed files out of the corresponding-source archive too.
    subprocess.run(["git", "-C", str(root), "rm", "-q", "-f", "--ignore-unmatch", "--", *REMOVED], check=True)


if __name__ == "__main__":
    main(Path(sys.argv[1]))
