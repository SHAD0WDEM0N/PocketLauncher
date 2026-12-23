#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
HEADER="$ROOT/third_party/mgba/src/platform/libretro"
test -f "$HEADER/libretro.h"
JAVA_HOME="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/include/android" "$TMP/classes"
# Only Android logging is shimmed; JNI and the production host are compiled unchanged.
cat > "$TMP/include/android/log.h" <<'LOG'
#pragma once
#include <stdarg.h>
#define ANDROID_LOG_INFO 4
#define ANDROID_LOG_ERROR 6
static inline int __android_log_vprint(int,const char*,const char*,va_list){return 0;}
static inline int __android_log_print(int,const char*,const char*,...){return 0;}
LOG
g++ -std=c++17 -O2 -DNDEBUG -shared -fPIC -I"$HEADER" tests/native/fake_libretro.cpp -o "$TMP/libmgba_libretro.so"
g++ -std=c++17 -O2 -DNDEBUG -DREQUIRE_GAME_PATH -shared -fPIC -I"$HEADER" tests/native/fake_libretro.cpp -o "$TMP/libgearsystem_libretro.so"
for core in fceumm bsnesmercury blastem pcsx; do
    ln -s libmgba_libretro.so "$TMP/lib${core}_libretro.so"
done
# Also exercise the optimized host configuration used by permanently signed builds.
g++ -std=c++17 -O2 -DNDEBUG -shared -fPIC -I"$HEADER" -I"$TMP/include" -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" \
    app/src/main/cpp/pocket_engine.cpp -ldl -pthread -lz -o "$TMP/libpocket-engine.so"
"$JAVA_HOME/bin/javac" -d "$TMP/classes" tests/native/PocketEngine.java
LD_LIBRARY_PATH="$TMP${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" "$JAVA_HOME/bin/java" -cp "$TMP/classes" \
    com.example.pocketlauncher.engine.PocketEngine "$TMP/libpocket-engine.so"

# Ensure the same production VFS opens read-only disc descriptors and preserves independent offsets.
g++ -std=c++17 -I"$HEADER" -I"$ROOT/app/src/main/cpp" "$ROOT/tests/native/disc_vfs_test.cpp" -o "$TMP/disc-vfs-test"
(cd "$TMP" && ./disc-vfs-test)

# Compressed GameCube state files.
g++ -std=c++17 -I"$ROOT/app/src/main/cpp" "$ROOT/tests/native/state_file_test.cpp" -lz -o "$TMP/state-file-test"
(cd "$TMP" && ./state-file-test)
