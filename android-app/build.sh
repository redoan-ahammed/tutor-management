#!/usr/bin/env bash
# Direct APK build (aapt2 -> javac -> d8 -> zipalign -> apksigner).
# Fully native app; Gradle files kept for Android Studio use.
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd ~ && source workspace/clros-phone/build-env.sh >/dev/null
cd "$SCRIPT_DIR"

BT="$ANDROID_HOME/build-tools/36.1.0"
PLATFORM="$ANDROID_HOME/platforms/android-36/android.jar"
OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$PLATFORM" \
  --manifest app/src/main/AndroidManifest.xml \
  --java "$OUT/gen" \
  -A app/src/main/assets \
  --version-code 31 --version-name 3.1 \
  --min-sdk-version 24 --target-sdk-version 35 \
  "$OUT/res.zip"

find app/src/main/java "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 17 -target 17 \
  -classpath "$PLATFORM" -d "$OUT/classes" @"$OUT/sources.txt"

"$BT/d8" --lib "$PLATFORM" --min-api 24 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

cd "$OUT"
zip -q unsigned.apk -j dex/classes.dex
"$BT/zipalign" -f 4 unsigned.apk aligned.apk
"$BT/apksigner" sign \
  --ks "$KEYSTORE_PATH" \
  --ks-pass "env:STORE_PASSWORD" \
  --key-pass "env:KEY_PASSWORD" \
  --out tutor-management-v3.1.apk aligned.apk
"$BT/apksigner" verify --verbose tutor-management-v3.1.apk
"$BT/aapt2" dump badging tutor-management-v3.1.apk
ls -l tutor-management-v3.1.apk
