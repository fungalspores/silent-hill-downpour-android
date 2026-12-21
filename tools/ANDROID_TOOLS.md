# Android APK build tools — Alpine Linux aarch64 (PRoot)

Дата восстановления: 2026-12-19. Хост: Alpine Linux, aarch64, PRoot. Всё в `/root/android-tools/`.
Протестировано сквозной сборкой: нативная .so + Java + ресурсы → подписанный APK (`testapp/`).

## Раскладка

| Путь | Что это |
|---|---|
| `/root/android-tools/ndk/sysroot/` | NDK r27b sysroot (только он; x86-биндинги NDK не используются) |
| `/root/android-tools/ndk/lib/clang/lib/linux/libclang_rt.builtins-aarch64-android.a` | clang runtime builtins (из NDK r27b, clang 18) |
| `/root/android-tools/build-tools/34/` | Build-tools r34: aapt2, d8, apksigner, zipalign, aidl (x86_64-бинарники) |
| `/root/android-tools/x86_64-glibc/` | Debian bookworm glibc (libc6 2.36-9+deb12u14, libstdc++6 12.2.0-14+deb12u1, libgcc-s1 12.2.0-14+deb12u1) для qemu |
| `/root/android-tools/platforms/android-35/android.jar` | android.jar платформы 35 (rev 2, ext13) |
| `/root/android-tools/bin/aapt2` | wrapper: aapt2 через qemu |
| `/root/android-tools/bin/zipalign` | wrapper: zipalign через qemu |
| `/root/android-tools/testapp/` | тестовый проект + `build.sh` (полный рабочий пайплайн) |

## 1. Нативная компиляция (Alpine clang + NDK sysroot)

Alpine clang 19.1.4 (`apk add clang`), таргет Android через sysroot из NDK r27b:

```sh
clang --target=aarch64-linux-android30 \
  --sysroot=/root/android-tools/ndk/sysroot \
  -shared -fPIC -O2 \
  /root/android-tools/ndk/lib/clang/lib/linux/libclang_rt.builtins-aarch64-android.a \
  -Wl,-soname,libnative.so \
  -o libnative.so native.c -landroid -llog
```

- Заголовки: `/root/android-tools/ndk/sysroot/usr/include` (+ `usr/include/aarch64-linux-android`).
- Библиотеки API-30: `/root/android-tools/ndk/sysroot/usr/lib/aarch64-linux-android/30/` (libc.so, liblog.so, libm.so, libandroid.so, libc++.so, crtbegin_so.o, …). Есть и другие уровни API (21…35).
- В r27b рантайм лежит в `lib/clang/18/lib/linux/` (clang 18, имя файла с суффиксом `-aarch64-android`), НЕ в `aarch64-unknown-linux-android/`.
- Проверка результата: `file libnative.so` → `ELF 64-bit … ARM aarch64 … for Android 30, built by NDK r27b`.

## 2. aapt2 / zipalign (x86_64 через qemu)

```sh
apk add qemu-x86_64   # уже установлено
# вариант с wrapper-ом (рекомендуется):
/root/android-tools/bin/aapt2 version
/root/android-tools/bin/zipalign -f 4 in.apk out.apk
# вариант вручную:
QEMU_LD_PREFIX=/root/android-tools/x86_64-glibc qemu-x86_64 \
  /root/android-tools/build-tools/34/aapt2 version
```

- `aapt2` → `Android Asset Packaging Tool (aapt) 2.19-10229193` ✔
- glibc-префикс: `x86_64-glibc/lib64/ld-linux-x86-64.so.2` и `x86_64-glibc/{lib,usr/lib}/x86_64-linux-gnu/` (симлинки выровнены, libc/libstdc++/libgcc видны из обоих путей).
- Компиляция ресурсов: `aapt2 compile …`; линковка: `aapt2 link -I /root/android-tools/platforms/android-35/android.jar --manifest AndroidManifest.xml --java gen -o base.apk`.

## 3. d8 / apksigner (чистая Java, работают нативно)

