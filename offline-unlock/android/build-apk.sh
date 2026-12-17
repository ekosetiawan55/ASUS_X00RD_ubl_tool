#!/bin/sh
# Build Offline Unlock APK manually with the Android SDK
# (javac + aapt2 + d8 + apksigner). No Gradle / network required.
set -eu

SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
if [ ! -x "$SDK/build-tools/35.0.0/d8" ] && [ -x "$HOME/Library/Android/sdk/build-tools/35.0.0/d8" ]; then
  SDK="$HOME/Library/Android/sdk"
fi
BUILD_TOOLS="$SDK/build-tools/35.0.0"
PLATFORM_JAR="$SDK/platforms/android-35/android.jar"
HERE=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
OUT="$HERE/build"
APK="$HERE/offline-unlock.apk"
KEYSTORE="${KEYSTORE_PATH:-$HOME/.offline-unlock/debug.keystore}"
if [ ! -f "$KEYSTORE" ] && [ -f "$HERE/debug.keystore" ]; then
  KEYSTORE="$HERE/debug.keystore"
fi

rm -rf "$OUT"
mkdir -p "$OUT/classes"

echo ">> javac"
find "$HERE/src" -name '*.java' > "$OUT/sources.txt"
javac -source 8 -target 8 -cp "$PLATFORM_JAR" \
    -d "$OUT/classes" @"$OUT/sources.txt"

echo ">> d8"
"$BUILD_TOOLS/d8" --lib "$PLATFORM_JAR" --output "$OUT" \
    $(find "$OUT/classes" -name '*.class')

echo ">> aapt2 compile + link"
"$BUILD_TOOLS/aapt2" compile --dir "$HERE/res" -o "$OUT/res.zip"
"$BUILD_TOOLS/aapt2" link \
    -o "$OUT/base.apk" \
    -I "$PLATFORM_JAR" \
    -R "$OUT/res.zip" \
    --auto-add-overlay \
    --manifest "$HERE/AndroidManifest.xml" \
    --min-sdk-version 23
(cd "$OUT" && zip -q base.apk classes.dex)
mv "$OUT/base.apk" "$OUT/unsigned.apk"

echo ">> sign"
if [ ! -f "$KEYSTORE" ]; then
  mkdir -p "$(dirname "$KEYSTORE")"
  keytool -genkeypair -keystore "$KEYSTORE" -alias androiddebugkey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android \
    -dname "CN=Offline Unlock Dev, O=Dev, L=ID, C=ID" 2>/dev/null
fi
"$BUILD_TOOLS/apksigner" sign \
    --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
    --out "$APK" "$OUT/unsigned.apk"

echo ">> verify"
"$BUILD_TOOLS/apksigner" verify --verbose "$APK"
"$BUILD_TOOLS/aapt" dump badging "$APK" | head -5
echo "Built: $APK"
