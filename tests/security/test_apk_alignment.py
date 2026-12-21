import importlib.util
from pathlib import Path
import struct
import tempfile
import unittest
import zipfile

spec = importlib.util.spec_from_file_location(
    "check_apk_alignment",
    Path(__file__).resolve().parents[2] / "scripts/check_apk_alignment.py")
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


def elf(align=16384):
    data = bytearray(120)
    data[:6] = b"\x7fELF\x02\x01"
    struct.pack_into("<H", data, 18, 183)
    struct.pack_into("<Q", data, 32, 64)
    struct.pack_into("<HH", data, 54, 56, 1)
    struct.pack_into("<IIQQQQQQ", data, 64, 1, 5, 0, 0, 0, 120, 120, align)
    return data


class AlignmentTests(unittest.TestCase):
    def check(self, data, zip_align=True):
        name = "lib/arm64-v8a/libtest.so"
        entry = zipfile.ZipInfo(name)
        if zip_align:
            pad = (-(30 + len(name))) % 16384
            if pad < 4:
                pad += 16384
            entry.extra = struct.pack("<HH", 0xABCD, pad - 4) + bytes(pad - 4)
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "test.apk"
            with zipfile.ZipFile(path, "w") as apk:
                apk.writestr(entry, data)
            return module.inspect_apk(path)

    def test_16k_passes(self):
        self.assertTrue(self.check(elf())["pass"])

    def test_4k_elf_rejected(self):
        self.assertFalse(self.check(elf(4096))["pass"])

    def test_unaligned_zip_rejected(self):
        self.assertFalse(self.check(elf(), False)["pass"])

    def test_malformed_elf_rejected(self):
        self.assertFalse(self.check(b"invalid")["pass"])

    def test_bad_virtual_offset_rejected(self):
        data = elf()
        struct.pack_into("<Q", data, 64 + 16, 4096)
        self.assertFalse(self.check(data)["pass"])


if __name__ == "__main__":
    unittest.main()
