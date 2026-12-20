#!/bin/sh
# Сборка APK Silent Hill: Downpour (Alpine aarch64, PRoot)
# Использование: sh /root/shd/build_apk.sh [имя-выхода.apk]
set -e

SRC=/root/shd/launcher-src
OUT=/root/shd/apk-build
AAPT2=/root/android-tools/bin/aapt2
ZIPALIGN=/root/android-tools/bin/zipalign
PLATFORM=/root/android-tools/platforms/android-35/android.jar
D8=/root/android-tools/build-tools/34/lib/d8.jar
APKSIGNER=/root/android-tools/build-tools/34/lib/apksigner.jar
KEY=/root/downpour-key.keystore
NATIVE=/root/shd/out-android

OUTAPK="${1:-/root/shd/downpour.apk}"

[ -d "$NATIVE" ] || { echo "ERROR: нет $NATIVE (нативные библиотеки не собраны)"; exit 1; }

rm -rf "$OUT"
mkdir -p "$OUT/obj" "$OUT/gen"

echo "=== 1. resources (aapt2 через qemu) ==="
"$AAPT2" compile --dir "$SRC/res" -o "$OUT/res.zip"
"$AAPT2" link \
    -o "$OUT/base.apk" \
    --manifest "$SRC/AndroidManifest.xml" \
    -I "$PLATFORM" \
    -A "$SRC/assets" \
    --java "$OUT/gen" \
    --min-sdk-version 30 --target-sdk-version 35 \
    --version-code 16 --version-name 0.2.9 \
    --auto-add-overlay "$OUT/res.zip"

echo "=== 2. javac ==="
javac -source 17 -target 17 \
    -classpath "$PLATFORM" \
    -d "$OUT/obj" \
    $(find "$SRC/com" "$SRC/org" "$OUT/gen" -name "*.java")

echo "=== 3. d8 → classes.dex ==="
java -cp "$D8" com.android.tools.r8.D8 --release \
    --lib "$PLATFORM" \
    --min-api 30 \
    --output "$OUT" \
    $(find "$OUT/obj" -name "*.class")

echo "=== 4. нативные библиотеки ==="
mkdir -p "$OUT/lib/arm64-v8a"
for f in libSDL3.so librexruntime.so librexgpu-xenos.so libdownpour.so \
         libmain_hook.so libfile_redirect_hook.so libgsl_alloc_hook.so libhook_impl.so \
         libc++_shared.so; do
    [ -f "$NATIVE/$f" ] || { echo "ERROR: нет $NATIVE/$f"; ls "$NATIVE"; exit 1; }
    cp "$NATIVE/$f" "$OUT/lib/arm64-v8a/"
done

echo "=== 5. упаковка APK ==="
cd "$OUT"
cp base.apk app.apk
zip -q app.apk classes.dex
zip -q -0 app.apk lib/arm64-v8a/*.so

echo "=== 6. zipalign + подпись ==="
"$ZIPALIGN" -f 4 app.apk aligned.apk
java -jar "$APKSIGNER" sign \
    --ks "$KEY" --ks-pass pass:downpour123 \
    --ks-key-alias downpour --key-pass pass:downpour123 \
    --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
    --min-sdk-version 30 \
    --out "$OUTAPK" aligned.apk
java -jar "$APKSIGNER" verify --print-certs "$OUTAPK" | head -3

echo "=== ГОТОВО: $OUTAPK ==="
ls -la "$OUTAPK"
