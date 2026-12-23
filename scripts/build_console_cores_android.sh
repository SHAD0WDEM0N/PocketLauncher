#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
NDK="${ANDROID_HOME:?Set ANDROID_HOME}/ndk/27.0.12077973"
OUT="$ROOT/app/src/main/jniLibs/arm64-v8a"
LICENSES="$ROOT/app/src/main/assets/licenses"
mkdir -p "$OUT" "$LICENSES" "$ROOT/third_party" "$ROOT/build/core-sources"
# Use upstream Android build definitions and pinned source; never download an unverified prebuilt .so.
fetch_core(){
  local repo="$1" pin="$2" src="$3"
  if [[ ! -d "$src/.git" ]]; then
    mkdir -p "$src"
    git -C "$src" init
    git -C "$src" remote add origin "https://github.com/$repo.git"
    git -C "$src" fetch --depth=1 origin "$pin"
    git -C "$src" checkout --detach FETCH_HEAD
  fi
  test "$(git -C "$src" rev-parse HEAD)" = "$pin"
}
verify_core(){
  local id="$1" readelf="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
  "$readelf" -h "$OUT/lib${id}_libretro.so" | grep AArch64
  local symbols
  symbols="$("$readelf" --dyn-syms --wide "$OUT/lib${id}_libretro.so")"
  for symbol in retro_run retro_load_game retro_api_version retro_set_controller_port_device retro_serialize retro_unserialize retro_get_memory_data retro_get_memory_size; do
    grep -E " ${symbol}$" <<<"$symbols"
  done
}
record_source(){
  local id="$1" repo="$2" pin="$3" src="$ROOT/third_party/$1"
  printf '%s\n' "Corresponding source: https://github.com/$repo/tree/$pin" > "$LICENSES/$id-source.txt"
  if [[ "$id" == bsnesmercury ]]; then
    printf '%s\n' "Local ARM64 coroutine correction: scripts/patch_bsnes_arm64.py; included in corresponding source archive" >> "$LICENSES/$id-source.txt"
    printf '%s\n' "DSP-3, DSP-4, ST-0010 and Cx4 high-level emulation removed: scripts/patch_bsnes_hle.py" >> "$LICENSES/$id-source.txt"
    git -C "$src" ls-files -z | tar -C "$src" --null -T - --transform="s,^,$id/," -czf "$ROOT/build/core-sources/$id-$pin.tar.gz"
  else
    git -C "$src" archive --prefix="$id/" --format=tar.gz "$pin" > "$ROOT/build/core-sources/$id-$pin.tar.gz"
  fi
}
build_core(){
  local id="$1" repo="$2" pin="$3" jni="$4" src="$ROOT/third_party/$1" build="$ROOT/build/$1-arm64"
  shift 4
  fetch_core "$repo" "$pin" "$src"
  if [[ "$id" == bsnesmercury ]]; then
    python3 "$ROOT/scripts/patch_bsnes_arm64.py" "$src/libco/aarch64.c"
    python3 "$ROOT/scripts/patch_bsnes_hle.py" "$src"
  fi
  if [[ "$id" == pcsx ]]; then
    git -C "$src" submodule update --init --depth=1 frontend/libpicofe
    test "$(git -C "$src/frontend/libpicofe" rev-parse HEAD)" = a2697389e76744cfa0c56c13a172845c45ede719
    git -C "$src/frontend/libpicofe" archive --prefix=pcsx/frontend/libpicofe/ --format=tar.gz HEAD > "$ROOT/build/core-sources/pcsx-libpicofe-a269738.tar.gz"
  fi
  "$NDK/ndk-build" -C "$src" -j2 \
    NDK_PROJECT_PATH="$src" APP_ABI=arm64-v8a APP_PLATFORM=android-26 \
    APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true \
    APP_BUILD_SCRIPT="$src/$jni/Android.mk" NDK_APPLICATION_MK="$src/$jni/Application.mk" \
    NDK_OUT="$build/obj" NDK_LIBS_OUT="$build/libs" "$@"
  cp "$build/libs/arm64-v8a/libretro.so" "$OUT/lib${id}_libretro.so"
  verify_core "$id"
  record_source "$id" "$repo" "$pin"
}
build_core fceumm libretro/libretro-fceumm fb919fb6fa881aaa6279b765d480220579e5c606 jni
cp third_party/fceumm/Copying "$LICENSES/fceumm-Copying.txt"
cp third_party/fceumm/src/ntsc/license.txt "$LICENSES/fceumm-ntsc-license.txt"
# Never silently retain a stale restricted core in a reused checkout.
rm -f "$OUT/libsnes9x_libretro.so" "$OUT/libgenesis_libretro.so" \
      "$LICENSES"/snes9x-*.txt "$LICENSES"/genesis-*.txt
