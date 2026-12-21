# N64 commercial-use admission decision

Status: **not approved for distribution**, including free public test APKs. This is an engineering licence audit, not a legal opinion.

The Phase 2.18 probe at Mupen64Plus-Next revision 8623e490a8773fcb6c10f424cebbdb0ac44e88ea (Actions run 50892378952) compiled the ARM64 GLES3 GLideN64 / HLE RSP / AArch64 dynarec configuration. The structural report passed (274 compiled dependency records, 19 licence notices, 16 KiB load alignment). It is not an admission to ship.

GPL permits commercial use, charging, and modification subject to its terms. The exact built configuration remains blocked because upstream root/GLideN64 documentation specifies GPL version 2, while linked xBRZ scaling code uses GPLv3 with a MAME-specific exception and GraphicBuffer private API code carries GPLv3-or-later terms. A GPLv2-only component cannot be combined with GPLv3-only code absent a suitable additional permission. Do not infer an "or later" grant from a general licence badge. The investigation did not establish a dedicated noncommercial-only restriction in the selected N64 code; the unresolved issue is compatibility of grants.

Sources:
- https://github.com/libretro/mupen64plus-libretro-nx/tree/8623e490a8773fcb6c10f424cebbdb0ac44e88ea
- https://docs.libretro.com/library/mupen64plus/
- https://www.gnu.org/licenses/gpl-faq.html
- https://www.gnu.org/licenses/license-list.html

## Candidate route

1. **Preferred near-term investigation:** isolate a GPL-compatible Mupen64Plus-Next GLES configuration. Prove every compiled source and its licence; remove incompatible optional texture scalers/private buffer implementation (or use explicitly compatible upstream replacements); rebuild and verify dependency/link map. Keep GLES hardware rendering and ARM64 dynarec if demonstrably permitted. No inclusion merely because it compiles. Obtain maintainer clarification if grants remain ambiguous.
2. **Alternative with clear commercial-use permission at project level:** Ares-n64-Libretro, revision 920026ea1117bea52b0f6d616ebe28f9d79d7260. ISC allows use, copying, modification and distribution for any purpose, including for a fee, retaining copyright and permission notices. This recent fork uses Vulkan paraLLEl-RDP and already has a Libretro bridge, but needs Android ARM64 and Vulkan host validation. Inspect all actual linked third-party dependencies, source notices and firmware provenance before admission. Do not bundle Nintendo firmware unless its independent redistribution rights are established. This is a candidate, not an approved binary.
   - https://github.com/altiereslima/Ares-n64-Libretro/tree/920026ea1117bea52b0f6d616ebe28f9d79d7260
   - https://github.com/ares-emulator/ares/blob/master/LICENSE
3. **Secondary alternative:** Gopher64, revision de483db784f16e143863b536916545401de162f3, GPLv3 with commercial use permitted under GPL. It has an Android ARM64 Vulkan implementation, but is not a drop-in Libretro core. Its Android requirements and GPU exclusions narrow older handheld compatibility. Needs a new internal bridge and a full dependency, firmware and licence audit.
   - https://github.com/gopher64/gopher64/tree/de483db784f16e143863b536916545401de162f3
4. ParaLLEl N64 and n64emu are not automatically cleared by a metadata licence field. Their inherited components must be verified; software-only rendering is not the preferred performance path.

## Distribution gate

Keep N64 out of published APKs until an exact pinned configuration passes documented licence review and reproducible builds, with compatible launcher licence, corresponding source/build scripts/patches, applicable notices, and independently redistributable assets. GPL is commercial-friendly but not a grant to close-source a combined derivative. Current existing core inventory still marks candidate cores pending admission; complete that review before any public release. The older v0.25.0 public test was built with Snes9x and Genesis Plus GX (noncommercial clauses): pause distribution while their exact obligations and replacement releases are resolved.

No public release or signing key is modified by this review.
