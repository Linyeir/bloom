#!/usr/bin/env bash
# Checks the release APK and puts the files of a release into dist/: APK, checksum, R8 mapping.
#   tools/collect_release.sh VERSION VERSION_CODE      after ./gradlew assembleRelease, needs ANDROID_HOME
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="$1"; CODE="$2"
BT="$ANDROID_HOME/build-tools/36.0.0"
OUT=app/build/outputs
APK=$OUT/apk/release/app-release.apk
[ -f "$APK" ] || { echo "$APK is missing. Without a signing key Gradle only writes app-release-unsigned.apk."; exit 1; }

"$BT/apksigner" verify --print-certs "$APK"
BADGING="$("$BT/aapt2" dump badging "$APK")"
BADGING="${BADGING%%$'\n'*}"    # first line; `| head -1` would fail under pipefail
echo "$BADGING"
WANT="package: name='net.linyeir.bloom' versionCode='$CODE' versionName='$VERSION' "
[[ "$BADGING" == "$WANT"* ]] || { echo "The APK is not version $VERSION ($CODE)."; exit 1; }

rm -rf dist && mkdir dist
cp "$APK" "dist/bloom-v$VERSION.apk"
# Needed to read crash traces of this version, because R8 renames the classes.
gzip -c $OUT/mapping/release/mapping.txt > "dist/bloom-v$VERSION-mapping.txt.gz"
(cd dist && sha256sum "bloom-v$VERSION.apk" > "bloom-v$VERSION.apk.sha256")
ls -l dist