build_core bsnesmercury libretro/bsnes-mercury 79d7f9de218b6ffa65a80bbdc5828532bc239232 target-libretro/jni PROFILE=performance
cp third_party/bsnesmercury/LICENSE "$LICENSES/bsnesmercury-GPL-3.0.txt"
# BlastEm's upstream Android ARM64 target uses generated CPU cores, not x86 JIT code.
BLAST_PIN=b910633a2564a167939891c1c66b8b8de0c6f22f
BLAST_SRC="$ROOT/third_party/blastem"
fetch_core libretro/blastem "$BLAST_PIN" "$BLAST_SRC"
LLVM="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
make -C "$BLAST_SRC" -f Makefile.libretro -j2 platform=android-arm64 \
  ANDROID_API=26 NDK_LLVM="$LLVM" AR="$LLVM/bin/llvm-ar" \
  LIBLDFLAGS="-Wl,--version-script=link.T -Wl,-Bsymbolic -Wl,-z,max-page-size=16384"
cp "$BLAST_SRC/blastem_libretro_android.so" "$OUT/libblastem_libretro.so"
verify_core blastem
record_source blastem libretro/blastem "$BLAST_PIN"
cp "$BLAST_SRC/COPYING" "$LICENSES/blastem-GPL-3.0.txt"
cp "$BLAST_SRC/libchdr/LICENSE.txt" "$LICENSES/blastem-libchdr-LICENSE.txt"
cp "$BLAST_SRC/lzma/LICENSE.txt" "$LICENSES/blastem-lzma-LICENSE.txt"
cp "$BLAST_SRC/zlib/LICENSE" "$LICENSES/blastem-zlib-LICENSE.txt"
build_core gearsystem drhelius/Gearsystem 68274737200a1a1af361c74a433731edc3bd6dad platforms/libretro/jni
cp third_party/gearsystem/LICENSE "$LICENSES/gearsystem-GPL-3.0.txt"
cp third_party/gearsystem/src/audio/COPYING.LESSER "$LICENSES/gearsystem-audio-LGPL.txt"
cp third_party/gearsystem/src/audio/emu2413/LICENSE.txt "$LICENSES/gearsystem-emu2413-LICENSE.txt"
build_core pcsx libretro/pcsx_rearmed e18c57469424764a191275868fa292da5899cb42 jni
cp third_party/pcsx/COPYING "$LICENSES/pcsx-GPL-2.0.txt"
cp third_party/pcsx/deps/libchdr/LICENSE.txt "$LICENSES/pcsx-libchdr-LICENSE.txt"
cp third_party/pcsx/deps/libchdr/deps/lzma-26.02/LICENSE "$LICENSES/pcsx-lzma-LICENSE.txt"
# Mednafen-derived cores: PC Engine (HuCard), Neo Geo Pocket/Color and WonderSwan/Color.
build_core beetlepce libretro/beetle-pce-fast-libretro 2e08e70fdb558ad865b738d48ffab5b03c4716e7 jni
cp third_party/beetlepce/COPYING "$LICENSES/beetlepce-GPL-2.0.txt"
NGP_PIN=a50d5ac288a81f2104ddf43195a4efdd15c72227
fetch_core libretro/beetle-ngp-libretro "$NGP_PIN" "$ROOT/third_party/beetlengp"
python3 "$ROOT/scripts/patch_ngp_save.py" "$ROOT/third_party/beetlengp"
build_core beetlengp libretro/beetle-ngp-libretro "$NGP_PIN" jni
grep -q retro_pocket_flush_save <<<"$("$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf" --dyn-syms --wide "$OUT/libbeetlengp_libretro.so")"
printf '%s\n' "Local change (cartridge save written safely and on request): scripts/patch_ngp_save.py" >> "$LICENSES/beetlengp-source.txt"
cp third_party/beetlengp/COPYING "$LICENSES/beetlengp-GPL-2.0.txt"
# Its Android.mk uses paths relative to the jni folder, so build from there.
WSWAN_PIN=4b01295838ea89e3f1355bbe4cb5cf98aa6108cd
WSWAN_SRC="$ROOT/third_party/beetlewswan"
fetch_core libretro/beetle-wswan-libretro "$WSWAN_PIN" "$WSWAN_SRC"
"$NDK/ndk-build" -C "$WSWAN_SRC/jni" -j2 \
  NDK_PROJECT_PATH="$WSWAN_SRC" APP_ABI=arm64-v8a APP_PLATFORM=android-26 \
  APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true \
  APP_BUILD_SCRIPT="$WSWAN_SRC/jni/Android.mk" NDK_APPLICATION_MK="$WSWAN_SRC/jni/Application.mk" \
  NDK_OUT="$ROOT/build/beetlewswan-arm64/obj" NDK_LIBS_OUT="$ROOT/build/beetlewswan-arm64/libs"
