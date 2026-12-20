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
# Android Libretro dependencies, pinned by PPSSPP's own gitlinks.
git -C "$SRC" submodule update --init --recursive --depth 1 --jobs 4 -- \
  libretro/libretro-common ffmpeg ext/armips ext/glslang ext/SPIRV-Cross ext/rapidjson \
  ext/miniupnp ext/zstd ext/cpu_features ext/rcheevos ext/naett ext/libchdr ext/lua ext/libadrenotools ext/OpenXR-SDK
NDK="${ANDROID_HOME:?Set ANDROID_HOME}/ndk/27.0.12077973"
# Upstream's Android Libretro ndk-build target. NDK r27 disables C++ exceptions
# by default; upstream Application.mk uses the obsolete APP_GNUSTL_CPP_FEATURES.
# Enable exceptions explicitly for Core/LuaContext.cpp and the rest of PPSSPP.
(
  cd "$SRC/libretro/jni"
  "$NDK/ndk-build" NDK_TOOLCHAIN_VERSION=clang APP_ABI=arm64-v8a APP_PLATFORM=android-26 APP_CPPFLAGS=-fexceptions -j"$(nproc)"
)
OUT="$ROOT/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$OUT" "$ROOT/app/src/main/assets/licenses" "$ROOT/build/core-sources"
cp "$SRC/libretro/libs/arm64-v8a/libretro.so" "$OUT/libppsspp_libretro.so"
cp "$SRC/LICENSE.TXT" "$ROOT/app/src/main/assets/licenses/ppsspp-LICENSE.txt"
printf '%s\n' "PPSSPP v1.19.3 (GPLv2 and included third-party notices)" \
  "Pinned source: https://github.com/hrydgard/ppsspp/tree/$PIN" \
  "Build recipe: scripts/build_ppsspp_android.sh" > "$ROOT/app/src/main/assets/licenses/ppsspp-source.txt"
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
"$READELF" --dyn-syms --wide "$OUT/libppsspp_libretro.so" | grep -E 'retro_(run|load_game|api_version)$'
# Preserve corresponding source, submodule contents and the exact build recipe in CI.
tar --exclude-vcs --exclude='ppsspp/libretro/obj' --exclude='ppsspp/libretro/libs' \
  -C "$ROOT/third_party" -czf "$ROOT/build/core-sources/ppsspp-$PIN.tar.gz" ppsspp
