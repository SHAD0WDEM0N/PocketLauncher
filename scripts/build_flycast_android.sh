#!/usr/bin/env bash
# Build pinned retail-disc-only Dreamcast candidate from source.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PIN=ec8e7148994762bc5f6778add4f460558a19c96a
WORK="$(mktemp -d "${RUNNER_TEMP:-/tmp}/pocket-flycast.XXXXXXXX")"
trap 'rm -rf "$WORK"' EXIT
SRC="$WORK/flycast"
BUILD="$WORK/build"
REPORT="$ROOT/build/flycast-build-report"
mkdir -p "$REPORT"
NDK="${ANDROID_HOME:?Set ANDROID_HOME}/ndk/27.0.12077973"
CMAKE="$ANDROID_HOME/cmake/3.22.1/bin/cmake"
NINJA="$ANDROID_HOME/cmake/3.22.1/bin/ninja"
READELF="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
test -x "$CMAKE" && test -x "$NINJA" && test -x "$READELF"

git init -q "$SRC"
git -C "$SRC" remote add origin https://github.com/flyinghead/flycast.git
git -C "$SRC" fetch --depth 1 origin "$PIN"
git -C "$SRC" checkout --detach FETCH_HEAD
test "$(git -C "$SRC" rev-parse HEAD)" = "$PIN"
# Selected target dependency set; no desktop, Vulkan or standalone Android shell.
git -C "$SRC" submodule update --init --recursive --depth 1 --jobs 4 -- \
  core/deps/libchdr core/deps/tinygettext core/deps/asio
git -C "$SRC" submodule foreach --recursive 'test "$(git rev-parse HEAD)" = "$sha1"'
git -C "$SRC" submodule status --recursive > "$REPORT/submodules.txt"
printf '%s\n' "$PIN" > "$REPORT/upstream-revision.txt"
cp "$SRC/resources/resources.cmake" "$REPORT/upstream-resource-manifest.txt"
python3 "$ROOT/scripts/patch_flycast_dreamcast.py" "$SRC"

# Generate reproducible Android API 26 ARM64 GLES-only Libretro target.
# Force bundled static libraries; no external opaque runtime or APK is produced.
"$CMAKE" -S "$SRC" -B "$BUILD" -G Ninja \
  -DCMAKE_MAKE_PROGRAM="$NINJA" \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static \
  -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON \
  -DCMAKE_BUILD_TYPE=Release -DCMAKE_EXPORT_COMPILE_COMMANDS=ON \
  -DCMAKE_POSITION_INDEPENDENT_CODE=ON -DBUILD_SHARED_LIBS=OFF \
  -DLIBRETRO=ON -DUSE_GLES=ON -DUSE_GLES2=OFF -DUSE_VULKAN=OFF \
  -DUSE_HOST_LIBZIP=OFF -DUSE_HOST_LIBCHDR=OFF -DUSE_HOST_SDL=OFF -DUSE_HOST_GLSLANG=OFF \
  -DUSE_OPENMP=OFF -DUSE_LUA=OFF -DUSE_BREAKPAD=OFF -DUSE_DISCORD=OFF \
  -DUSE_LIBCDIO=OFF -DENABLE_GDB_SERVER=OFF -DENABLE_CTEST=OFF -DBUILD_TESTING=OFF \
  -DSENTRY_UPLOAD_URL= \
  -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384 -Wl,-Map,$BUILD/flycast.map" \
  2>&1 | tee "$REPORT/configure.log"
cp "$BUILD/compile_commands.json" "$REPORT/compile_commands.json"
grep -E '^(ANDROID_|CMAKE_ANDROID_|CMAKE_BUILD_TYPE|LIBRETRO:|USE_|ENABLE_GDB_SERVER:|BUILD_SHARED_LIBS:)' \
  "$BUILD/CMakeCache.txt" > "$REPORT/selected-cmake-options.txt"

# Only build the Libretro target and what it actually requires.
"$CMAKE" --build "$BUILD" --target flycast_libretro --parallel "$(nproc)" 2>&1 | tee "$REPORT/build.log"
CORE="$BUILD/flycast_libretro.so"
test -s "$CORE"
"$NINJA" -C "$BUILD" -t commands flycast_libretro > "$REPORT/target-commands.txt"
"$NINJA" -C "$BUILD" -t deps > "$REPORT/compiled-dependencies.txt"
test -s "$BUILD/flycast.map"
gzip -c "$BUILD/flycast.map" > "$REPORT/link-map.txt.gz"
"$READELF" -h -l -d --dyn-syms --wide "$CORE" > "$REPORT/elf.txt"
python3 "$ROOT/scripts/inspect_flycast_probe.py" "$SRC" "$BUILD" "$CORE" "$REPORT"
# Preserve matching source and license material alongside the candidate.
OUT="$ROOT/app/src/main/jniLibs/arm64-v8a"
ASSETS="$ROOT/app/src/main/assets/licenses"
mkdir -p "$OUT" "$ASSETS" "$ROOT/build/core-sources"
cp "$CORE" "$OUT/libflycast_libretro.so"
cp "$SRC/LICENSE" "$ASSETS/flycast-LICENSE.txt"
python3 - "$SRC" "$ASSETS/flycast-LICENSE.txt" <<'PY'
from pathlib import Path
import sys, re
src=Path(sys.argv[1])
with open(sys.argv[2],"a",encoding="utf-8") as out:
    for f in sorted(src.rglob("*")):
        if not f.is_file() or f.is_symlink() or ".git" in f.parts or f==src/"LICENSE": continue
        if re.match(r"(?i)^(license|licence|copying|notice)(?:[._-].*)?$", f.name) and f.stat().st_size<1000000:
            out.write("\n\n--- "+f.relative_to(src).as_posix()+" ---\n"+f.read_text(errors="replace"))
PY
printf '%s\n' "Flycast (GPL-2.0-or-later and component-specific terms; candidate, review pending)" \
  "Pinned source: https://github.com/flyinghead/flycast/tree/$PIN" \
  "Build recipe: scripts/build_flycast_android.sh; retail-only patch: scripts/patch_flycast_dreamcast.py" \
  "No BIOS, ROM, or arcade resource bundle is included." > "$ASSETS/flycast-source.txt"
# Exclude unused binary resource assets from source archive.
tar --exclude-vcs --exclude='flycast/fonts/*.zip' --exclude='flycast/resources/flash' \
  --exclude='flycast/resources/picture' -C "$WORK" -czf "$ROOT/build/core-sources/flycast-$PIN.tar.gz" flycast
echo "Flycast ARM64 candidate compiled; public release review remains pending."
