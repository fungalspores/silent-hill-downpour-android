# ReXGlue SDK — Host-сборка на Alpine Linux ARM64 (musl, PRoot)

Дата: 2026-12-19. Цель: хост-бинарь rexglue (XEX→C++ кодген) для порта Silent Hill: Downpour.

## Пути
- Bonfire: /root/shd/bonfire (dfdx047/Bonfire @ 769152a)
- ReXGlue SDK: /root/shd/rexglue-sdk (= симлинк bonfire/external/rexglue-sdk), @ 465f9ef502f96c3652b85daa223608920faf451a
- libadrenotools: /root/shd/adrenotools @ 8fae8ce254dfc1344527e05501e43f37dea2df80 (linkernsbypass @ aa39758)
- Бинарь: /root/shd/rexglue-sdk/out/linux-arm64/Release/rexglue
- Сборочное дерево: /root/shd/rexglue-sdk/out/build/linux-arm64 (Ninja Multi-Config)

tools/versions.env: SDK_REPO/SDK_COMMIT совпали. Скрипт apply-sdk-patches.sh ждёт SDK
в bonfire/external/rexglue-sdk — сделан симлинк.

## Сабмодули (19): все на пиннед-коммитах
Особый случай thirdparty/vulkan-headers: gitlink e3b1eec0817… = тег vulkan-sdk-1.4.357.0
(VK_HEADER_VERSION 357). git submodule update падает ("not our ref"). Лечение:
  cd thirdparty/vulkan-headers
  git fetch --depth=1 origin refs/tags/vulkan-sdk-1.4.357.0
  git checkout e3b1eec08173d6b825cd3ac88c885a63b621504a

## Патчи Bonfire
- Чисто: 0000–0196 (196 шт.), стамп .swordman-patches.
- 0197 — применён ВРУЧНУЮ (дерево уже содержало ~93% его контента из серии Dragon Burst,
  вошедшей в SDK-форк; GNU patch ложно детектирует "already applied"):
  1. dbz3_gpuprof.h: вручную добавлены члены, НЕ объявленные ни в одном патче серии
     (без них серия не компилируется): Pending::pass_dims (std::vector<uint32_t>);
     State::cur_pass_dims; State::win_tight_passes/win_tight_orig_px/win_tight_new_px (=0).
  2. deferred_command_buffer.h: 5 отсутствующих ханков (tight_candidate в сигнатурах
     CmdVkBeginRenderPass/CmdVkBeginRendering; bool tight_candidate; в Args-структурах).
  3. deferred_command_buffer.cpp: patch --forward взял ханки 1,3,4,5,7; ханк 2 вручную
     (prof.cur_pass_dims.clear() в Reset()); ханки 6/8 уже были (no-op).
  4. command_processor.cpp: 37 отсутствующих строк НЕ внесены (dbz3_gputime draw-pass dims,
     top_p-печать, CmdVkBeginRendering(..., true/false)) — контент восстанавливается из
     bonfire/patches/0197-*.patch (ханки к command_processor.cpp).
- 0198–0217: сухой прогон — чисто применились бы 0199, 0200, 0201, 0204 (simde-фикс,
  влияет на кодген), 0205, 0207, 0210, 0211, 0213, 0214, 0217. Конфликтуют (DS1/DS2-графика;
  для SHD не критична): 0198, 0202, 0203, 0206, 0208, 0209, 0212, 0215, 0216.

## Изменения исходников под musl/Alpine (дерево dirty поверх 465f9ef; git diff покажет всё)
1. src/core/filesystem_posix.cpp — ветка LFS:
   #if defined(__APPLE__) || (defined(__linux__) && !defined(__GLIBC__)) → off_t/fseeko/
   ftello/ftruncate вместо off64_t/fseeko64/… (musl не объявляет *64, off_t всегда 64-бит).
2. src/core/mapped_memory_posix.cpp — то же для stat/fstat/ftruncate (rex_stat64_t = struct stat).
3. src/core/memory_posix.cpp — то же для mmap/ftruncate; shm_open → syscall(__NR_memfd_create,
   name, 0) под musl (в PRoot /dev/shm недоступен); гард на shm_unlink; #include <sys/syscall.h>.
4. src/core/threading_posix.cpp — pthread_sigqueue нет в musl → ветка под
   (linux && !glibc) использует pthread_kill (обработчик игнорирует siginfo).
5. thirdparty/FFmpeg/libavutil/random_seed.c — #include <bsd/stdlib.h> под
   (linux && !glibc) для arc4random (libbsd).

## apk сверх базовых
libucontext-dev libbsd-dev libx11-dev libxrandr-dev libxinerama-dev libxcursor-dev
libxi-dev libxkbcommon-dev wayland-dev wayland-protocols mesa-dev pulseaudio-dev
alsa-lib-dev dbus-dev pipewire-dev, bash, patch.

## Конфигурация и сборка (хост)
cd /root/shd/rexglue-sdk
cmake --preset linux-arm64 \
  -DREXGLUE_ENABLE_TRACY=OFF -DREXGLUE_BUILD_TESTS=OFF \
  '-DCMAKE_EXE_LINKER_FLAGS=-Wl,--no-as-needed -lucontext -lbsd' \
  '-DCMAKE_SHARED_LINKER_FLAGS=-Wl,--no-as-needed -lucontext -lbsd'
ninja -C out/build/linux-arm64 -j7 rexglue:Release

## Результат
Бинарь /root/shd/rexglue-sdk/out/linux-arm64/Release/rexglue — ELF aarch64 PIE (musl),
842/842 целей. --help → usage (exit 0); --version → 0.10.0.0-dev.unknown.
Таргет rexglue НЕ собирает rexgpu-xenos (графический плагин) — для Android-сборки отдельно.
