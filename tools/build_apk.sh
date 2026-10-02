#!/usr/bin/env bash
# Baut Bloom: Inhalte übersetzen, Tests, Debug-APK. Mit --install direkt aufs Handy (USB-Debugging).
#   tools/build_apk.sh               Debug-APK
#   tools/build_apk.sh --install     Debug-APK bauen und per adb installieren
#   tools/build_apk.sh --release     signierte Release-APK (braucht keystore.properties)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
[ -f tools/android-env.sh ] || { echo "Zuerst tools/setup_android.sh ausführen."; exit 1; }
source tools/android-env.sh

echo "== Inhalte (YAML -> JSON, Audio)"
if command -v uv >/dev/null; then uv run --quiet --with pyyaml python tools/build_content.py
else python3 -c "import yaml" 2>/dev/null || { echo "pyyaml fehlt: pip install --user pyyaml"; exit 1; }; python3 tools/build_content.py; fi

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
