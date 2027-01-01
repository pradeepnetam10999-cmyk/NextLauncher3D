#!/usr/bin/env bash
set -euo pipefail

# Offline builder using Android SDK build-tools (zero Maven downloads required)
ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="$ANDROID_HOME/build-tools/35.0.0"
PLATFORM="$ANDROID_HOME/platforms/android-35/android.jar"
ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
APP="$ROOT_DIR/app"
OUT="$ROOT_DIR/.build-tmp"

rm -rf "$OUT"
mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes" "$OUT/dex" "$APP/build/outputs/apk/debug"

sed 's/<manifest /<manifest package="com.nextlauncher3d" /' "$APP/src/main/AndroidManifest.xml" > "$OUT/AndroidManifest.xml"

"$BUILD_TOOLS/aapt2" compile --no-crunch --dir "$APP/src/main/res" -o "$OUT/res/compiled.zip"

"$BUILD_TOOLS/aapt2" link \
  -o "$OUT/unsigned.apk" \
  -I "$PLATFORM" \
  --manifest "$OUT/AndroidManifest.xml" \
  --java "$OUT/gen" \
  --min-sdk-version 24 \
  --target-sdk-version 35 \
  --version-code 13 \
  --version-name "13.0.0" \
  --auto-add-overlay \
  "$OUT/res/compiled.zip"

find "$OUT/gen" "$APP/src/main/java" -name "*.java" > "$OUT/sources.txt"
javac --release 11 -classpath "$PLATFORM" -d "$OUT/classes" @"$OUT/sources.txt"

find "$OUT/classes" -name "*.class" > "$OUT/classes.txt"
"$BUILD_TOOLS/d8" --lib "$PLATFORM" --output "$OUT/dex" --min-api 24 $(cat "$OUT/classes.txt")

cp "$OUT/unsigned.apk" "$OUT/unaligned.apk"
zip -j "$OUT/unaligned.apk" "$OUT/dex/classes.dex" >/dev/null
"$BUILD_TOOLS/zipalign" -f 4 "$OUT/unaligned.apk" "$OUT/aligned.apk"

KEYSTORE="$ROOT_DIR/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -alias androiddebugkey \
    -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi

APK_OUT="$APP/build/outputs/apk/debug/app-debug.apk"
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out "$APK_OUT" \
  "$OUT/aligned.apk"

rm -rf "$OUT"
echo "Built & signed: $APK_OUT"
"$BUILD_TOOLS/apksigner" verify "$APK_OUT" && echo "Signature verified (v2/v3)."