```sh
# dex из .class:
java -cp /root/android-tools/build-tools/34/lib/d8.jar com.android.tools.r8.D8 \
  --release --min-api 30 --lib /root/android-tools/platforms/android-35/android.jar \
  --output out/ $(find classes -name '*.class')
# подпись:
java -jar /root/android-tools/build-tools/34/lib/apksigner.jar sign \
  --ks test.keystore --ks-pass pass:android --out app.apk aligned.apk
java -jar /root/android-tools/build-tools/34/lib/apksigner.jar verify --print-certs app.apk
```

- `d8 --version` → `D8 8.2.2-dev` ✔; `apksigner --version` → `0.9` ✔.

## 4. Java

`apk add openjdk17-jdk` (уже стоит): `java -version` → 17.0.18, `javac -version` → 17.0.18.
javac против android.jar: `javac -source 8 -target 8 -bootclasspath <android.jar> …`.

## 5. android.jar (platform 35)

`/root/android-tools/platforms/android-35/android.jar` — из `platform-35_r02.zip` (sha1 0bb560a90a7a2cbd0dd8348224d518b638fe7949, совпал). Проверка: `unzip -l` показывает `android/app/Activity.class` (42 519 байт).

## Полный рабочий пайплайн

См. `/root/android-tools/testapp/build.sh` (aapt2 link → javac → clang .so → d8 → zip → zipalign → apksigner). Результат сквозного теста: `/root/android-tools/testapp/out/testapp.apk` (подписан, verify OK, внутри classes.dex + lib/arm64-v8a/libnative.so).

## Примечания

- curl к dl.google.com по HTTP/2 ловит `error -505 Protocol error` — качать с `--http1.1`.
- Исходники-архивы (можно удалить при нехватке места, 788 МБ суммарно): `ndk-r27b.zip`, `build-tools_r34.zip`, `platform-35_r02.zip`, `debs/`.
- `apksigner`/`d8` — Java, qemu не нужен. `aapt`, `aidl`, `bcc_compat` — тоже x86_64, при необходимости запускать как aapt2 (через qemu + QEMU_LD_PREFIX).

## 5. Драйвер сборки — tools/build.py

Один скрипт вместо build_apk.sh / compile_android.sh / compile_one_android.sh / link_android.sh:
все пути — переменные окружения с разумными значениями по умолчанию, ничего не пришито к `/root`.

```
python3 tools/build.py sdk [targets]   # ninja в SDK (по умолчанию rexruntime rexgpu-xenos)
python3 tools/build.py compile [jobs]  # TU игры -> android-game-obj/*.o (догоняет только устаревшее)
python3 tools/build.py one SRC OBJ     # один TU с флагами игры
python3 tools/build.py link            # libdownpour.so + librex*.so + SDL + хуки -> out-android/ (BRK-патч, strip)
python3 tools/build.py apk [--out F]   # aapt2 -> javac -> d8 -> нативные библиотеки -> zip -> zipalign -> подпись
python3 tools/build.py install         # apk + pm install -r (Shizuku; APK идёт через Documents/Projects/shd)
python3 tools/build.py all             # compile, link, apk
```

Переменные: `SHD_ROOT` (корень дерева порта, по умолчанию `/root/shd`), `ANDROID_TOOLS`
(`/root/android-tools`), `SHD_SDK`, `SHD_GEN`, `SHD_OBJ`, `SHD_OUT`, `SHD_APK_BUILD`, `SHD_CXX`,
`SHD_SYSROOT`, `SHD_PLATFORM`, `SHD_KEYSTORE`, `SHD_KEY_ALIAS`, `SHD_KEY_PASS`, `SHD_MIN_SDK`,
`SHD_TARGET_SDK`, `SHD_DEVICE_DIR`. Версия берётся из `launcher/AndroidManifest.xml`.
`sh tools/test.sh` — JVM-тесты чистой логики лаунчера (GdfxExtractor на синтетическом ISO, TomlEditor, Io,
XdbfAchievements при `-Dshd.xdbf=…`, хелперы DriverRepository).
