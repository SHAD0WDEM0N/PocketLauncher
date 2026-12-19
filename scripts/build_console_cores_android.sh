#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
NDK="${ANDROID_HOME:?Set ANDROID_HOME}/ndk/27.0.12077973"
OUT="$ROOT/app/src/main/jniLibs/arm64-v8a"
LICENSES="$ROOT/app/src/main/assets/licenses"
mkdir -p "$OUT" "$LICENSES" "$ROOT/third_party" "$ROOT/build/core-sources"
# Use upstream Android build definitions and pinned source; never download an unverified prebuilt .so.
build_core(){
  local id="$1" repo="$2" pin="$3" jni="$4" src="$ROOT/third_party/$1" build="$ROOT/build/$1-arm64"
  if [[ ! -d "$src/.git" ]]; then
    mkdir -p "$src"
    git -C "$src" init
    git -C "$src" remote add origin "https://github.com/$repo.git"
    git -C "$src" fetch --depth=1 origin "$pin"
    git -C "$src" checkout --detach FETCH_HEAD
  fi
  test "$(git -C "$src" rev-parse HEAD)" = "$pin"
  if [[ "$id" == pcsx ]]; then
    git -C "$src" submodule update --init --depth=1 frontend/libpicofe
    test "$(git -C "$src/frontend/libpicofe" rev-parse HEAD)" = a2697389e76744cfa0c56c13a172845c45ede719
    git -C "$src/frontend/libpicofe" archive --prefix=pcsx/frontend/libpicofe/ --format=tar.gz HEAD > "$ROOT/build/core-sources/pcsx-libpicofe-a269738.tar.gz"
  fi
  "$NDK/ndk-build" -C "$src" -j2 \
    NDK_PROJECT_PATH="$src" APP_ABI=arm64-v8a APP_PLATFORM=android-26 \
    APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true \
    APP_BUILD_SCRIPT="$src/$jni/Android.mk" NDK_APPLICATION_MK="$src/$jni/Application.mk" \
    NDK_OUT="$build/obj" NDK_LIBS_OUT="$build/libs"
  cp "$build/libs/arm64-v8a/libretro.so" "$OUT/lib${id}_libretro.so"
  local readelf="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
  "$readelf" -h "$OUT/lib${id}_libretro.so" | grep AArch64
  for symbol in retro_run retro_load_game retro_api_version retro_set_controller_port_device retro_serialize retro_unserialize; do
    "$readelf" --dyn-syms --wide "$OUT/lib${id}_libretro.so" | grep -E " ${symbol}$"
  done
  printf '%s\n' "Corresponding source: https://github.com/$repo/tree/$pin" > "$LICENSES/$id-source.txt"
  git -C "$src" archive --prefix="$id/" --format=tar.gz "$pin" > "$ROOT/build/core-sources/$id-$pin.tar.gz"
}
build_core fceumm libretro/libretro-fceumm fb919fb6fa881aaa6279b765d480220579e5c606 jni
cp third_party/fceumm/Copying "$LICENSES/fceumm-Copying.txt"
cp third_party/fceumm/src/ntsc/license.txt "$LICENSES/fceumm-ntsc-license.txt"
build_core snes9x libretro/snes9x af870e0e46e02c64818d02db221040cc06d4aafc libretro/jni
cp third_party/snes9x/LICENSE "$LICENSES/snes9x-LICENSE.txt"
build_core genesis libretro/Genesis-Plus-GX 51348f65738b0c75f4b8b4488fbc67645e3769af libretro/jni
cp third_party/genesis/LICENSE.txt "$LICENSES/genesis-LICENSE.txt"
build_core pcsx libretro/pcsx_rearmed e18c57469424764a191275868fa292da5899cb42 jni
cp third_party/pcsx/COPYING "$LICENSES/pcsx-GPL-2.0.txt"
cp third_party/pcsx/deps/libchdr/LICENSE.txt "$LICENSES/pcsx-libchdr-LICENSE.txt"
cp third_party/pcsx/deps/libchdr/deps/lzma-26.02/LICENSE "$LICENSES/pcsx-lzma-LICENSE.txt"
