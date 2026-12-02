#!/bin/bash
set -e
ROOT=/workspace/dyselect
LIB=$ROOT/libs
OUT=$ROOT/out
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex"

echo "[1/5] javac"
find "$ROOT/src" -name '*.java' > "$OUT/srcs.txt"
javac --release 11 -nowarn -encoding UTF-8 \
  -cp "$LIB/android.jar:$LIB/api-82.jar" \
  -d "$OUT/classes" @"$OUT/srcs.txt"

echo "[2/5] d8"
java -cp "$LIB/r8.jar" com.android.tools.r8.D8 \
  --min-api 26 --lib "$LIB/android.jar" --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

echo "[3/5] aapt package"
aapt package -f -M "$ROOT/AndroidManifest.xml" -I "$LIB/android.jar" \
  -A "$ROOT/assets" -F "$OUT/base.apk"

echo "[4/5] merge dex + zipalign"
cd "$OUT/dex" && zip -q "$OUT/base.apk" classes.dex && cd "$ROOT"
zipalign -f 4 "$OUT/base.apk" "$OUT/aligned.apk"

echo "[5/5] sign"
if [ ! -f "$ROOT/ks.jks" ]; then
  keytool -genkeypair -keystore "$ROOT/ks.jks" -alias dy -keyalg RSA \
    -keysize 2048 -validity 10000 -storepass dyselect -keypass dyselect \
    -dname "CN=DySelect, O=Eta, C=CN" >/dev/null 2>&1
fi
apksigner sign --ks "$ROOT/ks.jks" --ks-pass pass:dyselect \
  --key-pass pass:dyselect --out "$ROOT/DySelect.apk" "$OUT/aligned.apk"
apksigner verify --print-certs "$ROOT/DySelect.apk" | head -4

ls -l "$ROOT/DySelect.apk"
echo "BUILD OK"
