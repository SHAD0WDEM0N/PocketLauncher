#!/usr/bin/env bash
# Build the pinned GameCube core for the APK, with its support files, notices and matching source.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PIN=e322f66d9cca0396cdfa540878f6bac3beb0d1c5
WORK="$(mktemp -d "${RUNNER_TEMP:-/tmp}/pocket-dolphin-build.XXXXXXXX")"
trap 'rm -rf "$WORK"' EXIT
SRC="$WORK/dolphin"
OUT="$WORK/build"
REPORT="$ROOT/build/dolphin-build-report"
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
OUT_LIB="$ROOT/app/src/main/jniLibs/arm64-v8a"
ASSETS="$ROOT/app/src/main/assets/licenses"
SOURCES="$ROOT/build/core-sources"
mkdir -p "$OUT_LIB" "$ASSETS" "$SOURCES"
"$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" -o "$OUT_LIB/libdolphin_libretro.so" "$CORE"

# Fail the build if any removed Wii key survived into the shipped library.
python3 - "$OUT_LIB/libdolphin_libretro.so" "$WORK/removed-keys.bin" <<'PY'
import pathlib, sys
core = pathlib.Path(sys.argv[1]).read_bytes()
keys = pathlib.Path(sys.argv[2]).read_bytes()
found = sum(keys[i:i + 16] in core for i in range(0, len(keys), 16))
print(f"removed Wii keys present in core: {found}")
sys.exit(1 if found else 0)
PY

# Per-game settings and shaders only: no BIOS, no logos or interface art.
python3 - "$SRC/Data/Sys" "$ROOT/app/src/main/assets/dolphin-sys.zip" <<'PY'
import pathlib, sys, zipfile
src, out = pathlib.Path(sys.argv[1]), sys.argv[2]
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for f in sorted(src.rglob("*")):
        rel = f.relative_to(src)
        if not f.is_file() or f.is_symlink() or rel.parts[0] == "Themes":
            continue
        if rel.parts[0] == "Resources" and f.suffix.lower() == ".png":
            continue
        z.write(f, rel.as_posix())
PY

cp "$SRC/COPYING" "$ASSETS/dolphin-COPYING.txt"
python3 - "$SRC" "$ASSETS/dolphin-COPYING.txt" <<'PY'
from pathlib import Path
import re, sys
src = Path(sys.argv[1])
with open(sys.argv[2], "a", encoding="utf-8") as out:
    for f in sorted(src.rglob("*")):
        if not f.is_file() or f.is_symlink() or ".git" in f.parts or f == src / "COPYING":
            continue
        named = re.match(r"(?i)^(license|licence|copying|notice)(?:[._-].*)?$", f.name)
        if (named or f.parent == src / "LICENSES") and f.stat().st_size < 1000000:
            out.write("\n\n--- " + f.relative_to(src).as_posix() + " ---\n" + f.read_text(errors="replace"))
PY
printf '%s\n' "Dolphin (libretro; GPL-2.0-or-later and component-specific terms; candidate, review pending)" \
  "Pinned source: https://github.com/libretro/dolphin/tree/$PIN" \
  "Build recipe: scripts/build_dolphin_android.sh; Wii key removal: scripts/patch_dolphin_gamecube.py" \
  "GameCube only. No BIOS, game or console key is included." > "$ASSETS/dolphin-source.txt"
# The source archive is taken from the patched tree, so it holds no console keys either.
tar --exclude-vcs -C "$WORK" -czf "$SOURCES/dolphin-$PIN.tar.gz" dolphin
echo "Dolphin GameCube candidate built; public release review remains pending."
