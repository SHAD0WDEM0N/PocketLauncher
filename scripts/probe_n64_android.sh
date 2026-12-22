#!/usr/bin/env bash
# Default: source-build evidence only. Explicit local mode is for personal testing, never public CI.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODE="${1:-}"
if [[ -n "$MODE" && "$MODE" != "--local-private-build" && "$MODE" != "--owner-draft-build" ]]; then
  echo "Usage: $0 [--local-private-build]" >&2; exit 2
fi
if [[ "$MODE" == "--local-private-build" && "${GITHUB_ACTIONS:-}" == "true" ]]; then
  echo "Local N64 build is not permitted in public CI." >&2; exit 2
fi
PIN=8623e490a8773fcb6c10f424cebbdb0ac44e88ea
WORK="$(mktemp -d "${RUNNER_TEMP:-/tmp}/pocket-n64.XXXXXXXX")"
trap 'rm -rf "$WORK"' EXIT
SRC="$WORK/mupen64plus"
OBJ="$WORK/obj"
LIBS="$WORK/libs"
REPORT="$ROOT/build/n64-probe-report"
mkdir -p "$REPORT"
NDK="${ANDROID_HOME:?Set ANDROID_HOME}/ndk/27.0.12077973"
NDK_BUILD="$NDK/ndk-build"
READELF="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
test -x "$NDK_BUILD" && test -x "$READELF"

git init -q "$SRC"
git -C "$SRC" remote add origin https://github.com/libretro/mupen64plus-libretro-nx.git
git -C "$SRC" fetch --depth 1 origin "$PIN"
git -C "$SRC" checkout --detach FETCH_HEAD
test "$(git -C "$SRC" rev-parse HEAD)" = "$PIN"
printf '%s\n' "$PIN" > "$REPORT/upstream-revision.txt"
git -C "$SRC" ls-files -s > "$REPORT/tracked-inputs.txt"
# The only gitlink is under optional ParaLLEl RSP/lightning; it is deliberately
# not initialized. HLE RSP + GLideN64 GLES3 and the AArch64 dynarec are in-tree.
git -C "$SRC" submodule status --recursive > "$REPORT/submodules.txt" 2>/dev/null || true
cp "$SRC/libretro/jni/Android.mk" "$REPORT/upstream-Android.mk"
cp "$SRC/libretro/jni/Application.mk" "$REPORT/upstream-Application.mk"
cp "$SRC/Makefile.common" "$REPORT/upstream-Makefile.common"

# Keep the core GLES3 + dynarec; remove xBRZ and pre-26 private API code.
python3 "$ROOT/scripts/patch_n64_gpl_conflicts.py" "$SRC"
git -C "$SRC" diff --binary > "$REPORT/pocketlauncher-n64-remediation.patch"
test -s "$REPORT/pocketlauncher-n64-remediation.patch"
cp "$SRC/Makefile.common" "$REPORT/patched-Makefile.common"

# Official upstream NDK target (same entrypoint used by the core's Android CI).
# Command-line variables override the Android.mk ARM64 optional renderer defaults.
# Build dependencies from bundled C/C++ sources; no prebuilt libraries, Vulkan,
# Angrylion, optional LLE/CXD4 or ParaLLEl RSP. Limit compilation to ARM64 only.
ARGS=(
  "NDK_PROJECT_PATH=$SRC/libretro"
  "APP_BUILD_SCRIPT=$SRC/libretro/jni/Android.mk"
  "NDK_APPLICATION_MK=$SRC/libretro/jni/Application.mk"
  "NDK_OUT=$OBJ" "NDK_LIBS_OUT=$LIBS"
  "APP_ABI=arm64-v8a" "APP_PLATFORM=android-26" "APP_STL=c++_static"
  "APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true"
  "APP_SHORT_COMMANDS=false" "LOCAL_SHORT_COMMANDS=false"
  "APP_LDFLAGS=-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 -Wl,-Map,$WORK/n64.map"
  "GLES3=1" "GLES=0" "LLE=0" "HAVE_PARALLEL_RSP=0"
  "HAVE_PARALLEL_RDP=0" "HAVE_THR_AL=0"
  "SYSTEM_MINIZIP=0" "SYSTEM_LIBPNG=0" "SYSTEM_XXHASH=0" "SYSTEM_ZLIB=0"
  "V=1"
)
printf '%s\n' "${ARGS[@]}" > "$REPORT/selected-ndk-options.txt"
"$NDK_BUILD" "${ARGS[@]}" -j"$(nproc)" 2>&1 | tee "$REPORT/build.log"
CORE="$LIBS/arm64-v8a/libretro.so"
test -s "$CORE" && test -s "$WORK/n64.map"
"$READELF" -h -l -d --dyn-syms --wide "$CORE" > "$REPORT/elf.txt"
gzip -c "$WORK/n64.map" > "$REPORT/link-map.txt.gz"
python3 "$ROOT/scripts/inspect_n64_probe.py" "$SRC" "$OBJ" "$WORK/n64.map" "$REPORT"
if [[ -n "$MODE" ]]; then
  OUT="$ROOT/app/src/main/jniLibs/arm64-v8a"
  mkdir -p "$OUT" "$ROOT/app/src/main/assets/licenses" "$ROOT/build/core-sources"
  cp "$CORE" "$OUT/libmupen64_libretro.so"
  git -C "$SRC" archive --format=tar.gz -o "$ROOT/build/core-sources/mupen64-${PIN}.tar.gz" "$PIN"
  cp "$REPORT/pocketlauncher-n64-remediation.patch" "$ROOT/build/core-sources/mupen64-${PIN}-remediation.patch"
  cp "$SRC/LICENSE" "$ROOT/app/src/main/assets/licenses/mupen64-GPL-2.0.txt"
  printf 'Mupen64Plus-Next %s\nOwner testing only; xBRZ and pre-26 private graphics API excluded; complete GPL compatibility review outstanding.\nSource: https://github.com/libretro/mupen64plus-libretro-nx/tree/%s\nBuild recipe: scripts/probe_n64_android.sh\n' "$PIN" "$PIN" > "$ROOT/app/src/main/assets/licenses/mupen64-source.txt"
  echo "Local N64 core staged. Do not redistribute this experimental build."
else
  echo "N64 source probe PASS — no core or APK retained; manual licence gate still pending."
fi
