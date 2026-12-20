# Bonfire (dfdx047) — механизм кастомных Vulkan-драйверов и структура лаунчера

Эталон: **https://github.com/dfdx047/Bonfire** — нативные Android-порты Dark Souls 1 / Dark Souls II SotFS (Xbox 360, статическая рекомпиляция PPC→C++23) на **ReXGlue SDK** + Vulkan + SDL3. Проверенный коммит клона: `769152adc16df3f71832f6e07c8f254fd6d9bc5c` (HEAD main на момент анализа, версия v0.6.2 / versionCode 16).

---

## 1. TL;DR — как драйвер попадает в процесс игры

**Механизм = файлы в filesDir + env-переменные + libadrenotools (linkernsbypass) + патч SDK. Никакого adrenotools_set_mapping.**

1. Лаунчер (экран Drivers) скачивает/импортирует zip или `.so` → распаковывает в `<externalFilesDir>/drivers/<имя>/` (необязателен `meta.json`: `name`, `description`, `driverVersion`, `author`, `vendor`, `libraryName`, `minApi`).
2. «Активация» драйвера = копирование его каталога в `<externalFilesDir>/driver/` + маркер `.active_name` (+ убийство процесса `:game`, если жив). Плюс очистка shareable-кэша шейдеров `.xsh`/`.vk.xpso` (issue #8: конвейеры, записанные Turnip/PanVK, роняли `libGLES_mali.so` при возврате на системный драйвер).
3. Перед запуском игры `GameActivity` (процесс **`:game`**) в `onCreate` **до** `super.onCreate()`:
   - копирует `.so`-файлы из `<externalFilesDir>/driver/` в **`<filesDir>/driver/`** (внутреннее хранилище, chmod r+x);
   - выставляет env: **`REX_VULKAN_DRIVER_DIR=<filesDir>/driver/`** (с хвостовым слэшем!), **`REX_VULKAN_DRIVER_NAME=<lib>.so`** и **`REX_NATIVE_LIB_DIR=<nativeLibraryDir>`** (каталог JNI-библиотек APK — оттуда adrenotools берёт hook-библиотеки).
4. Патч SDK **`patches/0009-custom-vulkan-driver.patch`** учит `rex::ui::vulkan::VulkanInstance::Create` читать эти env и вместо `dlopen("libvulkan.so")` вызывать
   `adrenotools_open_libvulkan(RTLD_NOW, ADRENOTOOLS_DRIVER_CUSTOM, nullptr, hook_dir, driver_dir, driver_name, nullptr, nullptr)`,
   полученный handle «усыновляется» через `DynamicLibrary::Adopt()`. Если env нет / загрузка не удалась — системный Vulkan-лоадер как обычно.
5. `libadrenotools` (bylaws, пиннед-коммит `8fae8ce254dfc1344527e05301e43f37dea2df80`) через `lib/linkernsbypass` создаёт собственный linker-namespace (memfd), поэтому драйвер грузится из произвольного пути `filesDir`, минуя ограничения namespace класса приложения. В `hook_lib_dir` обязаны лежать собранные из `libadrenotools/src/hook` библиотеки `libhook_impl.so`, `libmain_hook.so`, `libfile_redirect_hook.so`, `libgsl_alloc_hook.so` (они же перечислены как CMake-таргеты в `app/build.gradle.kts`).

## 2. Env-переменные (полный список)

### 2.1 GameActivity (DS1/DS2, X360-рекомп) — ставятся `Os.setenv` в `onCreate`
| Переменная | Значение | Смысл |
|---|---|---|
| `REX_APP_DIR` | `getExternalFilesDir(null)` | корень данных приложения (toml, логи, cvars.txt, games/) |
| `REX_NATIVE_LIB_DIR` | `getApplicationInfo().nativeLibraryDir` | JNI-каталог APK: hook-библиотеки для adrenotools (`hook_dir`) |
| `REX_ASYNC_SHADER_COMPILATION` | `true` | асинхронная компиляция шейдеров в рантайме |
| `SDL_POLL_SENTINEL` | `0` | тюнинг SDL3 |
| `DBZ3_COLLECT_UNREGISTERED` | `1` (только debug-сборка) | автосбор недостающих indirect-функций |
| `SOULS_ISO_FD` | номер fd | прямое монтирование ISO (XDVDFS) без копирования на диск |
| `SOULS_BUILTIN_PTBR_DIR` | путь | распакованный встроенный PT-BR (только DS1) |
| `REX_VULKAN_DRIVER_DIR` | `<filesDir>/driver/` (+слэш) | каталог кастомного драйвера для adrenotools |
| `REX_VULKAN_DRIVER_NAME` | `<файл>.so` | имя основной библиотеки драйвера |
| `TU_DEBUG` | авто по SoC (напр. `push_consts_per_stage` для a6xx, `sysmem` для ряда a7xx/a8xx) | флаги Mesa Turnip (`TurnipSupport.applyAutoEnv`) |
| `REX_DBZ3_VK_MAX_STORAGE_BUFFER_RANGE_MB` | `512` (только GPU a6xx) | квirk лимита storage-буферов |
| `FD_DEV_FEATURES` | `enable_tp_ubwc_flag_hint=1` (Samsung/Xiaomi) | UBWC-фикс Freedreno |
| `REX_LOG_FILE` | `<appDir>/logs/<id>_last.log` | файл лога рантайма |

Плюс **`cvars.txt`** (ручной файл в `appDir`): строка `env:ИМЯ=значение` → `setenv(ИМЯ)`, иначе `имя=значение` → `setenv("REX_" + ИМЯ.uppercase())`. Конфиг игры передаётся не через env, а аргументом `--config=<appDir>/<ds1|ds2>.toml` (`getArguments()`).

### 2.2 PcGameActivity (DS1 PC, DFDRecomp+DXVK, процесс `:game`)
`REX_APP_DIR`, `REX_NATIVE_LIB_DIR`, `REX_VULKAN_DRIVER_DIR`, `REX_VULKAN_DRIVER_NAME` (та же схема установки драйвера, дословно см. §4.3), плюс: `DFD_GAME_DIR`, `DFD_LOG_FILE`, `DXVK_STATE_CACHE_PATH`, `DXVK_CONFIG_FILE`, `DS1_PC_WIDTH`, `DS1_PC_HEIGHT`, `DS1_PC_FPS_CAP`, `DS1_PC_UNLOCK_FPS` (0/1), `DXVK_FI` (frame interpolation), `MGR_DXVK_FP16` (0/1), `DS1_PC_DEBUG`, `DS1_PC_VSYNC`, `DS1_PC_PTBR`, `DS1_PC_PTBR_DIR` + произвольные `k=v` из настроек.

### 2.3 Ds3Runtime (DS3 PS4, отдельный рантайм Bloodborne-Android, процесс `:ds3`)
`PATH=/system/bin`, `HOME`, `LANG=C.UTF-8`, `TMPDIR`, `FXD_FILES`, `BB_ANDROID_INPUT=1`, `BB_PROBE_BIN`, `BB_PREPARE_BIN`, `BB_LIB_DIR`, `BB_AOT`, `BB_GAME_DIR`, `BB_APP0_DIR`, `BB_SAVEDATA_DIR`, `BB_SCREEN_W/H`, `BB_GPU_DRIVER` (id: `turnip-gen8-v39-patched` / `turnip-v27-r3` / `system`), `BB_GPU_DRIVER_WHY`, `DS3_HUD_FILE`, `BB_GAME_KIND=ds3`. Драйвер DS3 — Turnip, вшитый в APK (`assets/ds3/drivers/Turnip_Gen8_V39_Patched.zip`, `Turnip_v27.0.0-R3.zip`), ставится по классу GPU; на Mali поверх системного драйвера включается Vulkan-слой `libVkLayer_bonfire_mali.so`.

## 3. ReXGlue SDK: точный URL и коммит

`tools/versions.env` (дословно):
```bash
# SDK: mesmo fork ReXGlue v0.10.0 com a serie de 193 patches Android (Dragon Fury / Dragon Burst / Zandatsu).
SDK_REPO=https://github.com/iExplosiveRage/rexglue-sdk.git
SDK_COMMIT=465f9ef502f96c3652b85daa223608920faf451a
```

- **Репозиторий: `https://github.com/iExplosiveRage/rexglue-sdk.git`** (форк апстрима `rexglue/rexglue-sdk`, «Xbox 360 Recompilation Runtime and Toolkit»; сам апстрим — `https://github.com/rexglue/rexglue-sdk`, ветка main).
- **Коммит: `465f9ef502f96c3652b85daa223608920faf451a`** (проверен через GitHub API; дата коммита 2026-10-12, «online: saving the online identity no longer crashes on non-ASCII paths»). В самом SDK на этом коммите **нет** Android-кода/adrenotools — весь Android приносится патчами из `patches/` репозитория Bonfire.
- **Версия SDK: 0.10.0** (`ds1_manifest.toml`: `sdk_version = "0.10.0"`; docs: «ReXGlue SDK v0.10.0 (`iExplosiveRage/rexglue-sdk`, commit 465f9ef502) + 198 patches Android»).
- Точная последовательность подготовки (эквивалент `tools/setup-sdk.sh`):
```bash
git clone --filter=blob:none https://github.com/iExplosiveRage/rexglue-sdk.git external/rexglue-sdk
git -C external/rexglue-sdk -c advice.detachedHead=false checkout 465f9ef502f96c3652b85daa223608920faf451a
# сабмодули, которые реально нужны билду:
for M in libmspack glslang FFmpeg tomlplusplus simde xxHash spdlog fmt utfcpp \
         vulkan-headers vulkan-memory-allocator imgui spirv-tools spirv-headers \
         cli11 o1heap sdl3 inja vulkan-loader; do
  git -C external/rexglue-sdk submodule update --init --recursive "thirdparty/$M"
done
bash tools/apply-sdk-patches.sh   # applies patches/[0-9][0-9][0-9][0-9]-*.patch по порядку, идемпотентно (стамп .swordman-patches)
bash tools/codegen.sh             # rexglue codegen по своим default.xex / Default.xex
./gradlew assembleDebug -Pds.buildDs2=true
```
`apply-sdk-patches.sh` применяет `patch -p1 --forward` в порядке имён; правило проекта — никогда не править опубликованный патч, фикс идёт новым патчем с большим номером. Серия 0000–0098 — «Dragon Burst» (переработанные «Dragon Fury»), с 0100 — MGR/SwordMan, с ~0200 — Bonfire.

## 4. Дословный код загрузки драйвера

### 4.1 Java: `GameActivity.onCreate` (env + запуск) — `app/src/main/java/com/dfdx047/bonfire/game/GameActivity.java`
```java
setEnv("REX_APP_DIR", appDir.getAbsolutePath());
setEnv("REX_NATIVE_LIB_DIR", getApplicationInfo().nativeLibraryDir);
setEnv("REX_ASYNC_SHADER_COMPILATION", "true");
setEnv("SDL_POLL_SENTINEL", "0");
if (com.dfdx047.bonfire.BuildConfig.DEBUG) {
    setEnv("DBZ3_COLLECT_UNREGISTERED", "1");
}
int isoFd = IsoSource.openFd(this, mGame.getId());
if (isoFd >= 0) {
    setEnv("SOULS_ISO_FD", Integer.toString(isoFd));
}
...
installCustomVulkanDriver(appDir);
applyTurnipAutoEnv(appDir);
applyCvarOverrides(new File(appDir, "cvars.txt"));
prepareLogFile(appDir);
...
super.onCreate(savedInstanceState);
```
Override-методы SDLActivity:
```java
@Override
protected String[] getLibraries() {
    return new String[] {"SDL3", "rexruntime", "rexgpu-xenos", "game_" + mGame.getId()};
}

@Override
protected String getMainSharedObject() {
    return getApplicationInfo().nativeLibraryDir + "/libgame_" + mGame.getId() + ".so";
}

@Override
protected String[] getArguments() {
    File toml = new File(appDir, mGame.getTomlName());
    return new String[] {"--config=" + toml.getAbsolutePath()};
}
```
Процесс убивается в `onDestroy` (нативный глобальный статус SDL/ReXGlue/adrenotools не переживает переиспользование):
```java
android.os.Process.killProcess(android.os.Process.myPid());
```
Манифест: `<activity android:name=".game.GameActivity" android:process=":game" .../>` (singleInstance, sensorLandscape), `PcGameActivity` — тоже `:game`, DS3 — `:ds3`; `uses-feature android.hardware.vulkan.level 1 required`.

### 4.2 Java: метод применения драйвера перед запуском (`installCustomVulkanDriver`) — дословно
```java
private void installCustomVulkanDriver(File appDir) {
    unsetEnv("REX_VULKAN_DRIVER_DIR");
    unsetEnv("REX_VULKAN_DRIVER_NAME");
    unsetEnv("TU_DEBUG");
    unsetEnv("FD_DEV_FEATURES");

    File internalDir = new File(getFilesDir(), "driver");
    File activeDir = new File(appDir, "driver");
    File failMarker = new File(activeDir, ".failed");
    if (failMarker.isFile()) {
        failMarker.delete();
    }
    com.dfdx047.bonfire.drivers.InstalledDriver active = DriverRepository.INSTANCE.activeDriverInfo();
    File[] candidates = activeDir.listFiles((dir, name) -> !name.startsWith(".") && name.endsWith(".so"));
    if (candidates == null || candidates.length == 0 || active == null) {
        deleteRecursively(internalDir);
        return;
    }
    String incompat = DriverRepository.INSTANCE.validateCompatibility(active);
    if (incompat != null) {
        Log.e(TAG, "Driver alternativo incompativel: " + incompat + " -> usando driver do sistema");
        Files.write(failMarker.toPath(), incompat.getBytes(StandardCharsets.UTF_8));
        deleteRecursively(internalDir);
        return;
    }
    File mainLib = active.getLibrary();
    try {
        deleteRecursively(internalDir);
        internalDir.mkdirs();
        for (File so : candidates) {
            File dst = new File(internalDir, so.getName());
            Files.copy(so.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
            dst.setReadable(true, false);
            dst.setExecutable(true, false);
        }
        setEnv("REX_VULKAN_DRIVER_DIR", internalDir.getAbsolutePath() + "/");
        setEnv("REX_VULKAN_DRIVER_NAME", mainLib.getName());
        Log.i(TAG, "Driver Vulkan alternativo: " + mainLib.getName() + " (" + active.getKind() + ")");
    } catch (IOException e) {
        Log.e(TAG, "Erro ao preparar driver alternativo", e);
        deleteRecursively(internalDir);
    }
}
```
(В `PcGameActivity` тот же алгоритм, только `Os.setenv("REX_VULKAN_DRIVER_DIR", internalDriverDir.absolutePath + "/", true)` / `Os.setenv("REX_VULKAN_DRIVER_NAME", mainLib.name, true)`.)

### 4.3 Kotlin: активация/откат драйвера — `drivers/DriverRepository.kt`
```kotlin
fun activate(driver: InstalledDriver, context: Context? = null) {
    validateCompatibility(driver)?.let { error(it) }
    killGameProcess(context)                     // Process.killProcess(pid) процесса "<pkg>:game"
    val dst = AppPaths.activeDriverDir           // <appDir>/driver
    val tmp = File(dst.parentFile, "driver.staging")
    tmp.deleteRecursively(); tmp.mkdirs()
    driver.dir.copyRecursively(tmp, overwrite = true)
    File(tmp, ".active_name").writeText(driver.dir.name)
    File(tmp, ".failed").delete()
    dst.deleteRecursively()
    if (!tmp.renameTo(dst)) { dst.mkdirs(); tmp.copyRecursively(dst, overwrite = true); tmp.deleteRecursively() }
    clearShareableShaderCaches()
}

fun useSystem(context: Context? = null) {
    killGameProcess(context)
    AppPaths.activeDriverDir.deleteRecursively()
    // Limpa tambem a copia interna usada pelo hook_impl/libadrenotools para evitar driver residual.
    File(AppPaths.internalDir, "driver").deleteRecursively()
    ...
}
```
Пути: `driversDir = <appDir>/drivers`, `activeDriverDir = <appDir>/driver`, рабочая копия для процесса — `<filesDir>/driver`. Источники скачивания (GitHub Releases, фильтр ассетов `.zip`/`.adpkg`/`.so`):
- Turnip: `MrPurple666/purple-turnip`, `StevenMXZ/freedreno_turnip-CI`, `K11MCH1/AdrenoToolsDrivers`, `bmdhacks/armsx2-turnip`
- RADV (Xclipse, minApi 34): `JimVulkan/radv-xclipse`, `Matheus-TestUser1/radv-xclipse`
- PanVK (Mali): `JimVulkan/mali-panvk`, `zenithblue-oss/panvk-kbase-android` (ассеты `*-adrenotools.zip`/`*.adpkg`)

Совместимость проверяется по GPU (EGL-проба `GL_RENDERER`, Build.SOC_*): Adreno↔Turnip/Qualcomm, Xclipse↔RADV, Mali↔PanVK; ELF проверяется на ARM64 (`e_machine=0xB7`). При несовместимости пишется маркер `.failed`, лаунчер при следующем старте вызывает `consumeFailedMarker()` и откатывается на системный драйвер.

### 4.4 SDK-патч `patches/0009-custom-vulkan-driver.patch` — полное содержание
```diff
diff --git a/include/rex/platform/dynlib.h b/include/rex/platform/dynlib.h
@@ class DynamicLibrary {
   void* GetRawSymbol(const char* name) const;
+  // DBZ3-Android: assume a posse de um handle ja aberto por outro meio (por
+  // exemplo, o driver Vulkan carregado pelo libadrenotools).
+  void Adopt(void* handle);
diff --git a/src/core/dynlib_posix.cpp b/src/core/dynlib_posix.cpp
@@ void DynamicLibrary::Close() { ... }
+void DynamicLibrary::Adopt(void* handle) {
+  Close();
+  handle_ = handle;
+}
diff --git a/src/ui/vulkan/vulkan_instance.cpp b/src/ui/vulkan/vulkan_instance.cpp
+#if REX_PLATFORM_ANDROID && defined(REX_HAS_ADRENOTOOLS)
+#include <dlfcn.h>
+#include <cstdlib>
+#include <adrenotools/driver.h>
+#endif
+
+#if REX_PLATFORM_ANDROID && defined(REX_HAS_ADRENOTOOLS)
+// DBZ3-Android: driver Vulkan alternativo (por exemplo Turnip/Mesa) carregado
+// com o libadrenotools. A app (MainActivity) copia o .so para a pasta interna e
+// define REX_VULKAN_DRIVER_DIR e REX_VULKAN_DRIVER_NAME; sem essas variaveis usa-se
+// o driver do sistema. Devolve nullptr se nao houver driver alternativo ou se
+// ele falhar a carregar (e entao tambem se usa o do sistema).
+static void* Dbz3OpenCustomVulkanDriver() {
+  const char* driver_dir = std::getenv("REX_VULKAN_DRIVER_DIR");
+  const char* driver_name = std::getenv("REX_VULKAN_DRIVER_NAME");
+  const char* hook_dir = std::getenv("REX_NATIVE_LIB_DIR");
+  if (!driver_dir || !*driver_dir || !driver_name || !*driver_name || !hook_dir || !*hook_dir) {
+    return nullptr;
+  }
+  std::string driver_dir_slash(driver_dir);
+  if (driver_dir_slash.back() != '/') { driver_dir_slash += '/'; }
+  std::string hook_dir_slash(hook_dir);
+  if (hook_dir_slash.back() != '/') { hook_dir_slash += '/'; }
+  void* handle = adrenotools_open_libvulkan(RTLD_NOW, ADRENOTOOLS_DRIVER_CUSTOM, nullptr,
+                                            hook_dir_slash.c_str(), driver_dir_slash.c_str(),
+                                            driver_name, nullptr, nullptr);
+  const char* error = handle ? nullptr : dlerror();
+  if (handle) {
+    REXLOG_INFO("Vulkan: a usar o driver alternativo {}{}", driver_dir_slash, driver_name);
+  } else {
+    REXLOG_ERROR("Vulkan: o driver alternativo {}{} falhou a carregar ({}); a usar o do sistema",
+                 driver_dir_slash, driver_name, error ? error : "sem detalhe");
+  }
+  return handle;
+}
+#endif
@@ std::unique_ptr<VulkanInstance> VulkanInstance::Create(const bool with_surface, ...) {
-  loader_loaded = vulkan_instance->loader_.Load(platform::lib_names::kVulkanLoader);
+#if REX_PLATFORM_ANDROID && defined(REX_HAS_ADRENOTOOLS)
+  if (void* custom_driver = Dbz3OpenCustomVulkanDriver()) {
+    vulkan_instance->loader_.Adopt(custom_driver);
+    loader_loaded = true;
+  }
+#endif
+  if (!loader_loaded) {
+    loader_loaded = vulkan_instance->loader_.Load(platform::lib_names::kVulkanLoader);
+  }
```
То есть: рантайм читает env `REX_VULKAN_DRIVER_DIR` + `REX_VULKAN_DRIVER_NAME` + `REX_NATIVE_LIB_DIR` (hook-каталог), dlopen-ит кастомный драйвер **через `adrenotools_open_libvulkan` c `ADRENOTOOLS_DRIVER_CUSTOM`** и подсовывает готовый handle вместо системного `libvulkan.so`. Итог: `vkGetInstanceProcAddr` и весь Vulkan идут из Turnip/RADV/PanVK; системный лоадер не трогается (нет перехвата `libvulkan.so` на диске, нет namespace-трюков со стороны приложения — всё внутри adrenotools/linkernsbypass).

### 4.5 Как libadrenotools попадает в сборку — `app/src/main/cpp/CMakeLists.txt`
```cmake
set(REXSDK_ROOT "${DS_ROOT}/external/rexglue-sdk")
set(ADRENO_ROOT "${DS_ROOT}/external/adrenotools")
...
add_subdirectory("${REXSDK_ROOT}" rexglue-sdk)

# libadrenotools (cache local em external/adrenotools)
if(EXISTS "${ADRENO_ROOT}/CMakeLists.txt")
    add_subdirectory("${ADRENO_ROOT}" adrenotools)
else()
    include(FetchContent)
    FetchContent_Declare(adrenotools
        GIT_REPOSITORY https://github.com/bylaws/libadrenotools.git
        GIT_TAG 8fae8ce254dfc1344527e05301e43f37dea2df80
        GIT_SUBMODULES_RECURSE TRUE
    )
    FetchContent_MakeAvailable(adrenotools)
endif()
target_link_libraries(rexui PRIVATE adrenotools)
target_compile_definitions(rexui PRIVATE REX_HAS_ADRENOTOOLS=1)
target_link_libraries(rexruntime PRIVATE adrenotools)
```
У adrenotools `8fae8ce…` в `src/hook/` лежат `hook_impl.cpp`, `main_hook.c`, `file_redirect_hook.c`, `gsl_alloc_hook.c` — их CMake-таргеты (`hook_impl`, `main_hook`, `file_redirect_hook`, `gsl_alloc_hook`) собираются в `.so` и попадают в `jniLibs` APK (перечислены в `app/build.gradle.kts` → `cmake.targets`). Именно их видит `adrenotools_open_libvulkan` в `hook_lib_dir` (= `REX_NATIVE_LIB_DIR`).

Сопутствующие патчи: **0155** `adrenotools_turbo` — cvar `REXCVAR adrenotools_turbo` вызывает `adrenotools_set_turbo(true/false)` (KGSL max clocks, с ре-ассертом каждые `adrenotools_turbo_reassert_seconds`=5 c; в пиннед-версии adrenotools `adrenotools_set_turbo` возвращает void — патч 0164); **0008** `vulkan-driver-pipeline-cache` — дисковый `VkPipelineCache` (`vulkan_driver_pipelines_*.bin`, ключован по драйверу, атомарная запись через temp+rename); **0076/0174** — кэш по драйверу и блокировка сохранения.

## 5. Структура лаунчера

- **Технологии**: Jetpack Compose (BOM 2025.09.00, Material 3), Kotlin 2.2.10, Java 17, AGP 8.13.0. Хост — `LauncherActivity` → `LauncherApp(vm)`; навигация — свои enum'ы (без navigation-библиотеки), полный gamepad-нав (D-Pad/L1/R1, `LauncherGamepad`).
- **Маршруты**: `LauncherRoute = { HOME, SETTINGS, ACHIEVEMENTS }`.
- **Вкладки настроек** (`SettingsTab`): `GAMES` (GamesScreen / Ds3GamesScreen), `GRAPHICS` (PerformanceScreen — разрешение, FPS, ZeroFG frame-gen, эффекты), `CONTROLS` (ControlsScreen + PadMapperActivity/ControlsEditorActivity), `DRIVERS` (DriversScreen), `MORE` (MoreScreen → System/Debug/About), `SYSTEM`, `DEBUG`, `ABOUT` (главные только первые пять). `ACHIEVEMENTS` — AchievementsScreen (XDBF-трофеи + Station-Z Cloud sync).
- **Файлы экранов**: `ui/screens/{BonfireScreen, GamesScreen, PerformanceScreen, ControlsScreen, DriversScreen, AchievementsScreen, MoreAndSystemScreens, Ds3Screens}.kt`; геймплейные оверлеи — `game/{GameOverlay, TouchControlsView, InGameSideMenu, AchievementToast, AutoPilot, AdpfController, NativeGameState}`; SDL-класс `org.libsdl.app.SDLActivity` компилируется из `external/rexglue-sdk/thirdparty/sdl3/android-project/app/src/main/java`.
- **DriversScreen**: показывает активный драйвер (`activeDriverName()`), список установленных (`listInstalled()`), релизы GitHub по источникам для данного GPU (`sourcesForDevice()`), авто-подсказку уровня Turnip для SoC (`TurnipSupport` — таблица SM8xxx→Adreno→STABLE/EXPERIMENTAL/UNSUPPORTED + рекомендуемые сборки и TU_DEBUG), импорт файла/zip, кнопку «системный драйвер», причину последнего отката (`consumeFailedMarker()`).
- **Процессы**: лаунчер — основной; игры — `:game` (X360 и PC), DS3 — `:ds3`. Смена драйвера убивает `:game` и требует перезапуска игры.

## 6. Другие открытые X360/ReXGlue Android-порты и их приёмы

| Проект | Подход к драйверам/лаунчеру | Отличия от Bonfire |
|---|---|---|
| **dfdx047/Dragon-Burst** (DBZ Burst Limit, Android, ReXGlue) | Прямой предок Bonfire: та же связка — системный драйвер или Turnip через libadrenotools, загрузка драйверов из репозиториев сообщества (Mr. Purple, StevenMXZ, K11MCH1), вкладка Drivers с уровнем поддержки по Snapdragon; серия патчей «Dragon Fury/Dragon Burst/Zandatsu» (0000–0098 в Bonfire — это они) | Bonfire расширил RADV/PanVK, .failed-откат, A/B cvars, ZeroFG |
| **dfdx047/DragonBlast** (Raging Blast 2) | Та же кодовая база/паттерны | — |
| **Dracula-Reborn/XMen-Origins-Wolverine-Android** (Renut-рендер) | Загрузчик в собственном слое порта: `platform/android_vulkan_loader.cpp` → `renutConfigureVulkanDriver(hooks, dir, lib, one_ui_fix, tu_debug)` из JNI; `adrenotools_open_libvulkan(RTLD_NOW\|RTLD_LOCAL, ADRENOTOOLS_DRIVER_CUSTOM, …)`; перехват `renut_vulkan_dlopen()` вместо dlopen volk; env `TU_DEBUG`, `FD_DEV_FEATURES=enable_tp_ubwc_flag_hint=1` (OneUI UBWC-фикс), `IR3_SHADER_DEBUG` | SDK не патчится — adrenotools в платформенном коде порта |
| **deivid22srk/hells-gate-recomp-android** (Dante's Inferno) | Стоковый rexglue-sdk v0.10.0 + 3 больших патча (`patches/sdk/rexglue-sdk-v0.10.0*.patch`); `MainActivity extends SDLActivity` | Нет менеджера кастомных драйверов — только системный Vulkan |
| **moralesrenzo31-dot/DantesInferno-Android**, **1nsec/Naruto-The-Broken-Bond-Android-Port**, **codepdbh/NFS-CARBON-360-ANDROID-RECOMP**, **BluetufieBugado/GenerationsRecomp-Android-RexGlue**, **Wonderland123-pts/ALMR-Liddell**, **EvilNathan/cod3-android**, **deivid22srk/naughtybear-restuff-android**, **KijenP/nier-gestalt-port** (PC+Android, ReXGlue/Renut), **EddyGameDev/bioshock1-native-recomp** (Win+Android), **Innersargento/reNut-Android** | Разной степени зрелости ReXGlue-порты; обычно «Vulkan/Turnip, ADPF, тач-контролы» в README | У большинства нет загрузки драйвера из GUI; Bonfire — самый инженерно развитый (RADV/PanVK, кэш конвейеров, turbo, откат) |
| **LittleBitUA/rexglue-sdk-dpour** | SDK-подход «софт-форк»: патчи живут в ветке форка (dpour-main), а не в patch-файлах | Иная стратегия поддержки SDK |
| **K11MCH1/AdrenoToolsDrivers** (5.2k★), `WinlatorTurnipDrivers`, `MaliBridge` | Источник драйверов, который Bonfire скачивает | Не порт, а репозиторий релизов драйверов |
| **phys-winner/pc_decomp_*** (TS2, BioShock, HoMM5, UT3, Prey…) | Своя цепочка статической рекомпиляции PC-бинарников под Android ARM64 (не ReXGlue) | Иная экосистема |
| **PotatoRecomp/B4S-Android** (PS4 Sengoku Basara) | Топик recompa, но не ReXGlue | — |

Топик **recompa** на GitHub: batinium/gta-sa-ps2-recompiled, gta-stories-recompiled, EyitoCODE/vita-native и др. Поиск «rexglue android» даёт ~37 репо (см. таблицу выше — основные).

## 7. Сборка Bonfire

- **Корень**: `settings.gradle.kts` → модули `:app`, `:stationz-cloud`. AGP `8.13.0`, Kotlin `2.2.10` (+compose plugin), Gradle JVM `-Xmx4g`.
- **app**: `compileSdk 36`, `minSdk 30`, `targetSdk 35`, `versionCode 16`, `versionName 0.6.2`, `ndkVersion "28.2.13676358"`, `abiFilters arm64-v8a`, CMake `3.31.6` (или локальный из local.properties), Java 17, C++23.
- **externalNativeBuild**: `-DANDROID_STL=c++_shared -DCMAKE_BUILD_TYPE=Release -DREXGLUE_ENABLE_TRACY=OFF -DREXGLUE_BUILD_TESTS=OFF -DDS_MARCH=<march>` (по умолчанию `armv8-a`, можно `armv8.2-a`); таргеты: `rexruntime, rexgpu-xenos, SDL3-shared, souls_meta, main_hook, file_redirect_hook, gsl_alloc_hook, hook_impl` (+`game_ds1`, `game_ds2`); игры линкуются `rex::runtime rex::gpu-xenos imgui::imgui android log`, `-ffp-contract=off -fno-strict-aliasing -Wl,-Bsymbolic-functions`, PCH на рекомп-файлах.
- **DS1 PC**: отдельный CMake (`pc/`) + DXVK 1.9.2b (`libdxvk_android.so`, Vulkan 1.1) и DXVK 2.7.1 (`libdxvk2_android.so`, Vulkan 1.3+maintenance5), strip через `llvm-strip`, кладутся в jniLibs задачей `stripDs1PcLibs`. **DS3**: `tools/ds3/package_runtime.sh` пакует bionic-рантайм Bloodborne (`libbbprobe/libbbprepare/libbbgpu/libbbcpu/libbbpresent/libpkgtool/libbbaot/libVkLayer_bonfire_mali` + assets).
- **Режим UI-only**: `-Pds.uiOnly=true` (без натива; в Release запрещён — `check(...)`).
- **Packaging**: `jniLibs.useLegacyPackaging = true`, `keepDebugSymbols += "**/libbbaot.so"`.
- **Подпись**: `keystore.properties` в корне (`storeFile/storePassword/keyAlias/keyPassword`) → `signingConfigs.release`; при его отсутствии Release подписывается debug-ключом. Minify+shrinkResources вкл. в Release (`proguard-android-optimize.txt`).
- **Гард packaging'а**: задача `verifyReleaseEngines` (finalizedBy assembleRelease) проверяет zip-entries APK на наличие всех движков (libgame_ds1/ds2, rexruntime, rexgpu-xenos, SDL3, souls_meta, ds1pc, оба DXVK, весь DS3-набор + assets `assets/ds3/drivers/Turnip_*.zip`).
- **CI**: файлов `.github/workflows` в репо НЕТ — релизы собираются вручную и выкладываются APK-ассетами (v0.6.2 = 175 MB, Android 11+, ARM64, один и тот же ключ подписи между версиями).
- **Кодген**: `tools/codegen.sh` вызывает `external/rexglue-sdk/out/linux-amd64/rexglue` (host-сборка SDK), валидирует SHA-1 XEX из `tools/versions.env` (DS1 50a6d16f…, DS2 a3e7f5f4…), вывод в `generated/ds1|ds2` (`sources.cmake` + PCH).

## 8. Ответы на ключевые вопросы (сжато)

- **Как .so попадает в процесс**: лаунчер кладёт выбранный драйвер в `<externalFilesDir>/driver/`, GameActivity перед `super.onCreate()` копирует `.so` в `<filesDir>/driver/` и ставит `REX_VULKAN_DRIVER_DIR` (путь со слэшем) + `REX_VULKAN_DRIVER_NAME` + `REX_NATIVE_LIB_DIR`; патченный `VulkanInstance::Create` в SDK вызывает `adrenotools_open_libvulkan(RTLD_NOW, ADRENOTOOLS_DRIVER_CUSTOM, nullptr, hook_dir, driver_dir, driver_name, nullptr, nullptr)` и «Adopt»-ит handle. Падение → системный `libvulkan.so`.
- **Linker namespace**: обеспечивает сам libadrenotools (linkernsbypass, memfd-namespace + hook-библиотеки `libhook_impl.so`/`libmain_hook.so`/`libfile_redirect_hook.so`/`libgsl_alloc_hook.so` из `nativeLibraryDir`). Приложение ничего само не мапит; `adrenotools_set_mapping` НЕ используется (есть только `adrenotools_set_turbo` через cvar `adrenotools_turbo`).
- **SDK**: `https://github.com/iExplosiveRage/rexglue-sdk.git` @ `465f9ef502f96c3652b85daa223608920faf451a` (форк rexglue/rexglue-sdk, v0.10.0), патчи Bonfire применяются `tools/apply-sdk-patches.sh`.
