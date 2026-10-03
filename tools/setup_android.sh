#!/usr/bin/env bash
# One-time setup for building Bloom, without Android Studio and without root.
# Installs into ~/.local/share/bloom-toolchain: JDK 21, the Android SDK (platform 36) and Gradle.
# Also downloads the fonts (Fraunces, Nunito; OFL) and creates the Gradle wrapper.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TC="${BLOOM_TOOLCHAIN:-$HOME/.local/share/bloom-toolchain}"
GRADLE_VERSION=8.14.3
CMDLINE_ZIP=commandlinetools-linux-11076708_latest.zip
mkdir -p "$TC"
case "$(uname -m)" in x86_64) ARCH=x64 ;; aarch64|arm64) ARCH=aarch64 ;; *) echo "Unknown architecture"; exit 1 ;; esac

fetch() { curl -fL --retry 5 --retry-delay 3 -o "$2" "$1"; }

# 1. JDK 21 (Eclipse Temurin)
if [ ! -x "$TC/jdk/bin/java" ]; then
  echo "== JDK 21"
  fetch "https://api.adoptium.net/v3/binary/latest/21/ga/linux/$ARCH/jdk/hotspot/normal/eclipse" "$TC/jdk.tar.gz"
  mkdir -p "$TC/jdk" && tar xzf "$TC/jdk.tar.gz" -C "$TC/jdk" --strip-components=1 && rm "$TC/jdk.tar.gz"
fi
export JAVA_HOME="$TC/jdk"

# 2. Android SDK
export ANDROID_HOME="$TC/android-sdk"
if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "== Android cmdline-tools"
  fetch "https://dl.google.com/android/repository/$CMDLINE_ZIP" "$TC/cmdline.zip"
  mkdir -p "$ANDROID_HOME/cmdline-tools" && rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  unzip -q "$TC/cmdline.zip" -d "$ANDROID_HOME/cmdline-tools" && mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  rm "$TC/cmdline.zip"
fi
SDKM="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
echo "== SDK packages (licences are accepted automatically)"
yes | "$SDKM" --licenses >/dev/null || true
"$SDKM" "platform-tools" "platforms;android-36" "build-tools;36.0.0" "build-tools;35.0.0"

# 3. Gradle (only for the wrapper)
if [ ! -x "$TC/gradle/bin/gradle" ]; then
  echo "== Gradle $GRADLE_VERSION"
  fetch "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" "$TC/gradle.zip"
  unzip -q "$TC/gradle.zip" -d "$TC" && rm -rf "$TC/gradle" && mv "$TC/gradle-$GRADLE_VERSION" "$TC/gradle" && rm "$TC/gradle.zip"
fi

# 4. Fonts (Google Fonts, SIL Open Font License)
FONTS="$ROOT/app/src/main/res/font"
mkdir -p "$FONTS"
[ -f "$FONTS/fraunces.ttf" ] || fetch "https://github.com/google/fonts/raw/main/ofl/fraunces/Fraunces%5BSOFT,WONK,opsz,wght%5D.ttf" "$FONTS/fraunces.ttf"
[ -f "$FONTS/nunito.ttf" ] || fetch "https://github.com/google/fonts/raw/main/ofl/nunito/Nunito%5Bwght%5D.ttf" "$FONTS/nunito.ttf"

# 5. Project configuration
echo "sdk.dir=$ANDROID_HOME" > "$ROOT/local.properties"
cat > "$ROOT/tools/android-env.sh" <<ENV
# Load with 'source tools/android-env.sh'
export JAVA_HOME="$TC/jdk"
export ANDROID_HOME="$ANDROID_HOME"
export PATH="\$JAVA_HOME/bin:\$ANDROID_HOME/platform-tools:\$PATH"
ENV
if [ ! -x "$ROOT/gradlew" ]; then
  echo "== Gradle wrapper"
  (cd "$ROOT" && "$TC/gradle/bin/gradle" wrapper --gradle-version "$GRADLE_VERSION" --distribution-type bin)
fi
echo
echo "Done. Build with: tools/build_apk.sh"
