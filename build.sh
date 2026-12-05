#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK_UNIX="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [ -z "$SDK_UNIX" ]; then
    echo "Set ANDROID_SDK_ROOT (or ANDROID_HOME) to your Android SDK directory." >&2
    exit 1
fi
SDK_UNIX="$(cygpath -u "$SDK_UNIX")"
BUILD_TOOLS="$SDK_UNIX/build-tools/${ANDROID_BUILD_TOOLS_VERSION:-35.0.0}"
PLATFORM="$SDK_UNIX/platforms/android-${ANDROID_PLATFORM_VERSION:-35}/android.jar"
APP="$ROOT/app"
BUILD_ROOT="$(cygpath -u "${BUILD_ROOT:-$ROOT/build}")"
SIGN_MODE="${SIGN_MODE:-debug}"
case "$SIGN_MODE" in debug|unsigned) ;; *) echo "SIGN_MODE must be debug or unsigned" >&2; exit 1 ;; esac
OUTPUT="$BUILD_ROOT/ScheduledActions.apk"
if [ "$SIGN_MODE" = unsigned ]; then OUTPUT="$BUILD_ROOT/ScheduledActions-unsigned.apk"; fi
JAVA_HOME_RESOLVED="${JAVA_HOME:-$(javac -J-XshowSettings:properties -version 2>&1 |
    awk -F'= ' '/java.home =/{print $2; exit}' | tr -d '\r')}"
JAVA_HOME_RESOLVED="$(cygpath -u "$JAVA_HOME_RESOLVED")"
JAR="$JAVA_HOME_RESOLVED/bin/jar.exe"
KEYTOOL="$JAVA_HOME_RESOLVED/bin/keytool.exe"
JAVAC="$JAVA_HOME_RESOLVED/bin/javac.exe"

test -f "$PLATFORM" || { echo "Missing $PLATFORM" >&2; exit 1; }
test -x "$BUILD_TOOLS/aapt2.exe" || { echo "Missing aapt2" >&2; exit 1; }

mkdir -p "$BUILD_ROOT"
BUILD_DIR="$(mktemp -d "$BUILD_ROOT/build.XXXXXXXX")"
GEN="$BUILD_DIR/gen"
CLASSES="$BUILD_DIR/classes"
DEX="$BUILD_DIR/dex"
mkdir -p "$GEN" "$CLASSES" "$DEX"

"$BUILD_TOOLS/aapt2.exe" compile \
    --dir "$APP/res" \
    -o "$BUILD_DIR/resources.zip"

"$BUILD_TOOLS/aapt2.exe" link \
    -o "$BUILD_DIR/base.apk" \
    -I "$PLATFORM" \
    --manifest "$APP/AndroidManifest.xml" \
    --java "$GEN" \
    --min-sdk-version 26 \
    --target-sdk-version 35 \
    --version-code 1 \
    --version-name 1.0 \
    "$BUILD_DIR/resources.zip"

find "$APP/src" "$GEN" -name '*.java' -print |
    while IFS= read -r source; do printf '"%s"\n' "$(cygpath -m "$source")"; done > "$BUILD_DIR/sources.txt"
"$JAVAC" \
    -source 8 \
    -target 8 \
    -encoding UTF-8 \
    -bootclasspath "$PLATFORM" \
    -d "$CLASSES" \
    @"$BUILD_DIR/sources.txt"

(cd "$CLASSES" && "$JAR" cf "$BUILD_DIR/classes.jar" .)
"$BUILD_TOOLS/d8.bat" \
    --release \
    --lib "$PLATFORM" \
    --min-api 26 \
    --output "$DEX" \
    "$BUILD_DIR/classes.jar"

cp "$BUILD_DIR/base.apk" "$BUILD_DIR/unsigned.apk"
"$JAR" ufM "$BUILD_DIR/unsigned.apk" -C "$DEX" classes.dex
"$BUILD_TOOLS/zipalign.exe" -f 4 \
    "$BUILD_DIR/unsigned.apk" "$BUILD_DIR/aligned.apk"

if [ "$SIGN_MODE" = unsigned ]; then
    cp "$BUILD_DIR/aligned.apk" "$OUTPUT"
    printf '\nUnsigned APK: %s\n' "$(cygpath -w "$OUTPUT")"
    exit 0
fi

KEYSTORE="$(cygpath -u "${DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}")"
if [ ! -f "$KEYSTORE" ]; then
    mkdir -p "$(dirname "$KEYSTORE")"
    "$KEYTOOL" -genkeypair \
        -keystore "$KEYSTORE" \
        -storepass android \
        -alias androiddebugkey \
        -keypass android \
        -dname "CN=Android Debug,O=Android,C=US" \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000
fi

"$BUILD_TOOLS/apksigner.bat" sign \
    --ks "$(cygpath -w "$KEYSTORE")" \
    --ks-key-alias androiddebugkey \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "$BUILD_DIR/ScheduledActions.apk" \
    "$BUILD_DIR/aligned.apk"

"$BUILD_TOOLS/apksigner.bat" verify \
    --verbose \
    "$BUILD_DIR/ScheduledActions.apk"

cp "$BUILD_DIR/ScheduledActions.apk" "$OUTPUT"
printf '\nAPK: %s\n' "$(cygpath -w "$OUTPUT")"
printf 'SHA-256: '
sha256sum "$OUTPUT" | awk '{print $1}'
