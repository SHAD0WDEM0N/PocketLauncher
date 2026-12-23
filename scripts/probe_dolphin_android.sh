#!/usr/bin/env bash
# Source-build evidence only: compiles the GameCube candidate and keeps no core or APK.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PIN=e322f66d9cca0396cdfa540878f6bac3beb0d1c5
WORK="$(mktemp -d "${RUNNER_TEMP:-/tmp}/pocket-dolphin.XXXXXXXX")"
trap 'rm -rf "$WORK"' EXIT
SRC="$WORK/dolphin"
OUT="$WORK/build"
REPORT="$ROOT/build/dolphin-probe-report"
mkdir -p "$REPORT"
NDK="${ANDROID_HOME:?Set ANDROID_HOME}/ndk/27.0.12077973"
READELF="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"

git init -q "$SRC"
git -C "$SRC" remote add origin https://github.com/libretro/dolphin.git
git -C "$SRC" fetch -q --depth 1 origin "$PIN"
git -C "$SRC" checkout -q --detach FETCH_HEAD
test "$(git -C "$SRC" rev-parse HEAD)" = "$PIN"
# Windows-only prebuilt dependencies are not fetched.
git -C "$SRC" -c submodule.Externals/Qt.update=none -c submodule.Externals/FFmpeg-bin.update=none \
  submodule update -q --init --recursive --depth 1
git -C "$SRC" submodule status --recursive > "$REPORT/submodules.txt"

python3 "$ROOT/scripts/patch_dolphin_gamecube.py" "$SRC" "$WORK/removed-keys.bin"

cmake -S "$SRC" -B "$OUT" -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static \
  -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DCMAKE_BUILD_TYPE=Release \
  -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384" \
  -DLIBRETRO=ON -DENABLE_LTO=OFF -DENABLE_ANALYTICS=OFF -DENABLE_AUTOUPDATE=OFF \
  -DUSE_RETRO_ACHIEVEMENTS=OFF -DENABLE_TESTS=OFF -DENCODE_FRAMEDUMPS=OFF 2>&1 | tee "$REPORT/configure.log"
cmake --build "$OUT" --target dolphin_libretro 2>&1 | tee "$REPORT/build.log"

CORE="$(find "$OUT" -name 'dolphin_libretro*.so' -print -quit)"
test -s "$CORE"
"$READELF" -h -l -d --dyn-syms --wide "$CORE" > "$REPORT/elf.txt"
"$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" -o "$WORK/stripped.so" "$CORE"
{ echo "unstripped $(stat -c %s "$CORE")"; echo "stripped $(stat -c %s "$WORK/stripped.so")"
  echo "sys-folder-bytes $(du -sb "$SRC/Data/Sys" | cut -f1)"; } > "$REPORT/sizes.txt"
python3 - "$CORE" "$WORK/removed-keys.bin" <<'PY' | tee "$REPORT/key-check.txt"
import pathlib, sys
core = pathlib.Path(sys.argv[1]).read_bytes()
keys = pathlib.Path(sys.argv[2]).read_bytes()
found = sum(keys[i:i + 16] in core for i in range(0, len(keys), 16))
print(f"removed Wii keys present in core: {found}")
sys.exit(1 if found else 0)
PY
# Headline results as run annotations, readable from the run page without the report download.
echo "::notice title=Sizes::$(tr '\n' ' ' < "$REPORT/sizes.txt")"
echo "::notice title=Keys::$(cat "$REPORT/key-check.txt")"
echo "::notice title=Libraries::$(grep -o 'Shared library: \[[^]]*\]' "$REPORT/elf.txt" | sed 's/.*\[//;s/\]//' | tr '\n' ' ')"
echo "::notice title=LoadAlignment::$(awk '$1=="LOAD"{print $NF}' "$REPORT/elf.txt" | sort -u | tr '\n' ' ')"
echo "GameCube source probe PASS: no core or APK retained."
