# Silent Hill: Downpour — Android (ReXGlue)

<a href="https://github.com/fungalspores/silent-hill-downpour-android/releases/latest"><img src="https://raw.githubusercontent.com/NeoApplications/Neo-Backup/034b226cea5c1b30eb4f6a6f313e4dadcbb0ece4/badge_github.png" alt="Get it on GitHub" height="70"></a>
<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.fspores.downpour%22%2C%22url%22%3A%22https%3A//github.com/fungalspores/silent-hill-downpour-android%22%2C%22author%22%3A%22fungalspores%22%2C%22name%22%3A%22Silent%20Hill%3A%20Downpour%22%7D"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/b1c8ac6f2ab08497189721a788a5763e28ff64cd/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="70"></a>
<a href="https://recompa.app/"><img src="https://recompa.app/badge-en.svg" alt="Available on Recompa" height="70"></a>

[![GitHub release](https://img.shields.io/github/v/release/fungalspores/silent-hill-downpour-android)](https://github.com/fungalspores/silent-hill-downpour-android/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)

**Telegram:** https://t.me/FSpores · **Поддержать / Donate:** https://web.tribute.tg/d/Wtb

Нативный статический рекомпилер-порт **Silent Hill: Downpour** (Xbox 360) для Android на базе
[ReXGlue SDK](https://github.com/rexglue/rexglue-sdk): игра переводится в C++ и выполняется
как обычное Android-приложение с Vulkan-рендерингом. Эмулятора нет — только рантайм.

**Нужен свой дамп игры** (ISO Xbox 360). Никакие файли игры в APK и в этом репозитории не входят.

---

## English

Native static-recompilation port of **Silent Hill: Downpour** (Xbox 360) for Android built on the
ReXGlue SDK (Vulkan, Turnip drivers, dynamic resolution, achievements, EN/RU UI). You need your own
Xbox 360 ISO (or an already extracted game folder) — no game files are included. Install the APK from
[Releases](../../releases), open the launcher, tap **Import ISO** (or **Import game folder**), optionally
install a Turnip driver under **Vulkan drivers** (Adreno
8xx needs a Gen8 build, e.g. StevenMXZ Turnip Gen8 V41), then **PLAY**. Requirements: Android 11+,
ARM64, Vulkan 1.1+. Gamepad or keyboard required (no touch controls yet). Credits: [CREDITS.md](CREDITS.md).

---

## Возможности

| | |
|---|---|
| 🚀 Запуск | Импорт ISO прямо из лаунчера (XDVDFS/GDFX, 1329 файлов за секунды) или папки с уже распакованной игрой; непонятный файл опознаётся (GOD/UDF/архив/битый дамп) с подсказкой; игра хранится в данных приложения или на карте памяти («Место игры») |
| 🛠 Драйверы Vulkan | Системный / скачать Turnip (9 репозиториев сообщества) / импорт своего ZIP (ADPKG) или `.so`; автоматический TU_DEBUG под SoC; откат на системный при неудаче |
| 🎚 Графика | **Динамическое разрешение** (DRS): 3D рендерится на максимальном разрешении, которое держит целевой FPS (30/60), автоматически; present-effect (bilinear/CAS/SGSR); GPU Turbo; асинхронные шейдеры; TU_DEBUG |
| 📈 FPS-оверлей | Счётчик кадров и мс в углу экрана |
| 🏆 Ачивки | 41 ачивка из XDBF игры: иконки, очки, отметки о получении, встроенный тост при разблокировке |
| 🌐 Языки | English, Русский (новый язык — один `values-xx/strings.xml`) |
| 💬 Автор | Telegram-канал и донат — внизу главного экрана лаунчера |
| 🧩 Архитектура | Лаунчер и игра в разных процессах: вылет игры не закрывает лаунчер; файловые логи (`logs/`) |

## Установка

1. Скачайте APK из [Releases](../../releases) (или через Recompa) и установите. Чтобы получать
   обновления автоматически — нажмите бейдж **«Add to Obtainium / ObtainX»** вверху страницы
   (приложение добавится само; обновления придут из GitHub Releases).
2. Откройте лаунчер → **«⬇ Импорт ISO»** → выберите свой дамп `Silent Hill Downpour X360.iso`
   (SHA-1 `1925fbecc0b2334a9fd603c999c526e9fdfe6a3c`). Подождите распаковки (~4.5 ГБ; образ
   сначала копируется в данные приложения — нужно ~5 ГБ свободного места). Если игра у вас уже
   распакована (папка с `default.xex` и `SHGame`), нажмите **«⬇ Импорт папки с игрой»** и выберите
   эту папку — на уровень глубже тоже допустимо. Нужен именно redump-образ: «repack»/«extracted»-ISO
   без файловой системы XDVDFS (напр., распространённый «(E)» на 7.84 ГБ с нулями в начале) не читается.
3. **«🛠 Драйверы Vulkan»**: для Adreno выберите Turnip из списка (Adreno 8xx — Gen8 V41 /
   v27.0.0-R4; Adreno 6xx/7xx — v27.0.0-R4 или MrPurple; Retroid Pocket Duo / Adreno 722 —
   Turnip Duo v15.3 из репозитория chendo24) либо импортируйте свой ZIP. Списки в разделе
   свёрнуты — нажмите на заголовок, чтобы раскрыть. Без подходящего драйвера игра может
   падать при первом шейдере.
4. **«▶ ИГРАТЬ»**. Управление: геймпад (Bluetooth/USB) или клавиатура — тач-управления пока нет.

Если что-то не работает — **«📤 Отправить логи»** на главном экране упакует `launcher.log`, `shd_last.log`,
`stderr_copy.log`, `mesa.log` и `shd.toml` в zip в «Загрузках» и откроет «Поделиться» — приложите его к issue.

Требования: Android 11+ (API 30), ARM64, Vulkan 1.1+, ~5 ГБ свободного места.

## Известные ограничения

- Нет тач-управления (в планах).
- Первые сессии возможны короткие проседания — компиляция шейдеров; кэш пайплайнов
  сохраняется и накапливается между запусками.
- В некоторых сценах возможны графические дефекты, присущие рантайму ReXGlue.
- Текст на загрузочных экранах (заставки с советами) местами выглядит слегка «плывущим» —
  это шрифт игры при масштабировании, на игру не влияет.
- Производительность: с фонариком и зажигалкой стабильные 30 FPS держатся на разрешении
  50–60%. Точные показатели зависят от мощности конкретного устройства (сцена со светом
  GPU-ограничена — per-primitive световые проходы движка). С версии 0.3.3 копирование результатов memexport
  в память игры выключено по умолчанию — на Turnip-драйверах оно давало заморозки по 0.5–8 с;
  галочка «Копировать результаты memexport в память игры» в «Графике» возвращает старое
  поведение, если что-то читается устаревшим.

## Сборка из исходников

Подробности — в `sdk/HOST_BUILD_NOTES.md`, `sdk/RENDER_DOWNSCALE_NOTES.md`, `docs/`, `tools/ANDROID_TOOLS.md`.

```
launcher/            Java-лаунчер: манифест, ресурсы (en/ru), assets/shd.toml и пакеты
  com/fspores.downpour        Activity-экраны (Launcher, Game, Driver, Graphics, Achievements)
  core/                       установка игры (GameData, GdfxExtractor), настройки, лог, TOML, Io
  drivers/                    DriverRepository: каталог, ZIP/so-установка, активация, GPU/Vulkan
  achievements/               XdbfAchievements: разбор ачивок и разблокировок
  ui/                         Ui: dp-отступы, insets системных баров (edge-to-edge), виджеты
  diag/                       BandDetector: яркость нижних строк по шагам разрешения (лог)
  tests/                      JVM-тесты чистой логики (sh tools/test.sh, без устройства и JUnit)
app/                 обвязка приложения (REX_DEFINE_APP, JNI счётчика кадров и процента DRS)
tools/               build.py (sdk/compile/one/link/apk/install/all), test.sh, brk_patch.py
sdk/patches/         полный патч SDK относительно rexglue-sdk@465f9ef (серия Bonfire + Android + SHD)
codegen/             манифест кодегена и overrides.toml (223 переопределения функций)
docs/                исследования: каталог Recompa X360, механизм драйверов Bonfire
recompa.json         описание порта для каталога Recompa
```

Кратко: клонировать `iExplosiveRage/rexglue-sdk@465f9ef` + сабмодули → применить
`sdk/patches/shd-android-sdk-vs-465f9ef.patch` → собрать хост-инструмент `rexglue` →
`rexglue -f --scan_data_function_pointers codegen codegen/shd_manifest.toml` (со своим `default.xex`) →
`python3 tools/build.py sdk` (rexruntime, rexgpu-xenos) → `python3 tools/build.py all` (объекты игры,
`libdownpour.so`, APK) → `python3 tools/build.py install` (через Shizuku). Все пути задаются
переменными окружения (`SHD_ROOT`, `ANDROID_TOOLS`, `SHD_SDK`, `SHD_KEYSTORE`, …), см. `tools/build.py`.
Тесты лаунчера: `sh tools/test.sh`. Нужны NDK r27b, build-tools 34, JDK 17. Сгенерированный код и
двоичные файлы игры не распространяются.

## Лицензия

GPL-3.0 (ланчер и патчи). ReXGlue SDK — BSD-3-Clause, SDL3 — zlib. Полный список благодарностей:
[CREDITS.md](CREDITS.md). Silent Hill: Downpour © Konami Digital Entertainment / Vatra Games.
