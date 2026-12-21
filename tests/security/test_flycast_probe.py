import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location("probe", Path(__file__).resolve().parents[2] / "scripts/inspect_flycast_probe.py")
probe = importlib.util.module_from_spec(spec)
spec.loader.exec_module(probe)

class NativeProbeTest(unittest.TestCase):
    def report(self):
        symbols = "\n".join(f"{i}: 0000000000001000 8 FUNC GLOBAL DEFAULT 9 {name}"
                            for i, name in enumerate(sorted(probe.REQUIRED_SYMBOLS), 1))
        return ("Class: ELF64\n Type: DYN (Shared object file)\n Machine: AArch64\n"
                " LOAD 0x0000 0x0000 0x0000 0x1000 0x1000 R E 0x4000\n"
                " 0x00000001 (NEEDED) Shared library: [libc.so]\n" + symbols)

    def test_valid_arm64(self):
        result = probe.validate_elf(self.report())
        self.assertEqual(result["elf"], "ELF64 AArch64 ET_DYN")
        self.assertEqual(result["load_segment_alignments"], [16384])

    def test_unsupported_abi(self):
        with self.assertRaisesRegex(ValueError, "AArch64"):
            probe.validate_elf(self.report().replace("AArch64", "ARM"))

    def test_missing_symbol_or_undefined_symbol(self):
        with self.assertRaisesRegex(ValueError, "retro_run"):
            probe.validate_elf(self.report().replace("retro_run", "not_retro_run"))
        with self.assertRaisesRegex(ValueError, "retro_run"):
            probe.validate_elf(self.report().replace("DEFAULT 9 retro_run", "DEFAULT UND retro_run"))

    def test_unsupported_dynamic_library(self):
        with self.assertRaisesRegex(ValueError, "Unexpected dynamic"):
            probe.validate_elf(self.report().replace("libc.so", "libc++_shared.so"))

    def test_textrel_and_alignment(self):
        with self.assertRaisesRegex(ValueError, "relocations"):
            probe.validate_elf(self.report() + "\n (TEXTREL) 0x0\n")
        with self.assertRaisesRegex(ValueError, "16 KiB"):
            probe.validate_elf(self.report().replace("0x4000", "0x1000"))