cp "$ROOT/build/beetlewswan-arm64/libs/arm64-v8a/libretro.so" "$OUT/libbeetlewswan_libretro.so"
verify_core beetlewswan
record_source beetlewswan libretro/beetle-wswan-libretro "$WSWAN_PIN"
cp "$WSWAN_SRC/COPYING" "$LICENSES/beetlewswan-GPL-2.0.txt"
# Nintendo DS: melonDS DS, a CMake build. It uses melonDS's replacement BIOS, so none is bundled.
NDS_PIN=f394adbacb5722ee97c1b37c8064da9a25818310
NDS_SRC="$ROOT/third_party/melondsds"
NDS_BUILD="$ROOT/build/melondsds-arm64"
fetch_core JesseTG/melonds-ds "$NDS_PIN" "$NDS_SRC"
# melonDS is named by branch upstream, so it is pinned to a commit here.
cmake -S "$NDS_SRC" -B "$NDS_BUILD" -G Ninja -DCMAKE_BUILD_TYPE=Release \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static \
  -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384" \
  -DCMAKE_MODULE_LINKER_FLAGS="-Wl,-z,max-page-size=16384" \
  -DMELONDS_REPOSITORY_TAG=16f127dbb587a73371827ce79689c5d237c4b59b
cmake --build "$NDS_BUILD" -j"$(nproc)" --target melondsds_libretro
NDS_LIB="$(find "$NDS_BUILD/src/libretro" -maxdepth 1 -name '*melondsds_libretro*.so' | head -1)"
"$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-unneeded -o "$OUT/libmelondsds_libretro.so" "$NDS_LIB"
verify_core melondsds
record_source melondsds JesseTG/melonds-ds "$NDS_PIN"
# The dependencies are compiled into the library, so their exact sources ship with it.
tar -czf "$ROOT/build/core-sources/melondsds-dependencies.tar.gz" --exclude=.git -C "$NDS_BUILD/_deps" \
  $(cd "$NDS_BUILD/_deps" && ls -d *-src)
cp "$NDS_SRC/LICENSE" "$LICENSES/melondsds-GPL-3.0.txt"
