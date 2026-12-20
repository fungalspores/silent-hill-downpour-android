# Credits / Благодарности

This port stands on the shoulders of the Xbox 360 recompilation community. Everything below was
used, studied or adapted — thank you all.

Этот порт стоит на плечах сообщества рекомпиляции Xbox 360. Ниже — все, чьи работы,
исследования или код помогли его сделать.

## Core / ядро

- **ReXGlue SDK** — Tom Clay (tctechstuff) and contributors, https://github.com/rexglue/rexglue-sdk —
  the PPC→C++ static recompiler and runtime (`librexruntime`, `librexgpu-xenos`). BSD-3-Clause.
  This port builds on the fork used by the Bonfire series: `iExplosiveRage/rexglue-sdk` @ `465f9ef`.
- **Xenia** — Ben Vanik and the Xenia project contributors, https://xenia.jp — the Xenos runtime
  heritage inside ReXGlue. BSD-3-Clause.
- **XenonRecomp / hedge-dev** — the static recompilation approach for Xbox 360 titles.
- **DownpourRecomp** — LittleBitUA, https://github.com/LittleBitUA/DownpourRecomp — the PC
  recompilation of Silent Hill: Downpour and analysis that showed the title was viable.
- **Silent Hill: Downpour Switch port** — fungalspores, https://github.com/fungalspores/silent-hill-downpour-switch —
  the `overrides.toml` analysis config (223 function overrides) used by the codegen, and the artwork.

## Android porting know-how / знания по Android-порту

- **Bonfire** (Dark Souls I / II for Android) — dfdx047, https://github.com/dfdx047/Bonfire — GPL-3.0.
  The reference for this port: the `:game` process architecture, custom Vulkan driver loading
  through libadrenotools (`REX_VULKAN_DRIVER_DIR`/`REX_VULKAN_DRIVER_NAME`/`REX_NATIVE_LIB_DIR`),
  the SDK patch series **0000–0217** (Dragon Fury / Dragon Burst / Zandatsu / SwordMan / MGR /
  Bonfire), including:
  - 0009 custom Vulkan driver, 0008 driver pipeline cache, 0155 adrenotools turbo,
  - 0208 downscaled render-target stripe fix,
  - 0212 thread cores big-cluster / pipeline nice,
  - 0216 dynamic resolution (DRS) — the "automatic resolution" of this port.
- **Dragon Burst / Dragon Fury / Zandatsu / SwordMan / MGR** patch authors (through Bonfire's tree
  and `iExplosiveRage/rexglue-sdk`): the DBZ3 Android rendering shortcuts the runtime relies on.
- **LibertyRecomp / XHYN IV** (GTA IV), **Unleashed Recompiled**, **Skate 3**, **NFSMW** Android ports —
  studied as the de-facto launcher standard (status chips, driver screens, `:game` process).
- **Prey 2017 Android** (phys-winner) — an early reference for the NativeActivity/Vulkan approach.
- **Recompa** — kalasyan, https://github.com/kalasyan/recompa and https://recompa.app — the catalog
  of native ports, its `recompa.json` spec and the `recompa-agent.md` guide.

## Graphics drivers / драйверы

- **Mesa / Turnip (freedreno Vulkan)** — Mesa contributors, https://www.mesa3d.org — the open
  Adreno driver that makes this port possible on Adreno GPUs.
- **libadrenotools** — bylaws, https://github.com/bylaws/libadrenotools — loading custom Vulkan
  drivers from app storage on Android.
- **Turnip builds** referenced by the launcher's driver screen:
  StevenMXZ (https://github.com/StevenMXZ/Adreno-Tools-Drivers — Turnip Gen8 V41, v27.0.0-R4),
  K11MCH1 (https://github.com/K11MCH1/AdrenoToolsDrivers — the canonical ADPKG archive),
  MrPurple666 (purple-turnip), Vauzi-17, bmdhacks, WinNative-Emu (RADV Xclipse / PanVK Mali),
  JimVulkan (https://github.com/JimVulkan/radv-xclipse, mali-panvk).

## Libraries / библиотеки

- **SDL3** — Simple DirectMedia Layer, https://libsdl.org (zlib license) — window/input/audio.
- **Android Open Source Project** — NDK r27b, build-tools (aapt2, d8, apksigner).
- **Alpine Linux** (aarch64/musl) — the build host this port was compiled on.

## Game / игра

- **Silent Hill: Downpour** — Konami Digital Entertainment / Vatra Games, 2012. This project is a
  non-commercial technical port; it contains **no game data** — players use their own dump.
  All trademarks belong to their owners.

## Author / автор

- fungalspores (FSpores) — the port, launcher, build pipeline, downscale refactor. Telegram:
  https://t.me/FSpores · Donations: https://web.tribute.tg/d/Wtb
