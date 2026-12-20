# Phase 2.14.1 — hardware Libretro foundation (0.24.0)

An opt-in GLES 3.x hardware session is exposed through Launcher settings → GPU diagnostics.
This uses an original test Libretro core, not a PSP or Dreamcast emulator. No ROM or BIOS is required.

- The host negotiates RETRO_ENVIRONMENT_SET_HW_RENDER, supplies a real framebuffer and GL procedure resolver, and calls reset/destroy on the core owner thread.
- An EGL window context, RGBA8 FBO and requested depth/stencil attachment are allocated and validated. GPU video markers are handled separately from CPU pointers.
- The core renders an animated coloured triangle using GLES shaders. Frames are blitted GPU-to-GPU to the window, respecting orientation and letterboxing, without CPU readback, JNI pixel arrays or texture uploads. The diagnostic reports GL renderer/version and presented FPS.
- Existing software-core loading, Canvas/GLES presentation, library and saves are not replaced. Unsupported context types fail rather than silently switching behaviour.
- Vulkan, GLES2 requests, gameplay surface/shader integration, dynamic geometry, per-platform settings for hardware cores, PPSSPP and Flycast are **not** implemented in this increment.
- The diagnostic closes the GPU resources before its Android Surface is destroyed. The Linux host regression tests a hardware marker accidentally received from a software core.

## Device testing
On KPA open Launcher settings → GPU diagnostics. Expect a rotating coloured triangle on dark background, with a real GPU name, GLES 3.x and increasing presented frames. Loading a ROM is not necessary.
Press B; reopen the test; pause/resume or press Home; confirm no freeze and normal return.
Then launch existing GB/GBC/GBA/NES/SNES/PS1 ROMs and confirm display, quick menu, audio, save/load/resume remain unchanged. Test Canvas fallback.
The phase includes the separate v0.23.5 scraper improvements. Test these independently before using this build.
