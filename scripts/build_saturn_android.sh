#!/usr/bin/env bash
# Sega Saturn: YabaSanshiro's libretro branch, built with its own Android definitions. Needs a retail BIOS at run time.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
NDK="${ANDROID_HOME:?Set ANDROID_HOME}/ndk/27.0.12077973"
PIN=848ad362e946dee15ff6f9fa66a61366913eda8e
SRC="$ROOT/third_party/yabasanshiro"
BUILD="$ROOT/build/yabasanshiro-arm64"
OUT="$ROOT/app/src/main/jniLibs/arm64-v8a"
LICENSES="$ROOT/app/src/main/assets/licenses"
mkdir -p "$OUT" "$LICENSES" "$ROOT/build/core-sources"
if [[ ! -d "$SRC/.git" ]]; then
  mkdir -p "$SRC"
  git -C "$SRC" init
  git -C "$SRC" remote add origin https://github.com/libretro/yabause.git
  git -C "$SRC" fetch --depth=1 origin "$PIN"
  git -C "$SRC" checkout --detach FETCH_HEAD
fi
test "$(git -C "$SRC" rev-parse HEAD)" = "$PIN"
JNI="$SRC/yabause/src/libretro/jni"
"$NDK/ndk-build" -C "$JNI" -j"$(nproc)" \
  NDK_PROJECT_PATH="$SRC" APP_ABI=arm64-v8a APP_PLATFORM=android-26 \
  APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true \
  APP_BUILD_SCRIPT="$JNI/Android.mk" NDK_APPLICATION_MK="$JNI/Application.mk" \
  NDK_OUT="$BUILD/obj" NDK_LIBS_OUT="$BUILD/libs"
cp "$BUILD/libs/arm64-v8a/libretro.so" "$OUT/libyabasanshiro_libretro.so"
READELF="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
"$READELF" -h "$OUT/libyabasanshiro_libretro.so" | grep AArch64
"$READELF" --dyn-syms --wide "$OUT/libyabasanshiro_libretro.so" | grep -E ' retro_(run|load_game|serialize|unserialize)$'
echo "Corresponding source: https://github.com/libretro/yabause/tree/$PIN" > "$LICENSES/yabasanshiro-source.txt"
git -C "$SRC" archive --prefix=yabasanshiro/ --format=tar.gz "$PIN" > "$ROOT/build/core-sources/yabasanshiro-$PIN.tar.gz"
cp "$SRC/LICENSE" "$LICENSES/yabasanshiro-GPL-2.0.txt"
