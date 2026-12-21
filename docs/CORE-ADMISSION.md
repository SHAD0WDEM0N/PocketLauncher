# Core admission policy

No new system or core revision is merged into a public build solely because it implements Libretro, has source on GitHub, or is free to download. PocketLauncher is intended to be a free, genuinely open-source integrated launcher. Non-commercial or proprietary licence terms and unclear provenance are a rejection criterion for the intended distribution unless compatible rights are explicitly established.

## Required before adoption

- Record upstream repository, immutable full commit SHA, exact build target, linked dependencies/submodules and generated or bundled assets. Review all applicable licences, source file headers, exceptions, notices and origin (including code shared with another project). Do not infer an all-files licence from a root COPYING file.
- Determine GPL version and whether the actual source permits later versions. Check compatibility with the intended combined programme: PocketLauncher loads the libraries in-process and exchanges callbacks and data structures. A non-commercial restriction can conflict even if the app costs nothing. See the [FSF GPL FAQ](https://www.gnu.org/licenses/gpl-faq.html#GPLPlugins) and the [OSI Open Source Definition](https://opensource.org/osd).
- Confirm redistribution rights for firmware/BIOS/data individually. Do not bundle commercial game content, proprietary BIOS dumps, or assets lacking permissions. Require corresponding source for compiled binaries, local patches, dependencies and build recipes; preserve notices in the APK and durable source access alongside releases.
- Register each approved-to-trial core revision in [core-inventory.json](core-inventory.json) with status `candidate`; the target must be source-built, ARM64, and supported by an auditable native build recipe. Include a test for all new system routes, per-core state/backup isolation, renderer and audio, inputs, game speed and device compatibility. A core revision change requires a fresh review.
- CI uses `scripts/check_core_inventory.py` before and after native builds. It compares pinned source notices, native artifacts and archive availability with the inventory and Kotlin core registry. It is a structural check, not automated legal approval. A public release additionally requires all entries marked `reviewed`, final launcher licence and matching evidence of the source/asset/dependency review; only an authorised maintainer should change those statuses after review or qualified advice.
- Perform the APK signature/security audit and test on hardware after each core change. Never use an internal test build as a public release.

## Dreamcast: preliminary candidate, NOT admitted

Candidate: [flyinghead/flycast](https://github.com/flyinghead/flycast/tree/ec8e7148994762bc5f6778add4f460558a19c96a) (Libretro target, not the deprecated fork). At this inspected revision, root LICENSE contains GPLv2 and [shell/libretro/libretro.cpp](https://github.com/flyinghead/flycast/blob/ec8e7148994762bc5f6778add4f460558a19c96a/shell/libretro/libretro.cpp) and [core/emulator.cpp](https://github.com/flyinghead/flycast/blob/ec8e7148994762bc5f6778add4f460558a19c96a/core/emulator.cpp) headers permit version 2 or later. This is encouraging but not an all-files GPLv3 compatibility determination. Some redistributors classify Flycast GPLv2-only; investigate actual compiled sources and exceptions. Do not pin this as the final build revision simply because it was investigated.

Before accepting: review the actual Android Libretro CMake configuration and submodule/linked-dependency licences (including picoTCP, CHD, video APIs and asset/BIOS provenance); audit JIT executable memory, backend support and native permissions, disable unnecessary networking/other desktop features where feasible. Validate VMU persistence, disc access, GPU context, GDI/CHD, controls and suspend/resume on devices. No Dreamcast support is included in this phase.

Apply the same requirements to every subsequent system, replacement and revision.
