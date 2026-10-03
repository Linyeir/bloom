#!/usr/bin/env bash
# Builds Bloom: compiles the content, runs the tests, builds a debug APK. With --install straight onto the phone (USB debugging).
#   tools/build_apk.sh               debug APK
#   tools/build_apk.sh --install     build the debug APK and install it with adb
#   tools/build_apk.sh --release     signed release APK (needs keystore.properties)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
[ -f tools/android-env.sh ] || { echo "Run tools/setup_android.sh first."; exit 1; }
source tools/android-env.sh

echo "== Content (YAML -> JSON, audio)"
if command -v uv >/dev/null; then uv run --quiet --with pyyaml python tools/build_content.py
else python3 -c "import yaml" 2>/dev/null || { echo "pyyaml is missing: pip install --user pyyaml"; exit 1; }; python3 tools/build_content.py; fi

MODE=debug; INSTALL=0
for a in "$@"; do case "$a" in --install) INSTALL=1 ;; --release) MODE=release ;; esac; done

echo "== Tests"
./gradlew --quiet testDebugUnitTest
if [ "$MODE" = release ]; then
  ./gradlew assembleRelease
  APK=app/build/outputs/apk/release/app-release.apk
else
  ./gradlew assembleDebug
  APK=app/build/outputs/apk/debug/app-debug.apk
fi
echo "APK: $APK"
if [ "$INSTALL" = 1 ]; then adb install -r "$APK"; fi
