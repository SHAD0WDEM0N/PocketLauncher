#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
PIN=26b7884bc25a5933960f3cdcd98bac1ae14d42e2
SRC="$PWD/third_party/mgba"
if [[ ! -d "$SRC/.git" ]]; then
  mkdir -p "$SRC"
  git -C "$SRC" init
  git -C "$SRC" remote add origin https://github.com/mgba-emu/mgba.git
  git -C "$SRC" fetch --depth=1 origin "$PIN"
  git -C "$SRC" checkout --detach FETCH_HEAD
fi
test "$(git -C "$SRC" rev-parse HEAD)" = "$PIN"
NDK="${ANDROID_HOME:?Set ANDROID_HOME}/ndk/27.0.12077973"
CMAKE="$ANDROID_HOME/cmake/3.22.1/bin/cmake"
"$CMAKE" -S "$SRC" -B "$PWD/build/mgba-arm64" -G Ninja \
  -DCMAKE_POLICY_DEFAULT_CMP0057=NEW \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DCMAKE_MAKE_PROGRAM="$ANDROID_HOME/cmake/3.22.1/bin/ninja" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DCMAKE_BUILD_TYPE=Release \
  -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON \
  -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384" \
  -DBUILD_LIBRETRO=ON -DSKIP_LIBRARY=ON -DBUILD_QT=OFF -DBUILD_SDL=OFF \
  -DBUILD_GL=OFF -DBUILD_GLES2=OFF -DBUILD_GLES3=OFF -DBUILD_LTO=OFF \
  -DDISABLE_DEPS=ON -DUSE_DEBUGGERS=OFF -DUSE_EDITLINE=OFF -DUSE_GDB_STUB=OFF \
  -DUSE_FFMPEG=OFF -DUSE_ZLIB=OFF -DUSE_MINIZIP=OFF -DUSE_PNG=OFF \
  -DUSE_LIBZIP=OFF -DUSE_SQLITE3=OFF -DUSE_ELF=OFF -DUSE_LUA=OFF -DUSE_LZMA=OFF \
  -DUSE_DISCORD_RPC=OFF -DUSE_EPOXY=OFF -DENABLE_SCRIPTING=OFF -DM_CORE_GB=ON -DM_CORE_GBA=ON
"$CMAKE" --build "$PWD/build/mgba-arm64" --target mgba_libretro --parallel 2
OUT=app/src/main/jniLibs/arm64-v8a
mkdir -p "$OUT" app/src/main/assets/licenses
cp build/mgba-arm64/mgba_libretro.so "$OUT/libmgba_libretro.so"
cp "$SRC/LICENSE" app/src/main/assets/licenses/mgba-MPL-2.0.txt
printf '%s\n' "mGBA 0.10.5, MPL-2.0" "Corresponding source: https://github.com/mgba-emu/mgba/tree/$PIN" > app/src/main/assets/licenses/mgba-source.txt
READELF="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
"$READELF" -h "$OUT/libmgba_libretro.so" | grep AArch64
"$READELF" --dyn-syms --wide "$OUT/libmgba_libretro.so" | grep -E 'retro_(run|load_game|api_version)$'
# Preserve the pinned source alongside the other core source archives.
mkdir -p build/core-sources
git -C "$SRC" archive --prefix=mgba/ --format=tar.gz "$PIN" > "build/core-sources/mgba-$PIN.tar.gz"
