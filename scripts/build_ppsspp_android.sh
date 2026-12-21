#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
SRC="$ROOT/third_party/ppsspp"
PIN=e49c0bd8836a8a8f678565357773386f1174d3f5 # upstream v1.19.3
if [[ ! -d "$SRC/.git" ]]; then
  mkdir -p "$SRC"
  git -C "$SRC" init
  git -C "$SRC" remote add origin https://github.com/hrydgard/ppsspp.git
  git -C "$SRC" fetch --depth=1 origin "$PIN"
  git -C "$SRC" checkout --detach FETCH_HEAD
fi
test "$(git -C "$SRC" rev-parse HEAD)" = "$PIN"
python3 "$ROOT/scripts/patch_ppsspp_state.py" "$SRC/libretro/libretro.cpp"
# Android Libretro dependencies, pinned by PPSSPP's own gitlinks.
git -C "$SRC" submodule update --init --recursive --depth 1 --jobs 4 -- \
  libretro/libretro-common ffmpeg ext/armips ext/glslang ext/SPIRV-Cross ext/rapidjson \
  ext/miniupnp ext/zstd ext/cpu_features ext/rcheevos ext/naett ext/libchdr ext/lua ext/libadrenotools ext/OpenXR-SDK
NDK="${ANDROID_HOME:?Set ANDROID_HOME}/ndk/27.0.12077973"
# Upstream's Android Libretro ndk-build target. NDK r27 disables C++ exceptions
# by default; upstream Application.mk uses the obsolete APP_GNUSTL_CPP_FEATURES.
# Enable exceptions explicitly for Core/LuaContext.cpp and the rest of PPSSPP.
# The upstream Unix Libretro Makefile uses link.T (export only retro_*).
# Android.mk omits it: FFmpeg ARM64 assembly has direct ADRP/ADD references to
# internal data and LLD rejects them if those symbols can be interposed.
# Localize static archive symbols, using the same upstream Libretro export map.
test -f "$SRC/libretro/link.T"
(
  cd "$SRC/libretro/jni"
  "$NDK/ndk-build" NDK_TOOLCHAIN_VERSION=clang APP_ABI=arm64-v8a APP_PLATFORM=android-26 APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true APP_CPPFLAGS=-fexceptions \
    APP_LDFLAGS="-Wl,--version-script=$SRC/libretro/link.T -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384" -j"$(nproc)"
)
OUT="$ROOT/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$OUT" "$ROOT/app/src/main/assets/licenses" "$ROOT/build/core-sources"
cp "$SRC/libretro/libs/arm64-v8a/libretro.so" "$OUT/libppsspp_libretro.so"
cp "$SRC/LICENSE.TXT" "$ROOT/app/src/main/assets/licenses/ppsspp-LICENSE.txt"
printf '%s\n' "PPSSPP v1.19.3 (GPLv2 and included third-party notices)" \
  "Pinned source: https://github.com/hrydgard/ppsspp/tree/$PIN" \
  "Build recipe: scripts/build_ppsspp_android.sh; local state bridge: scripts/patch_ppsspp_state.py" > "$ROOT/app/src/main/assets/licenses/ppsspp-source.txt"
# Bundle only upstream redistributable runtime assets, not user BIOS/ROMs.
python3 - "$SRC/assets" "$ROOT/app/src/main/assets/ppsspp-system.zip" <<'PY'
import sys, pathlib, zipfile
src=pathlib.Path(sys.argv[1])
assert (src/'ppge_atlas.zim').is_file(), 'PPSSPP atlas missing'
assert (src/'flash0').is_dir(), 'PPSSPP flash0 assets missing'
with zipfile.ZipFile(sys.argv[2],'w',zipfile.ZIP_DEFLATED) as z:
    for f in sorted(src.rglob('*')):
        if f.is_file() and not f.is_symlink() and not any(p.startswith('.') for p in f.relative_to(src).parts):
            z.write(f, f.relative_to(src).as_posix())
PY
READELF="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
"$READELF" -h "$OUT/libppsspp_libretro.so" | grep AArch64
SYMBOLS="$("$READELF" --dyn-syms --wide "$OUT/libppsspp_libretro.so")"
# Check every entry point required by PocketEngine, not merely one matching symbol.
for name in retro_api_version retro_set_environment retro_set_video_refresh retro_set_audio_sample \
  retro_set_audio_sample_batch retro_set_input_poll retro_set_input_state retro_set_controller_port_device \
  retro_init retro_deinit retro_get_system_info retro_get_system_av_info retro_load_game retro_unload_game \
  retro_run retro_get_memory_data retro_get_memory_size retro_serialize_size retro_serialize retro_unserialize retro_pocket_state_ready retro_pocket_save_state; do
  awk -v name="$name" '$7 != "UND" && $8 == name { found=1 } END { exit !found }' <<<"$SYMBOLS" || {
    echo "Missing defined Libretro entry point: $name" >&2; exit 1;
  }
done
DYNAMIC="$("$READELF" -d "$OUT/libppsspp_libretro.so")"
if grep -q TEXTREL <<<"$DYNAMIC"; then
  echo "Unexpected text relocations in PPSSPP Android shared library" >&2; exit 1
fi
echo "PPSSPP ARM64 Libretro API and relocation checks PASS"
# Preserve corresponding source, submodule contents and the exact build recipe in CI.
tar --exclude-vcs --exclude='ppsspp/libretro/obj' --exclude='ppsspp/libretro/libs' \
  -C "$ROOT/third_party" -czf "$ROOT/build/core-sources/ppsspp-$PIN.tar.gz" ppsspp
