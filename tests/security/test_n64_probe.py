import importlib.util
from pathlib import Path
import unittest

path = Path(__file__).resolve().parents[2] / "scripts" / "inspect_n64_probe.py"
spec = importlib.util.spec_from_file_location("inspect_n64_probe", path)
probe = importlib.util.module_from_spec(spec)
spec.loader.exec_module(probe)

def elf():
    return "\n".join([
        "Class: ELF64", "Type: DYN (Shared object file)", "Machine: AArch64",
        " LOAD 0x0000 0x0000 0x0000 0x1000 0x1000 R E 0x4000",
        " 0x0001 (NEEDED) Shared library: [libEGL.so]",
        " 0x0002 (NEEDED) Shared library: [libc.so]",
        *[f"  {i}: 0000 4 FUNC GLOBAL DEFAULT 12 {name}" for i, name in enumerate(sorted(probe.REQUIRED_EXPORTS))],
    ])

def link_map():
    return "\n".join(["GLideN64/src/GLideN64.o", "mupen64plus-rsp-hle/src/hle.o",
                      "new_dynarec/new_dynarec.o", "new_dynarec/arm64/linkage_arm64.o",
                      "glsym_es3.o"])

class N64ProbeTest(unittest.TestCase):
    def test_expected_target(self):
        self.assertEqual(probe.validate_elf(elf())["load_alignments"], [16384])
        probe.validate_link_map(link_map())

    def test_reject_wrong_abi_page_alignment_and_dependencies(self):
        for invalid in [
            elf().replace("AArch64", "ARM"),
            elf().replace("0x4000", "0x1000"),
            elf().replace("libEGL.so", "libvulkan.so"),
            elf().replace("libc.so", "libc++_shared.so"),
            elf().replace("retro_serialize_size", "not_exported"),
            elf() + "\n(TEXTREL)",
        ]:
            with self.subTest(invalid=invalid):
                with self.assertRaises(ValueError):
                    probe.validate_elf(invalid)

    def test_excluded_gpl3_sources_and_headers(self):
        for path in [
            "GLideN64/src/GLideNHQ/TextureFilters_xbrz.o",
            "GLideN64/src/GLideNHQ/TextureFilters_xbrz.h",
            "GLideN64/src/Graphics/OpenGLContext/GraphicBuffer/PrivateApi/GraphicBuffer.cpp",
            "GLideN64/src/Graphics/OpenGLContext/GraphicBuffer/PrivateApi/GraphicBuffer.h",
        ]:
            with self.subTest(path=path):
                with self.assertRaises(ValueError):
                    probe.validate_licence_exclusions(path)
                with self.assertRaises(ValueError):
                    probe.validate_link_map(link_map() + "\n" + path)
        probe.validate_licence_exclusions("GLideN64/src/Graphics/OpenGLContext/GraphicBuffer/GraphicBufferWrapper.cpp")

    def test_rejects_excluded_plugins_or_opaque_libraries(self):
        for invalid in ["mupen64plus-rsp-paraLLEl/rsp.o", "mupen64plus-video-angrylion/interface.o",
                        "mupen64plus-rsp-cxd4/rsp.o", "GLideN64/src/GLideNHQ/lib/libdxtn.a(s3tc.o)"]:
            with self.subTest(invalid=invalid):
                with self.assertRaises(ValueError):
                    probe.validate_link_map(link_map() + "\n" + invalid)
        with self.assertRaises(ValueError):
            probe.validate_link_map(link_map().replace("glsym_es3", "glsym_es2"))

if __name__ == "__main__":
    unittest.main()
