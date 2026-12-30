#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TOOLS="$HOME/workspace/tools"
SDK="$TOOLS/android-sdk"
BT="$SDK/build-tools/35.0.0"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
export JAVA_HOME="$TOOLS/jdk"
export PATH="$JAVA_HOME/bin:$PATH"
WORK="$ROOT/manual/work"
rm -rf "$WORK"
mkdir -p "$WORK/classes" "$WORK/dex" "$WORK/res-compiled" "$WORK/gen"

"$BT/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$WORK/res-compiled/res.zip"
"$BT/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
  --java "$WORK/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 35 \
  --version-code 2 \
  --version-name 1.1 \
  -o "$WORK/base.apk" \
  "$WORK/res-compiled/res.zip"

find "$ROOT/app/src/main/java" -name '*.java' > "$WORK/sources.txt"
find "$WORK/gen" -name '*.java' >> "$WORK/sources.txt" || true
javac -source 17 -target 17 -encoding UTF-8 \
  -cp "$ANDROID_JAR" \
  -d "$WORK/classes" @"$WORK/sources.txt"

(cd "$WORK/classes" && zip -q -r "$WORK/app-classes.jar" .)
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$WORK/dex" "$WORK/app-classes.jar"

cp "$WORK/base.apk" "$WORK/unsigned.apk"
cd "$WORK/dex" && zip -q "$WORK/unsigned.apk" classes*.dex

"$BT/zipalign" -f -p 4 "$WORK/unsigned.apk" "$WORK/aligned.apk"
if [ ! -f "$ROOT/manual/debug.keystore" ]; then
  keytool -genkeypair -v -keystore "$ROOT/manual/debug.keystore" \
    -storepass android -keypass android -alias androiddebugkey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
mkdir -p "$ROOT/dist"
"$BT/apksigner" sign --ks "$ROOT/manual/debug.keystore" \
  --ks-pass pass:android --key-pass pass:android \
  --out "$ROOT/dist/github-reader.apk" "$WORK/aligned.apk"
"$BT/apksigner" verify --verbose "$ROOT/dist/github-reader.apk" > "$WORK/verify.txt"
head -5 "$WORK/verify.txt"
"$BT/aapt2" dump badging "$ROOT/dist/github-reader.apk" > "$WORK/badging.txt"
head -8 "$WORK/badging.txt"
ls -lh "$ROOT/dist/github-reader.apk"
echo BUILD_OK
