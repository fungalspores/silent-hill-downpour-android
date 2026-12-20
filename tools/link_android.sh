#!/bin/sh
# Линковка libdownpour.so + сборка /root/shd/out-android/ + BRK-патч + strip
set -e
CXX=/root/shd/android-standalone/bin/clang++
SDK=/root/shd/rexglue-sdk
LIBS=$SDK/out/linux-arm64
HOOKS=$SDK/out/build/android/adrenotools/src/hook
SYSROOT=/root/android-tools/ndk/sysroot
OUT=/root/shd/out-android
OBJ=/root/shd/android-game-obj

n=$(ls $OBJ/*.o | wc -l)
echo "objects: $n (expect 328)"
[ "$n" -ge 328 ] || { echo "мало объектов"; exit 1; }

mkdir -p $OUT
rm -f $OUT/*.so

echo "=== link libdownpour.so ==="
$CXX -shared -Wl,-soname,libdownpour.so -Wl,--no-undefined \
  $OBJ/*.o \
  -L$LIBS \
  -L$SYSROOT/usr/lib/aarch64-linux-android/30 \
  -L$SYSROOT/usr/lib/aarch64-linux-android \
  -lrexruntime -lrexgpu-xenos -lSDL3 -lc++_shared \
  -lc -lm -ldl -landroid -llog \
  -o $OUT/libdownpour.so

cp $LIBS/librexruntime.so $LIBS/librexgpu-xenos.so $LIBS/libSDL3.so $OUT/
cp $HOOKS/libmain_hook.so $HOOKS/libfile_redirect_hook.so $HOOKS/libgsl_alloc_hook.so $HOOKS/libhook_impl.so $OUT/
cp $SYSROOT/usr/lib/aarch64-linux-android/libc++_shared.so $OUT/

echo "=== BRK patch ==="
python3 /root/shd/brk_patch.py $OUT/*.so

echo "=== strip ==="
for f in $OUT/*.so; do llvm-strip --strip-all "$f"; done

echo "=== верификация ==="
for f in $OUT/*.so; do
  printf '%-28s %8s  ' "$(basename $f)" "$(du -h $f | cut -f1)"
  file "$f" | rg -o "for Android 30|ARM aarch64" | head -1 | tr -d '\n'
  echo
done
echo "--- NEEDED libdownpour.so ---"
llvm-readelf -d $OUT/libdownpour.so | rg NEEDED
echo "--- adrenotools в rexruntime ---"
strings $OUT/librexruntime.so | rg -c "adrenotools_open_libvulkan" || echo "НЕТ!"
echo "=== ГОТОВО: $OUT ==="
