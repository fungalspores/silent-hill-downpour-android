# Экосистема Android-портов Xbox 360: recompa.app и вокруг неё

Дата исследования: 2026-12-19. Источники: recompa.app (каталог `https://recompa.app/index.json`, 12 МБ, обновляется несколько раз в день), GitHub API, прямое скачивание и разбор 6 APK.

**Главная выжимка (TL;DR)**

- Recompa — это не каталог-сайт, а **open-source лаунчер для Android** (GPL-3.0, Kotlin, `kalasyan/recompa`, v0.6.3, 1049 портов на 20+ платформ, Android 8+), который ставит/обновляет «нативные порты» прямо из GitHub-релизов авторов, проверяет SHA-256 и подпись APK и сам готовит игровые файлы игрока (проверка SHA-1 дампов, RomM, Steam/GOG). Данные каталога отдаются статическим JSON — никакой JS-магии не нужно: `https://recompa.app/index.json`, спека записи порта — `https://recompa.app/schema/recompa.json`, гайд для авторов — `https://recompa.app/recompa-agent.md` (для AI-агентов!) и `https://recompa.app/sdk/`.
- X360-портов в каталоге **97** (платформа `xbox360`, все `type: recomp`), суммарно >2,9 млн загрузок. Почти все сделаны на **ReXGlue SDK** (`rexglue/rexglue-sdk`, 1428★) — статический рекомпилятор PPC→C++ на базе подхода XenonRecomp + Xenia-совместимый рантайм (`librexruntime.so` + `librexgpu-xenos.so`).
- **Стандарт де-факто лаунчера зрелого порта**: отдельная LauncherActivity + GameActivity в **отдельном процессе `:game`** (чтобы краш игры не убивал лаунчер), экраны: Play + статус игры, установка/валидация игровых файлов (чипы ready/missing/staged, DLC), графика (render mode, разрешение, force BC, FPS-лимит, show FPS/profiler), тач-редактор раскладки + политика тача, контроллер-тест, моды (install/manage), **выбор Vulkan-драйвера (System / bundled / imported ZIP)**, обновления APK из GitHub Releases, язык, логи.
- **Драйверы**: рантайм ReX грузит кастомный Vulkan-драйвер через **libadrenotools (bylaws)** по cvar-парам `android_gpu_driver_dir` + `android_gpu_driver_name` (+ `android_native_lib_dir`, `android_tmp_dir`, `android_turnip_env`, `android_turnip_debug`); ZIP-импорт — стандартный **ADPKG-формат AdrenoTools (K11MCH1/AdrenoToolsDrivers): `meta.json` {schemaVersion, libraryName, minApi, packageVersion, vendor, driverVersion} + `libvulkan_freedreno.so`**. Зрелые порты бандлят 2–6 драйверов прямо в APK и/или дают импорт ZIP; GPU-«пропускают» по regex (`adreno\D*[678]\d{2}`, xclipse 530/920/940…), помнят «last working driver» и откатываются к системному.

---

## (а) Полный каталог X360-портов Recompa (97 портов)

Сортировка по числу загрузок (данные каталога на 2026-12-19). «Код» — есть ли исходники в репозитории (проверено GitHub API для топ-30; `н/д` — не проверялось). Все репозитории публичные; APK качаются из GitHub Releases автора.

| # | Порт | Игра | Автор / репозиторий | Код | Загр. | minSDK | Vulkan | Релиз |
|---|---|---|---|---|---|---|---|---|
| 1 | GTA V | GTA V | [GTA-V-android-PORT](https://github.com/WALID1618Y/GTA-V-android-PORT) | нет (только релизы) | 416551 | 24 | — | Grand-V |
| 2 | LibertyRecomp | Grand Theft Auto IV | [LibertyRecompAndroid](https://github.com/vaduur/LibertyRecompAndroid) | да (C++, 1160504 КБ) | 242677 | 24 | — | v0.5.9.3 |
| 3 | Need For Speed Most Wanted | Need For Speed Most Wanted (2005) | да (C, 16872 КБ) | 157730 | 24 | — | v0.5.11 |
| 4 | Naruto x Boruto: Ultimate Ninja Storm Connections | Naruto x Boruto Ultimate Ninja Storm Connections | [naruto-x-boruto-connections-port-nativo](https://github.com/Masterllgod/naruto-x-boruto-connections-port-nativo) | нет (только релизы) | 155169 | 24 | — | v0.6.37 |
| 5 | Naruto Storm 3 Full Burst (port nativo) | Naruto Shippuden: Ultimate Ninja Storm 3 Full Burst | [naruto-storm-3-full-burst-port-nativo](https://github.com/Masterllgod/naruto-storm-3-full-burst-port-nativo) | нет (только релизы) | 146959 | 24 | — | v0.6.16 |
| 6 | Pro Evolution Soccer 2017 | Pro Evolution Soccer 2017 | [pes2017-recomp](https://github.com/dzakyraf/pes2017-recomp) | да (C++, 12866 КБ) | 144995 | 24 | — | 0.2.0 |
| 7 | Call of Duty Modern Warfare 3 | Call of Duty Modern Warfare 3 | [mw3-recomp](https://github.com/yassinsolim/mw3-recomp) | да (C++, 222213 КБ) | 135219 | 24 | — | v0.1.22 |
| 8 | Unleashed Recompiled | Sonic Unleashed | [UnleashedRecomp-Android](https://github.com/SansNope/UnleashedRecomp-Android) | да (C, 351869 КБ) | 128805 | 24 | — | v0.6.1 |
| 9 | Skate 3 Mobile | Skate 3 | [Skate3-Mobile](https://github.com/Buku313/Skate3-Mobile) | да (C++, 41692 КБ) | 100582 | 24 | да | v2.1.0 |
| 10 | Need for Speed: Carbon | Need for Speed: Carbon | [nfscarbonpc-androidevolved](https://github.com/codepdbh/nfscarbonpc-androidevolved) | да (C++, 4421 КБ) | 86036 | 24 | — | v0.1.17 |
| 11 | XHYN IV | GTA 4 | [XHYN-IV-recomp](https://github.com/XHYN-PH/XHYN-IV-recomp) | да (C++, 1187855 КБ) | 75965 | 24 | — | 0.5.9.3-xhyn-r2-test12 |
| 12 | Naruto Shippuden: Ultimate Ninja Storm 2 | Naruto Storm 2 | [naruto-storm-2-port-nativo](https://github.com/Masterllgod/naruto-storm-2-port-nativo) | нет (только релизы) | 75382 | 24 | да | v0.5.43 |
| 13 | Naruto Storm Generations (port nativo) | Naruto Shippuden: Ultimate Ninja Storm Generations | [naruto-storm-generations-port-nativo](https://github.com/Masterllgod/naruto-storm-generations-port-nativo) | нет (только релизы) | 69364 | 24 | — | v0.4.16 |
| 14 | Naruto Shippuden: Ultimate Ninja Storm 4 | Naruto Shippuden: Ultimate Ninja Storm 4 | [naruto-storm-4-mod-port-nativo](https://github.com/Masterllgod/naruto-storm-4-mod-port-nativo) | нет (только релизы) | 65594 | 24 | — | v1.1.11 |
| 15 | FH2 Recompiled | Forza Horizon 2 | да (C, 5675 КБ) | 52113 | 24 | — | v0.4.5.1 |
| 16 | Zandatsu | Metal Gear Rising Revengeance | да (Kotlin, 13388 КБ) | 47893 | 24 | — | v1.4.1 |
| 17 | Call of Duty: Black Ops II | Call of Duty: Black Ops II | [BO2-Android-xbox360](https://github.com/spartansprm/BO2-Android-xbox360) | да (C++, 5203 КБ) | 44046 | 24 | — | V0.66.0 |
| 18 | SvR 2011 PC | WWE SmackDown vs. Raw 2011 | [wwe-svr2011-pc](https://github.com/KaikoClanworth1/wwe-svr2011-pc) | да (C++, 75572 КБ) | 40372 | 24 | — | v2.2.9 |
| 19 | Pro Evolution Soccer 2018 | Pro Evolution Soccer 2018 | [pes2018-recomp](https://github.com/sharifhidayatulloh/pes2018-recomp) | да (C++, 13277 КБ) | 33213 | 24 | — | 0.3.2 |
| 20 | Naruto Shippuden: Ultimate Ninja Storm Revolution | Naruto Shippuden: Ultimate Ninja Storm Revolution | [naruto-storm-revolution-port-nativo](https://github.com/Masterllgod/naruto-storm-revolution-port-nativo) | нет (только релизы) | 33142 | 24 | — | v1.1.11 |
| 21 | Dragon Burst | Dragon Ball Z: Burst Limit | да (Kotlin, 5182 КБ) | 26252 | 24 | — | v0.2.2 |
| 22 | Call of Duty: Advanced Warfare | Call of Duty: Advanced Warfare | [aw-recomp](https://github.com/yassinsolim/aw-recomp) | да (C++, 203216 КБ) | 23330 | 24 | — | v0.1.17 |
| 23 | Dragon Ball Raging Blast 2 Recomp | Dragon Ball Raging Blast 2 | [RB2-Android](https://github.com/moddedrounds/RB2-Android) | да (C++, 1325 КБ) | 23307 | 24 | — | v1.2.3 |
| 24 | 2014 FIFA World Cup Brazil | 2014 FIFA World Cup Brazil | [fifaworldcup14android](https://github.com/viverdonck-star/fifaworldcup14android) | да (C++, 155108 КБ) | 22792 | 24 | — | v0.3 |
| 25 | Call of Duty: Black Ops III | Call of Duty: Black Ops III | [bo3-recomp](https://github.com/yassinsolim/bo3-recomp) | да (C++, 208171 КБ) | 21941 | 24 | — | v0.1.6 |
| 26 | WWE 2k14 | WWE 2k14 | [wwe2k14-recomp](https://github.com/Jarrodfeng/wwe2k14-recomp) | да (C++, 105366 КБ) | 21025 | 24 | — | android-v0.5.4.3 |
| 27 | Gears of War 2 Recomp | Gears of War 2 | [gears-of-war-2-pc-port](https://github.com/santiquiroz/gears-of-war-2-pc-port) | да (C++, 9682 КБ) | 20058 | 24 | — | v0.4.21 |
| 28 | Guitar Hero Series | Guitar Hero Series | [prj-gd-engine](https://github.com/mbracali/prj-gd-engine) | да (C++, 76938 КБ) | 19988 | 24 | — | gdul/v1.1.19 |
| 29 | Asura's Wrath Recomp | Asura's Wrath | [asuras-wrath-recomp](https://github.com/PauloUbirajara/asuras-wrath-recomp) | н/д | 19595 | 24 | — | v0.4.11 |
| 30 | Xerenge | Burnout Revenge | [Xerenge](https://github.com/shipa-2/Xerenge) | н/д | 18521 | 24 | да | v0.4.19 |
| 31 | Halo 3 | Halo 3 | [halo-3](https://github.com/summers-aaron/halo-3) | н/д | 18425 | 24 | — | v0.13.2 |
| 32 | Call of Duty Modern Warfare 2 | Call of Duty Modern Warfare 2 | [mw2-recomp](https://github.com/yassinsolim/mw2-recomp) | н/д | 17285 | 24 | — | v0.1.22 |
| 33 | FIFA Street 2012 | FIFA Street 2012 | [FIFA-STREET-2012-ANDROID](https://github.com/kurkobein112-bit/FIFA-STREET-2012-ANDROID) | н/д | 15330 | 24 | да | FIFA_STREET_V0.2_EXPERIMENTAL |
| 34 | Lost Odyssey Recomp | Lost Odyssey | [LostOdysseyRecomp](https://github.com/freefrank/LostOdysseyRecomp) | н/д | 12921 | 24 | — | v1.2.0 |
| 35 | Legends Recomp | Rayman Legends | [Legends-Recomp](https://github.com/edeegg/Legends-Recomp) | н/д | 12875 | 24 | — | 0.2.0 |
| 36 | Call of Duty: Ghosts | Call of Duty: Ghosts | [ghosts-recomp](https://github.com/yassinsolim/ghosts-recomp) | н/д | 12575 | 24 | — | v0.1.3 |
| 37 | GoldenEye 007 | GoldenEye 007 | [GoldenEye-Recomp](https://github.com/jeffory/GoldenEye-Recomp) | н/д | 12279 | 24 | — | v1.7.1 |
| 38 | FH4Droid | Forza Horizon 1 | [fh4droid](https://github.com/XHYN-PH/fh4droid) | н/д | 12247 | 24 | — | v0.9.10 |
| 39 | Call of Duty: World at War | Call of Duty: World at War | [waw-recomp](https://github.com/yassinsolim/waw-recomp) | н/д | 12085 | 29 | да | v0.1.5 |
| 40 | ReCompiled Steel | Real Steel | [ReCompiledSteel](https://github.com/tokeneffortports/ReCompiledSteel) | н/д | 11023 | 24 | да | v0.2.0 |
| 41 | Call of Duty 4: Modern Warfare | Call of Duty 4: Modern Warfare | [cod4-recomp](https://github.com/yassinsolim/cod4-recomp) | н/д | 9839 | 24 | — | v0.1.17 |
| 42 | Gears of War 3 | Gears of War 3 | [Gears3Recomp](https://github.com/Jauidev/Gears3Recomp) | н/д | 9613 | 24 | — | v1.1.1 |
| 43 | Dragon Fury | DBZ Budokai HD Collection | [DBZ3-Android](https://github.com/dfdx047/DBZ3-Android) | н/д | 9081 | 24 | — | v0.8.0 |
| 44 | Naruto: Rise of a Ninja (port nativo) | Naruto: Rise of a Ninja | [naruto-rise-of-a-ninja-port-nativo](https://github.com/Masterllgod/naruto-rise-of-a-ninja-port-nativo) | н/д | 8644 | 24 | да | v0.2 |
| 45 | Gears of war | Gears of war | [GearsRecomp](https://github.com/Jauidev/GearsRecomp) | н/д | 8255 | 24 | — | v1.1.1 |
| 46 | Dark Souls II: Scholar of the First Sin | Dark Souls II: Scholar of the First Sin | [ds2-sotfs-recomp](https://github.com/Lazaer-YZY/ds2-sotfs-recomp) | н/д | 8193 | 24 | — | v0.6.3 |
| 47 | Blue Dragon | Blue Dragon | [blue-dragon-android](https://github.com/JayElDragon/blue-dragon-android) | н/д | 8044 | 24 | — | BlueDragonV5.0 |
| 48 | WWE '12 | WWE '12 | [wwe12-pc](https://github.com/iMrBurn/wwe12-pc) | н/д | 6476 | 24 | — | v1.5.0 |
| 49 | Call of duty: Black Ops | Call of duty: Black Ops | [bo1-recomp-android](https://github.com/camillerobin/bo1-recomp-android) | н/д | 6334 | 24 | — | v1.0.0 |
| 50 | FableDroid | Fable II | [FableDroid](https://github.com/hardsilinder/FableDroid) | н/д | 6039 | 24 | да | v0.9.0 |
| 51 | Bonfire | Dark Souls I & II | [Bonfire](https://github.com/dfdx047/Bonfire) | н/д | 5974 | 30 | да | v0.6.2 |
| 52 | Marathon Recomp | Sonic the Hedgehog (2006) | [MarathonRecomp-Android](https://github.com/SansNope/MarathonRecomp-Android) | н/д | 5798 | 24 | — | v0.3.8 |
| 53 | XDroid360 | XDroid360 | [XDroid360](https://github.com/udarmolota/XDroid360) | н/д | 5572 | 24 | — | 0.1.5 |
| 54 | Eternal Sonata Reprise | Eternal Sonata | [EternalSonataReprise](https://github.com/birabittoh/EternalSonataReprise) | н/д | 4947 | 24 | — | v1.4.0 |
| 55 | Halo 4 | Halo 4 | [halo4recomp](https://github.com/Jauidev/halo4recomp) | н/д | 4097 | 24 | да | v1.2.0 |
| 56 | Mortal Kombat Vs. D.C Universe | Mortal Kombat Vs. D.C Universe | [MKVDCU-Android](https://github.com/lemooz/MKVDCU-Android) | н/д | 3885 | 24 | да | v0.1.21 |
| 57 | Dragon Age Origins Recomp Duo | Dragon Age Origins | [Dragon-Age-Origins-Recomp-Android-Duo](https://github.com/mabencs/Dragon-Age-Origins-Recomp-Android-Duo) | н/д | 3883 | 24 | — | v0.2.9-alpha |
| 58 | Dante's Inferno | Dante's Inferno | [hells-gate-recomp](https://github.com/florinp93/hells-gate-recomp) | н/д | 3482 | 24 | да | v0.8.8-beta |
| 59 | X-Men Origins Wolverine | X-Men Origins Wolverine | [XMen-Origins-Wolverine-Android](https://github.com/Dracula-Reborn/XMen-Origins-Wolverine-Android) | н/д | 3441 | 24 | — | v1.0.0 |
| 60 | Bioshock | Bioshock | [bioshock1-native-recomp](https://github.com/EddyGameDev/bioshock1-native-recomp) | н/д | 3427 | 24 | — | v0.0.8.3.4-experimental |
| 61 | Fight Night Champion | Fight Night Champion | [fncreborn-android](https://github.com/zorcerer/fncreborn-android) | н/д | 3222 | 33 | да | v2.0.2 |
| 62 | Sonic the Fighters | Sonic the Fighters | [sonic-the-fighters-recomp](https://github.com/ZinexDa/sonic-the-fighters-recomp) | н/д | 3115 | 24 | — | v1.0.3 |
| 63 | Crash of the Titans | Crash of the Titans | [crashott-pc](https://github.com/VitoMiguelF/crashott-pc) | н/д | 3057 | 24 | — | v1.10.1 |
| 64 | Renut | Banjo-Kazooie: Nuts & Bolts | [reNut-android](https://github.com/etonedemid/reNut-android) | н/д | 3028 | 24 | — | android-v0.2.0 |
| 65 | Naruto: the broken bond | Naruto: the broken bond | [Naruto-The-Broken-Bond-Android-Port](https://github.com/1nsec/Naruto-The-Broken-Bond-Android-Port) | н/д | 3010 | 24 | — | v2.5-android-beta.42 |
| 66 | Free Riders Recompiled | Sonic Free Riders | [Free-Riders-Recompiled](https://github.com/YuutaTsubasa/Free-Riders-Recompiled) | н/д | 2981 | 24 | — | v0.10.82 |
| 67 | Lightning Returns: Final Fantasy XIII | Lightning Returns: Final Fantasy XIII | [ff13-lr-recomp](https://github.com/Lazaer-YZY/ff13-lr-recomp) | н/д | 2621 | 24 | — | v1.2.6 |
| 68 | Torchlight Rekindled | Torchlight | [torchlight-rekindled](https://github.com/GreenSwampDweller/torchlight-rekindled) | н/д | 2585 | 24 | — | 1.2.1 |
| 69 | Alice: Madness Returns | Alice: Madness Returns | [ALMR-Liddell](https://github.com/Wonderland123-pts/ALMR-Liddell) | н/д | 2508 | 29 | да | v0.5.3-beta |
| 70 | Rayman Origins | Rayman Origins | [origins-recomp](https://github.com/edeegg/origins-recomp) | н/д | 2215 | 24 | — | 0.1.0 |
| 71 | Halo 3: ODST | Halo 3: ODST | [halo-3-odst](https://github.com/summers-aaron/halo-3-odst) | н/д | 2214 | 28 | да | v0.3.0 |
| 72 | Midnight Club: Los Angeles | Midnight Club: Los Angeles | [mcla-recomp-rv](https://github.com/gabrielbskk/mcla-recomp-rv) | н/д | 2189 | 24 | — | v0.1.61 |
| 73 | Simpson: The game | Simpson: The game | [TheSimpsonsGameRecomp](https://github.com/YesterMester/TheSimpsonsGameRecomp) | н/д | 2170 | 24 | — | v0.0.7.1 |
| 74 | EmergenceNative | Gears of War Collection | [EmergenceNative](https://github.com/Oxide-Shift/EmergenceNative) | н/д | 2048 | 30 | да | v0.6.7 |
| 75 | Project 2099 | Spider-Man: Edge of Time | [Project-2099](https://github.com/GenryTheFox0/Project-2099) | н/д | 1995 | 24 | — | android-v1.0.0-beta.1 |
| 76 | Borderlands 2 | Borderlands 2 | [borderlands-2-android-recomp](https://github.com/james2doyle/borderlands-2-android-recomp) | н/д | 1616 | 24 | да | v1.7.0 |
| 77 | Tom Clancy's Splinter Cell: Double Agent | Tom Clancy's Splinter Cell: Double Agent | [SCDA-XBERecomp-android](https://github.com/mogeldev/SCDA-XBERecomp-android) | н/д | 1595 | 24 | — | v1.0.0 |
| 78 | WWE 13 | WWE 13 | [wwe13-recomp-android](https://github.com/dzepdzep/wwe13-recomp-android) | н/д | 1477 | 24 | — | v1.0.7.2 |
| 79 | Project 8 Recomp | Tony Hawk's Project 8 | [THP8-Android](https://github.com/moddedrounds/THP8-Android) | н/д | 1439 | 24 | — | v1.2.4 |
| 80 | FM4 Static Recomp | Forza Motorsport 4 | [fm4-static-recomp-android](https://github.com/davydovdaniil4406-prog/fm4-static-recomp-android) | н/д | 1396 | 33 | — | v0.6-android |
| 81 | 2010 FIFA World Cup South Africa | 2010 FIFA World Cup South Africa | [wc10-recomp-android](https://github.com/camillerobin/wc10-recomp-android) | н/д | 1319 | 24 | да | v0.4 |
| 82 | Naughty Bear ReStuff | Naughty Bear | [naughtybear-restuff-android](https://github.com/deivid22srk/naughtybear-restuff-android) | н/д | 1206 | 24 | — | v1.1.0 |
| 83 | Prince of Persia | Prince of Persia | [PrinceOfPersia2008-Android-Port](https://github.com/Dracula-Reborn/PrinceOfPersia2008-Android-Port) | н/д | 1100 | 24 | — | v1.0 |
| 84 | NieR Gestalt | NieR Gestalt | [nier-gestalt-port](https://github.com/KijenP/nier-gestalt-port) | н/д | 1092 | 24 | — | v1.0.1 |
| 85 | Tenchu Z | Tenchu Z | [TenchuZ-PC](https://github.com/8bitninja64/TenchuZ-PC) | н/д | 1047 | 24 | да | v0.5.3 |
| 86 | Ninja Gaiden II | Ninja Gaiden II | [IzunaRecomp](https://github.com/YaibaKamikaze/IzunaRecomp) | н/д | 864 | 24 | — | v0.2.2 |
| 87 | 'Splosion Man | 'Splosion Man | [SplosionManRecomp](https://github.com/thefixinhixon/SplosionManRecomp) | н/д | 634 | 24 | — | v0.3-android-test3 |
| 88 | ReDAHM | Destroy All Humans! Path of the Furon | [redahm-android](https://github.com/deivid22srk/redahm-android) | н/д | 491 | 24 | — | v0.1.0 |
| 89 | F1 2012 | F1 2012 | [f1-2012-android](https://github.com/Gl1ch5555/f1-2012-android) | н/д | 393 | 24 | — | v0.5.14-alpha |
| 90 | MUA Android | Marvel: Ultimate Alliance | [mua-android](https://github.com/Christopher0309/mua-android) | н/д | 302 | 29 | — | v0.1.36 |
| 91 | Skylanders: Spyro's Adventure | Skylanders: Spyro's Adventure | [SSARecomp-Android](https://github.com/PixDel/SSARecomp-Android) | н/д | 283 | 24 | — | v0.3.2-beta |
| 92 | Geometry Wars: Retro Evolved 2 | Geometry Wars: Retro Evolved 2 | [MTR-GWRE2](https://github.com/MissingThePixel/MTR-GWRE2) | н/д | 266 | 24 | — | android-v0.1.0 |
| 93 | Fable II and Fable III | Fable II and Fable III | [Fable-Return-to-Albion](https://github.com/Fable2Recomp/Fable-Return-to-Albion) | н/д | 246 | 24 | — | nightly |
| 94 | Spider-Man 3 | Spider-Man 3 | [sm3-android-staticrecomp](https://github.com/davydovdaniil4406-prog/sm3-android-staticrecomp) | н/д | 235 | 24 | — | sm3-0.1beta |
| 95 | Grand Slam Tennis 2 | Grand Slam Tennis 2 | [gct2-recomp-android](https://github.com/camillerobin/gct2-recomp-android) | н/д | 222 | 24 | да | v0.4 |
| 96 | Turok | Turok | [turok-android-recomp](https://github.com/retrogamesramos-spec/turok-android-recomp) | н/д | 104 | 24 | — | Recomp |
| 97 | Pacific Recompiled | Pacific Rim: The Video Game | [PacificRecompiled](https://github.com/tokeneffortports/PacificRecompiled) | н/д | 47 | 24 | да | v0.1.0 |

Прямые ссылки на APK последнего релиза:
- GTA V: https://github.com/WALID1618Y/GTA-V-android-PORT/releases/download/Grand-V/GTA_V_v4.4.5-Release.apk (211.8 МБ)
- LibertyRecomp: https://github.com/vaduur/LibertyRecompAndroid/releases/download/v0.5.9.3/LibertyRecompAndroid-v0.5.9.3.apk (47.3 МБ)
- Need For Speed Most Wanted: https://github.com/victorgbd/NFSMW-Recompiled-Mobile/releases/download/v0.5.11/nfsmw-all-0.5.11-release.apk (121.6 МБ)
- Naruto x Boruto: Ultimate Ninja Storm Connections: https://github.com/Masterllgod/naruto-x-boruto-connections-port-nativo/releases/download/v0.6.37/NarutoConnections-PortNativo-v0.6.37-arm64.apk (28.5 МБ)
- Naruto Storm 3 Full Burst (port nativo): https://github.com/Masterllgod/naruto-storm-3-full-burst-port-nativo/releases/download/v0.6.16/NarutoStorm3FullBurst-PortNativo-v0.6.16-arm64.apk (23.2 МБ)
- Pro Evolution Soccer 2017: https://github.com/dzakyraf/pes2017-recomp/releases/download/0.2.0/pes2017-recomp-0.2.0.apk (52.3 МБ)
- Call of Duty Modern Warfare 3: https://github.com/yassinsolim/mw3-recomp/releases/download/v0.1.22/mw3-recomp-v0.1.22.apk (19.7 МБ)
- Unleashed Recompiled: https://github.com/SansNope/UnleashedRecomp-Android/releases/download/v0.6.1/UnleashedRecomp_0.6.1.apk (70.2 МБ)
- Skate 3 Mobile: https://github.com/Buku313/Skate3-Mobile/releases/download/v2.1.0/Skate3-Mobile-Android.apk (37.9 МБ)
- Need for Speed: Carbon: https://github.com/codepdbh/nfscarbonpc-androidevolved/releases/download/v0.1.17/NFSCarbonPC-AndroidEvolved-v0.1.17-arm64.apk (115.3 МБ)
- XHYN IV: https://github.com/XHYN-PH/XHYN-IV-recomp/releases/download/0.5.9.3-xhyn-r2-test12/XHYN-IV-0.5.9.3-xhyn-r2-test12.apk (67.0 МБ)
- Naruto Shippuden: Ultimate Ninja Storm 2: https://github.com/Masterllgod/naruto-storm-2-port-nativo/releases/download/v0.5.43/NarutoStorm2-PortNativo-v0.5.43-arm64.apk (27.8 МБ)
- Naruto Storm Generations (port nativo): https://github.com/Masterllgod/naruto-storm-generations-port-nativo/releases/download/v0.4.16/NarutoStormGenerations-PortNativo-v0.4.16-arm64.apk (15.9 МБ)
- Naruto Shippuden: Ultimate Ninja Storm 4: https://github.com/Masterllgod/naruto-storm-4-mod-port-nativo/releases/download/v1.1.11/NarutoStorm4MOD-PortNativo-v1.1.11-arm64.apk (27.3 МБ)
- FH2 Recompiled: https://github.com/Gabrick75/fh2-recompiled/releases/download/v0.4.5.1/FH2-Recompiled-0.4.5.1.apk (109.5 МБ)
- Zandatsu: https://github.com/dfdx047/Zandatsu/releases/download/v1.4.1/Zandatsu-v1.4.1.apk (66.6 МБ)
- Call of Duty: Black Ops II: https://github.com/spartansprm/BO2-Android-xbox360/releases/download/V0.66.0/BO2-v0.66.0.apk (43.6 МБ)
- SvR 2011 PC: https://github.com/KaikoClanworth1/wwe-svr2011-pc/releases/download/v2.2.9/SvR2011-Android-v2.2.9.apk (97.9 МБ)
- Pro Evolution Soccer 2018: https://github.com/sharifhidayatulloh/pes2018-recomp/releases/download/0.3.2/PES2018-recomp-0.3.2.apk (42.6 МБ)
- Naruto Shippuden: Ultimate Ninja Storm Revolution: https://github.com/Masterllgod/naruto-storm-revolution-port-nativo/releases/download/v1.1.11/NarutoStormRevolution-PortNativo-v1.1.11-arm64.apk (27.3 МБ)
- Dragon Burst: https://github.com/dfdx047/Dragon-Burst/releases/download/v0.2.2/DragonBurst-v0.2.2.apk (119.8 МБ)
- Call of Duty: Advanced Warfare: https://github.com/yassinsolim/aw-recomp/releases/download/v0.1.17/aw-recomp-v0.1.17.apk (17.2 МБ)
- Dragon Ball Raging Blast 2 Recomp: https://github.com/moddedrounds/RB2-Android/releases/download/v1.2.3/RB2-Android.apk (77.7 МБ)
- 2014 FIFA World Cup Brazil: https://github.com/viverdonck-star/fifaworldcup14android/releases/download/v0.3/WC14-v0.3.apk (62.2 МБ)
- Call of Duty: Black Ops III: https://github.com/yassinsolim/bo3-recomp/releases/download/v0.1.6/bo3-recomp-v0.1.6.apk (15.0 МБ)
- WWE 2k14: https://github.com/Jarrodfeng/wwe2k14-recomp/releases/download/android-v0.5.4.3/wwe2k14-android-v0.5.4.3.apk (73.7 МБ)
- Gears of War 2 Recomp: https://github.com/santiquiroz/gears-of-war-2-pc-port/releases/download/v0.4.21/gow2-recomp-0.4.21-android-arm64.apk (62.1 МБ)
- Guitar Hero Series: https://github.com/mbracali/prj-gd-engine/releases/download/gdul/v1.1.19/gdul-1.1.19-android-arm64.apk (34.7 МБ)
- Asura's Wrath Recomp: https://github.com/PauloUbirajara/asuras-wrath-recomp/releases/download/v0.4.11/asuras-wrath-recomp-f8dd791-android-arm64-v8a.apk (69.6 МБ)
- Xerenge: https://github.com/shipa-2/Xerenge/releases/download/v0.4.19/Burnout_Revenge-android-arm64.apk (24.7 МБ)
- Halo 3: https://github.com/summers-aaron/halo-3/releases/download/v0.13.2/Halo3-Android-arm64.apk (49.7 МБ)
- Call of Duty Modern Warfare 2: https://github.com/yassinsolim/mw2-recomp/releases/download/v0.1.22/mw2-recomp-v0.1.22.apk (15.0 МБ)
- FIFA Street 2012: https://github.com/kurkobein112-bit/FIFA-STREET-2012-ANDROID/releases/download/FIFA_STREET_V0.2_EXPERIMENTAL/FIFA-STREET-0.2.apk (56.5 МБ)
- Lost Odyssey Recomp: https://github.com/freefrank/LostOdysseyRecomp/releases/download/v1.2.0/LostOdysseyRecomp-android-arm64-v1.2.0.apk (47.7 МБ)
- Legends Recomp: https://github.com/edeegg/Legends-Recomp/releases/download/0.2.0/app-release.apk (69.8 МБ)
- Call of Duty: Ghosts: https://github.com/yassinsolim/ghosts-recomp/releases/download/v0.1.3/ghosts-recomp-v0.1.3.apk (15.0 МБ)
- GoldenEye 007: https://github.com/jeffory/GoldenEye-Recomp/releases/download/v1.7.1/GoldenEye-Recomp-v1.7.1-android-arm64.apk (34.4 МБ)
- FH4Droid: https://github.com/XHYN-PH/fh4droid/releases/download/v0.9.10/FH4Droid-0.9.10-arm64.apk (53.8 МБ)
- Call of Duty: World at War: https://github.com/yassinsolim/waw-recomp/releases/download/v0.1.5/waw-recomp-v0.1.5.apk (15.0 МБ)
- ReCompiled Steel: https://github.com/tokeneffortports/ReCompiledSteel/releases/download/v0.2.0/ReCompiledSteel-android-arm64-0.2.0.apk (15.4 МБ)
- Call of Duty 4: Modern Warfare: https://github.com/yassinsolim/cod4-recomp/releases/download/v0.1.17/cod4-recomp-v0.1.17.apk (15.0 МБ)
- Gears of War 3: https://github.com/Jauidev/Gears3Recomp/releases/download/v1.1.1/Gears3Recomp-1.1.1.apk (50.8 МБ)
- Dragon Fury: https://github.com/dfdx047/DBZ3-Android/releases/download/v0.8.0/DragonFury-0.8.0.apk (150.4 МБ)
- Naruto: Rise of a Ninja (port nativo): https://github.com/Masterllgod/naruto-rise-of-a-ninja-port-nativo/releases/download/v0.2/NarutoRiseOfANinja-PortNativo-v0.2-arm64.apk (40.5 МБ)
- Gears of war: https://github.com/Jauidev/GearsRecomp/releases/download/v1.1.1/GearsRecomp-1.1.1.apk (42.7 МБ)
- Dark Souls II: Scholar of the First Sin: https://github.com/Lazaer-YZY/ds2-sotfs-recomp/releases/download/v0.6.3/ds2-sotfs-android-arm64-snapdragon.apk (43.5 МБ)
- Blue Dragon: https://github.com/JayElDragon/blue-dragon-android/releases/download/BlueDragonV5.0/Blue.Dragon.Recomp5.0.apk (26.4 МБ)
- WWE '12: https://github.com/iMrBurn/wwe12-pc/releases/download/v1.5.0/WWE12-PC-Android-v1.5.0.apk (42.1 МБ)
- Call of duty: Black Ops: https://github.com/camillerobin/bo1-recomp-android/releases/download/v1.0.0/bo1-recomp-android-1.0.0.apk (11.1 МБ)
- FableDroid: https://github.com/hardsilinder/FableDroid/releases/download/v0.9.0/FableDroid-0.9.0.apk (82.7 МБ)
- Bonfire: https://github.com/dfdx047/Bonfire/releases/download/v0.6.2/Bonfire-v0.6.2.apk (183.8 МБ)
- Marathon Recomp: https://github.com/SansNope/MarathonRecomp-Android/releases/download/v0.3.8/MarathonRecomp-Android-v0.3.8-arm64-v8a.apk (46.3 МБ)
- XDroid360: https://github.com/udarmolota/XDroid360/releases/download/0.1.5/xdroid360-launcher-release-0.1.5.apk (155.0 МБ)
- Eternal Sonata Reprise: https://github.com/birabittoh/EternalSonataReprise/releases/download/v1.4.0/eternalsonata-v1.4.0-android-arm64.apk (40.1 МБ)
- Halo 4: https://github.com/Jauidev/halo4recomp/releases/download/v1.2.0/halo4recomp-1.2.0.apk (101.5 МБ)
- Mortal Kombat Vs. D.C Universe: https://github.com/lemooz/MKVDCU-Android/releases/download/v0.1.21/mkvdcu-android-v0.1.21-diagnostic.apk (35.4 МБ)
- Dragon Age Origins Recomp Duo: https://github.com/mabencs/Dragon-Age-Origins-Recomp-Android-Duo/releases/download/v0.2.9-alpha/dao-recomp-android-0.2.9-alpha.apk (76.3 МБ)
- Dante's Inferno: https://github.com/florinp93/hells-gate-recomp/releases/download/v0.8.8-beta/HellsGate-0.8.8-beta-android-arm64.apk (24.5 МБ)
- X-Men Origins Wolverine: https://github.com/Dracula-Reborn/XMen-Origins-Wolverine-Android/releases/download/v1.0.0/Wolverine_arm64.apk (40.5 МБ)
- Bioshock: https://github.com/EddyGameDev/bioshock1-native-recomp/releases/download/v0.0.8.3.4-experimental/BioShock1-Android-v0.0.8.3.4-experimental.apk (29.1 МБ)
- Fight Night Champion: https://github.com/zorcerer/fncreborn-android/releases/download/v2.0.2/FNCReborn-android.apk (94.2 МБ)
- Sonic the Fighters: https://github.com/ZinexDa/sonic-the-fighters-recomp/releases/download/v1.0.3/Sonic-the-Fighters-v1.0.3-Android-arm64.apk (78.7 МБ)
- Crash of the Titans: https://github.com/VitoMiguelF/crashott-pc/releases/download/v1.10.1/CrashOTTDE-v1.10.1.apk (90.0 МБ)
- Renut: https://github.com/etonedemid/reNut-android/releases/download/android-v0.2.0/renut.apk (38.2 МБ)
- Naruto: the broken bond: https://github.com/1nsec/Naruto-The-Broken-Bond-Android-Port/releases/download/v2.5-android-beta.42/NarutoBrokenBond-Android-2.5-android-beta.42.apk (52.5 МБ)
- Free Riders Recompiled: https://github.com/YuutaTsubasa/Free-Riders-Recompiled/releases/download/v0.10.82/FreeRidersRecompiled-0.10.82-android-arm64.apk (104.6 МБ)
- Lightning Returns: Final Fantasy XIII: https://github.com/Lazaer-YZY/ff13-lr-recomp/releases/download/v1.2.6/lr-recomp-android-arm64.apk (70.6 МБ)
- Torchlight Rekindled: https://github.com/GreenSwampDweller/torchlight-rekindled/releases/download/1.2.1/TorchlightRekindled-1.2.1.apk (6.5 МБ)
- Alice: Madness Returns: https://github.com/Wonderland123-pts/ALMR-Liddell/releases/download/v0.5.3-beta/ALMR-Liddell-v0.5.3-beta.apk (122.8 МБ)
- Rayman Origins: https://github.com/edeegg/origins-recomp/releases/download/0.1.0/app-release.apk (21.1 МБ)
- Halo 3: ODST: https://github.com/summers-aaron/halo-3-odst/releases/download/v0.3.0/Halo3ODST-Android-arm64.apk (34.2 МБ)
- Midnight Club: Los Angeles: https://github.com/gabrielbskk/mcla-recomp-rv/releases/download/v0.1.61/MCLA-NORMAL-v0.1.61.apk (112.3 МБ)
- Simpson: The game: https://github.com/YesterMester/TheSimpsonsGameRecomp/releases/download/v0.0.7.1/TheSimpsonsGame-Recompiled-Android-arm64.apk (84.1 МБ)
- EmergenceNative: https://github.com/Oxide-Shift/EmergenceNative/releases/download/v0.6.7/EmergenceNative-v0.6.7.apk (29.7 МБ)
- Project 2099: https://github.com/GenryTheFox0/Project-2099/releases/download/android-v1.0.0-beta.1/Project2099-Android-Beta1.apk (164.8 МБ)
- Borderlands 2: https://github.com/james2doyle/borderlands-2-android-recomp/releases/download/v1.7.0/borderlands-v1.7.0-android-arm64.apk (115.3 МБ)
- Tom Clancy's Splinter Cell: Double Agent: https://github.com/mogeldev/SCDA-XBERecomp-android/releases/download/v1.0.0/scda-debug.apk (217.4 МБ)
- WWE 13: https://github.com/dzepdzep/wwe13-recomp-android/releases/download/v1.0.7.2/wwe13-recomp-android-v1.0.7.2.apk (167.8 МБ)
- Project 8 Recomp: https://github.com/moddedrounds/THP8-Android/releases/download/v1.2.4/THP8-Android.apk (87.3 МБ)
- FM4 Static Recomp: https://github.com/davydovdaniil4406-prog/fm4-static-recomp-android/releases/download/v0.6-android/fm4-static-recomp.apk (44.4 МБ)
- 2010 FIFA World Cup South Africa: https://github.com/camillerobin/wc10-recomp-android/releases/download/v0.4/wc10-recomp-android-0.4.apk (15.2 МБ)
- Naughty Bear ReStuff: https://github.com/deivid22srk/naughtybear-restuff-android/releases/download/v1.1.0/NaughtyBear-ReStuff-v1.1.0-arm64-release.apk (71.8 МБ)
- Prince of Persia: https://github.com/Dracula-Reborn/PrinceOfPersia2008-Android-Port/releases/download/v1.0/PrinceOfPersia2008_DraculaR.apk (74.2 МБ)
- NieR Gestalt: https://github.com/KijenP/nier-gestalt-port/releases/download/v1.0.1/Projeto-Gestalt-Android-1.0.1.apk (24.1 МБ)
- Tenchu Z: https://github.com/8bitninja64/TenchuZ-PC/releases/download/v0.5.3/TenchuZ-android-arm64.apk (12.4 МБ)
- Ninja Gaiden II: https://github.com/YaibaKamikaze/IzunaRecomp/releases/download/v0.2.2/IzunaRecomp-0.2.2-android.apk (53.5 МБ)
- 'Splosion Man: https://github.com/thefixinhixon/SplosionManRecomp/releases/download/v0.3-android-test3/SplosionMan-Android-Test3.apk (19.6 МБ)
- ReDAHM: https://github.com/deivid22srk/redahm-android/releases/download/v0.1.0/redahm-android-release-v0.1.0.apk (36.7 МБ)
- F1 2012: https://github.com/Gl1ch5555/f1-2012-android/releases/download/v0.5.14-alpha/app-release.apk (39.5 МБ)
- MUA Android: https://github.com/Christopher0309/mua-android/releases/download/v0.1.36/mua-android-0.1.36.apk (50.4 МБ)
- Skylanders: Spyro's Adventure: https://github.com/PixDel/SSARecomp-Android/releases/download/v0.3.2-beta/SSARecomp-Android-0.3.2-beta.apk (113.4 МБ)
- Geometry Wars: Retro Evolved 2: https://github.com/MissingThePixel/MTR-GWRE2/releases/download/android-v0.1.0/MTR-GWRE2-android-arm64.apk (8.7 МБ)
- Fable II and Fable III: https://github.com/Fable2Recomp/Fable-Return-to-Albion/releases/download/nightly/Fable.Return.to.Albion-android-arm64.apk (616.1 МБ)
- Spider-Man 3: https://github.com/davydovdaniil4406-prog/sm3-android-staticrecomp/releases/download/sm3-0.1beta/spiderman3-recomp.apk (356.2 МБ)
- Grand Slam Tennis 2: https://github.com/camillerobin/gct2-recomp-android/releases/download/v0.4/gct2-recomp-android-0.4.apk (15.7 МБ)
- Turok: https://github.com/retrogamesramos-spec/turok-android-recomp/releases/download/Recomp/TurokDroid-v0.1.1-arm64.apk (69.1 МБ)
- Pacific Recompiled: https://github.com/tokeneffortports/PacificRecompiled/releases/download/v0.1.0/PacificRecompiled-android-arm64-0.1.0.apk (18.5 МБ)


---

## (б) Разбор 6 APK (структура, манифест, dex-строки)

Скачаны в `/tmp/research/apk/`, распакованы `unzip`, манифесты — androguard 4.1.4, строки — `strings` по `classes*.dex` и `librexruntime.so`.

### 1. Unleashed Recompiled (Sonic Unleashed) — `SansNope/UnleashedRecomp-Android` v0.6.1, 128 805 з., 70 МБ

- **Нативные .so (arm64-v8a)**: `libmain.so` 99,2 МБ (рекомпилированная игра), `libhook_impl.so` 251 КБ, `libmain_hook.so` 4,3 КБ, `libfile_redirect_hook.so` 4,1 КБ, `libgsl_alloc_hook.so` 4,5 КБ. **Нет** `librexruntime.so` — этот порт на собственном SDL3-стеке (upstream Unleashed-Recomp), а не на ReXGlue.
- **Bundled-драйверы**: `assets/bundled_driver/` — 4 Turnip-сборки с говорящими именами: `vulkan.mesa26_3_gralloc_a8xx.so` (14,5 МБ, Adreno 8xx), `vulkan.unleashed26_1_wfm_a732.so` (18,7 МБ, Adreno 732/7-Gen3), `vulkan.vauzi710_v2_7.so` (18,0 МБ, Vauzi 710/720/722 — низший Adreno 7-Gen1/2), `vulkan.wb26_2_rp_pair_ccu_color_a725.so` (18,9 МБ, A725). Итого +70 МБ драйверов в APK. В dex — пресеты `DRIVER_ADRENO_8XX`, `DRIVER_EXPERIMENTAL_A725`, `DRIVER_IMPORTED`, ярлыки `Vauzi710`, `ExperimentalA725`, `Adreno8xx`, cvar `Video.VulkanDriver`.
- **Манифест**: `com.sega.sonicunr` (app «UnleashedRecomp»), minSdk 29, target 34. Активити: `org.libsdl.app.SDLActivity` + `ModSettingsActivity` + `ModManagerActivity` + `LauncherActivity` (main). Игра **не** в отдельном процессе (в отличие от Halo 3/XHYN). Права: VIBRATE, INTERNET, REQUEST_INSTALL_PACKAGES. Подпись v2.
- **Лаунчер (ключи dex)**: `launcher_play`, `launcher_install_game`, `launcher_game_files`, `launcher_chip_game_ready/game_missing/staged`, `launcher_chip_dlc`, `launcher_recheck`, `launcher_quick_files`, `launcher_graphics`, `launcher_render_mode`, `launcher_force_bc`, `launcher_show_fps`, `launcher_show_profiler`, `launcher_gfx_capture`, `launcher_controls`, `launcher_edit_layout`, `launcher_touch_policy`, `launcher_touch_camera`, `launcher_mods`, `launcher_install_mod`, `launcher_manage_mods`, `launcher_driver/_builtin/_folder/_installed/_pending/_recovery`, `launcher_import_driver`, `launcher_updates`, `launcher_localization`, `launcher_skip_intro`, `launcher_open_files/_saves/_logs`, `launcher_validation`, `chooseStorage`/`copyStorage` (перенос данных). Служебные файлы: `turnip/last_imported_driver.txt`, `turnip/vk_layer_settings.txt`, `turnip/vulkan_startup_state.txt`. Обновления: дергает `api.github.com/repos/SansNope/UnleashedRecomp-Android/releases/latest`.

### 2. NFSMW (Need for Speed: Most Wanted) — `victorgbd/NFSMW-Recompiled-Mobile` v0.5.11, 157 730 з., 122 МБ — «эталон» связки ReX + adrenotools

- **.so**: `librexruntime.so` 9,1 МБ (ReX-рантайм), `librexgpu-xenos.so` 4,65 МБ (Xenos→Vulkan), 6× `libmain*.so` по 42,6 МБ (USA/PAL-DE/EN/IT/JPN-регионы — выбор региона в лаунчере), `libSDL3.so` 1,8 МБ, `libc++_shared.so`, 4 hook-либы (`libmain_hook`, `libhook_impl`, `libfile_redirect_hook`, `libgsl_alloc_hook`).
- **Манифест**: `io.github.nfsmwrecomp`, minSdk **26**, target 35. `SetupActivity` (main) + `GameActivity` в **процессе `:juego`** + `EditorTactilActivity` + `ServidorLanService` (LAN-мультиплеер, foreground service). Права: MANAGE_EXTERNAL_STORAGE, FOREGROUND_SERVICE, POST_NOTIFICATIONS, Wi-Fi multicast и т.д. Game mode config (`android.game_mode_config`).
- **Драйверы (dex)**: класс `Drivers`/`Drivers$Driver`, группы `grupoDrivers`, импорт `importar_driver`, удаление `borrar_driver`, `driver_sistema` / `driver_importado`, `esTurnip`, `libvulkan_freedreno.so`; ошибки `error_driver_carpeta/meta/mover/sin_so` — т.е. валидация `meta.json` и `.so` внутри ZIP. Передача в рантайм — **аргументами нативного запуска**: `--android_gpu_driver_dir=`, `--android_gpu_driver_name=` (это cvar-ы ReX).
- **ReX-рантайм (строки `librexruntime.so`)**: символы `adrenotools_open_libvulkan`, `adrenotools_import_user_mem`, `adrenotools_mem_cpu_map/gpu_allocate`, `adrenotools_set_turbo`, `adrenotools_validate_gpu_mapping`, `_ZN14HookImplParamsC2EiPKcS1_S1_S1_S1_P23adrenotools_gpu_mapping`; диагностика «Vulkan: driver propio cargado con adrenotools: {}{}» / «Vulkan: adrenotools no pudo cargar … Se usa el driver del sistema». Cvar-ы (описания прямо в бинарнике): `android_gpu_driver_dir` («folder holding a custom Vulkan driver (app internal storage)»), `android_gpu_driver_name` («custom Vulkan driver .so name (e.g. Turnip). Empty = system driver»), `android_native_lib_dir` («the app's nativeLibraryDir, where the adrenotools hooks live»), `android_tmp_dir` («writable folder adrenotools needs on Android 9 and older»), `android_turnip_env` («Mesa environment variables for a Turnip driver, VAR=value separated by '~'»), `android_turnip_debug` (TU_DEBUG passthrough: noubwc, sysmem…), `android_gpu_turbo` (KGSL power control), + `REX_APP_FOLDER`, `REX_LOG_LEVEL`, `REXGLUE_DUMP_XEX_IMAGE_DIR`.
- **Лаунчер**: языки интерфейса (de/en/es/fr/it/ja/ko/pl/pt — выбор языка игры), `limiteFps`/`nativeFps`, разрешение, шейдерные опции, тач-редактор (`EditorTactilActivity`, `menus.txt`), экспорт в папку, LAN-сервер. Испанский UI.

### 3. Skate 3 — `Buku313/Skate3-Mobile` v2.1.0, 100 582 з., 38 МБ (в каталоге единственный с явным `vulkan: true` в требованиях)

- **.so**: `libskate3.so` 77,7 МБ, `librexruntime.so` 20,7 МБ (самый свежий ReX, «skate3-pr123 … rexglue-sdk»), `libc++_shared.so` 1,3 МБ, `libhook_impl.so` 39 КБ, `libmain_hook.so`. `libSDL3` вкомпилирован в рантайм. Пути сборки раскрывают, что ReXGlue подключается вендором: `app/third_party/rexglue-sdk/src/…` (audio/sdl, input/mnk, core/cvar, filesystem_android, disc_image_device…).
- **Манифест**: `chat.buku.skate3`, minSdk 33, target 35, подпись v2. `LauncherActivity` (main) + `Skate3Activity`; meta-data `SDL_ENV.SDL_ORIENTATIONS`. Права: BLUETOOTH_CONNECT, VIBRATE, INTERNET, REQUEST_INSTALL_PACKAGES.
- **Драйверы**: класс `CustomGpuDriver` + `CustomGpuDriver$Driver`; статус `CUSTOM GPU DRIVER ACTIVE`; пункты «System Driver» / «Custom driver»; жёсткая валидация ZIP: ровно один `meta.json`, «driver package schema is not supported» (проверка `schemaVersion`/`libraryName`/`minApi`/`packageVersion` — ADPKG), запрет path traversal, лимит размера/числа файлов, дублей, пустых файлов; «Turnip drivers can only be enabled on Snapdragon / Adreno devices»; «This driver requires Android API …»; файл состояния `.skate3-driver.json`. Передача в рантайм: `nativeSetenv` + env `SKATE3_VULKAN_DRIVER_DIR` / `SKATE3_VULKAN_DRIVER_NAME` (запасной путь `REQUEST_GPU_DRIVER`). В `librexruntime.so` — «Custom Vulkan driver file is unavailable; falling back to the system driver», «Custom Vulkan driver loader failed; falling back…», токен `MesaTurnip`.
- Обновления/моды: `api.github.com/repos/Buku313/Skate3-Mobile/releases`, каталог модов `raw.githubusercontent.com/Buku313/Skate3-Mobile/main/docs/mods/catalog.json`.

### 4. XHYN IV (GTA IV/EFLC) — `XHYN-PH/XHYN-IV-recomp` (форк LibertyRecomp), 75 965 з., 67 МБ — самый богатый драйверный UX

- **.so**: `libmain.so` 44,2 МБ, `librexgpu-gta4-native.so` 29,6 МБ, `librexruntime.so` 8,9 МБ, `librexgpu-xenos.so` 4,5 МБ, `libvulkan.so` 246 КБ (вендор-прокси Vulkan!), `libSDL3.so` 1,6 МБ, `libliberty_install.so` 240 КБ, `libc11_threads_compat.so`, `libc++_shared.so`, hook-стек.
- **Манифест**: `com.xhyn.ivrecomp` (app «XHYN IV», но классы `com.libertyrecomp.*`), minSdk 29, target 35, **подпись v1+v2+v3**. `LauncherActivity` (main) + `LibertyActivity` в **процессе `:game`** + `TouchEditorActivity`. SDL-тюнинг через meta-data: `SDL_ENV.SDL_ORIENTATIONS`, `SDL_ENABLE_SCREEN_KEYBOARD=0`, `SDL_JOYSTICK_HIDAPI=0`. Game mode config.
- **Драйверная подсистема** (классы `BundledDrivers`, `DriverPackages`, `DriverPolicy`, `DriverBridge`, `TurnipSettingsUi`, `MobileSettingsUi`, `TouchViewport`, `ControllerTestUi`): **бандл 6 ZIP-драйверов в `assets/drivers/`** — `turnip-r6.zip` (Turnip 26.3.0-R6, StevenMXZ, Vulkan 1.4.359, minApi 28, «Turnip for a7xx/a6xx»), `Turnip-710-720-722-v4.3.zip` (Vauzi, Mesa 27.0.0 / Vulkan 1.4.363, для Adreno 710/720/722 — низший 7-Gen), `ESMERINGHOY-27.0.0-devel-A7XX-A8XX.zip` (своя source-built сборка Mesa f28352d117 с патчами для A7XX/A8XX, gralloc/UBWC/CCU-тюнинг; SOURCE.json перечисляет upstream'и: `StevenMXZ/Adreno-Tools-Drivers` (скрипты fix_gralloc_flushall.py, apply_a8xx_gpus.py, apply_a7xx_gen1_quirks.py…), `WinNative-Emu/Drivers`), `panvk-rc3.zip` (**PanVK** для Mali: `libvulkan_panfrost.so`, panvk-kbase, профиль g615-v11-csf, Mesa 26.3.0-devel, minApi 35, + MANIFEST.json/VALIDATION.json/runtime-feature-matrix.json — это порт проекта panvk-kbase-android), `radv-xclipse-1.6.zip` и `1.8.zip` (**RADV** для Samsung Xclipse от JimVulkan, `vulkan.radeon.so`, minApi 34). Плюс `assets/drivers/licenses/` (Mesa/GPL/MIT/NOTICE — лицензионная гигиена) и `xhyn-bundled-provenance.json` — машиночитаемая карточка происхождения каждого бандла: URL релиза, sha256 zip и файлов внутри, minApi, mesa-коммит, credits.
- **UX/надёжность**: «System / Bundled / Imported», импорт своего ZIP (`importZip`, `addDriver`: «no driver library (.so) in the zip», «several .so files and no meta.json saying which is the driver», «Driver archive integrity check failed», «Driver archive exceeds its size limit», запрет symlink'ов и path traversal), запрет менять драйвер при запущенной игре («Quit the game before changing drivers»), **last-working-driver** (`LibertyRecomp/last-working-driver.properties`, «Could not retain the last observed working driver», recovery), «Driver requires a newer Android version» (minApi из meta.json), GPU-допуск по regex: `.*adreno\D*[678]\d{2}\b.*`, `.*xclipse\D*(530|540|550|920|940|950|960)\b.*`, чтение `/sys/class/kgsl/kgsl-3d0/gpu_model` и `gpubusy`; «This bundled PanVK package does not admit this GPU», «Bundled Turnip for admitted Adreno GPUs; System otherwise». Отдельная **Advanced Turnip**-панель (`TurnipSettingsUi`, `LibertyRecomp/turnip-options.toml`, «Advanced Turnip options»): число воркеров шейдерного компайлера, лимит и layout дискового шейдер-кеша (`MESA_DISK_CACHE_*`, `MESA_SHADER_CACHE_MAX_SIZE`, `MESA_SHADER_CACHE_DISABLE/SINGLE_FILE/MULTI_FILE`), TU_DEBUG.
- Игровые файлы: импорт **папкой** («Choose the folder containing default.xex, or its parent containing game and optionally dlc») с recovery-копией заменённых файлов (`folder-import-recovery`), валидированная копия. Тач-редактор (`TouchEditorActivity`, `touch-defaults.json`, `touch-viewport.toml`), пресеты для Xbox-геймпадов (`xbox-defaults.json`), кнопки/шрифты для PS3/PS4/PS5/Switch/Steam (`assets/Resources/button_prompts/*`), FPS-оверлей («%.1f FPS»), лог последнего запуска (`last_launch.txt`: устройство, GPU, драйвер), crash-репорт.

### 5. Halo 3 — `summers-aaron/halo-3` v0.13.2, 18 425 з., 50 МБ

- **.so**: `libhalo3.so` 20,2 МБ + `libhalo3_settings.so` 343 КБ (настройки вынесены в отдельную либу — удобно для лаунчера). Без ReX (свой рантайм).
- **Манифест**: `io.github.summers_aaron.halo3`, minSdk 28, target 35, **v1+v2+v3**. Активити: `Halo3LauncherActivity` (main) + `Halo3GameActivity` в **процессе `:game`** + `InstallResultActivity`; сервис `PrewarmService` в процессе `:prewarm` (прогрев JIT/шейдеров); shortcuts XML. Права: INTERNET, REQUEST_INSTALL_PACKAGES.
- Лаунчер: скачивание и установка **shader-паков** через Android PackageInstaller («Choose a Halo 3 shader pack or check for a game data update», валидация заголовка/чанков, «Launcher shader optimization completed»), `halo3.ini` (UTF-8), свои настройки отображения (`DisplayResolutions`). Драйверного выбора **нет** — работает на системном драйвере.

### 6. Naruto x Boruto: Ultimate Ninja Storm Connections — `Masterllgod/naruto-x-boruto-connections-port-nativo` v0.6.37, 155 169 з., 28,5 МБ

- **.so**: `libconnections.so` 43,0 МБ, `libffmpeg.so` 963 КБ (видео), hook-стек (`libhook_impl` 273 КБ, `libmain_hook`, `libfile_redirect_hook`, `libgsl_alloc_hook`). Порт закрытый (репозиторий без исходников, 410 КБ).
- **Манифест**: `com.naruto.storm4conn`, minSdk 30, target 35. `LauncherActivity` (main) + `NarutoActivity` в **процессе `:game`** + `ControllerMapActivity`. Права: MANAGE_EXTERNAL_STORAGE, VIBRATE, INTERNET, REQUEST_INSTALL_PACKAGES.
- **Драйверы**: UI на португальском: «Driver da GPU», «+ Importar driver (.zip do AdrenoTools)», «um driver do AdrenoTools (falta o meta.json ou o .so)», «Remover driver», «O jogo fechou com o driver… Voltar para o driver do sistema?» — то есть снова ADPKG-импорт + откат на системный. Передача в движок через SDL-hint-подобные env: `NARUTO_GPU_DRIVER_DIR`, `NARUTO_GPU_DRIVER_LIBRARY`.
- Графика: внутренний рендер 640×360, апскейл 2x/3x/4x, FXAA/FSR/резкость, 30/60 FPS, geometry shader toggle, save-100%, бэкапы сейвов.

---

## (в) Спецификация `recompa.json` — как порты публикуются в Recompa

Официальные документы: JSON-Schema `https://recompa.app/schema/recompa.json`, human-гайд `https://recompa.app/sdk/`, agent-инструкция `https://recompa.app/recompa-agent.md` (для AI-агентов, которым авторы портов делегируют публикацию). Ниже — выжимка схемы и правил.

### Как порт попадает в каталог (механика, не JSON)

1. GitHub-репозиторий имеет **топик `recompa`** (это единственный триггер).
2. Последний GitHub **release** содержит APK (или ZIP с APK внутри) и файл `recompa.json`:
   - как **release asset с именем ровно `recompa.json`** (предпочтительно — можно обновить без пересборки APK), **или**
   - **внутри APK** по пути `assets/recompa.json` (в Android-проекте: `app/src/main/assets/recompa.json`).
3. Recompa сканирует каждые несколько часов; модератор одобряет; дальше каждый новый релиз подхватывается автоматически. Описание и «нужные файлы» берутся из `recompa.json` последнего релиза.
4. **Запрещено** в релизе и репо: любые игровые/копирайтные файлы — `.iso .z64 .n64 .v64 .sfc .smc .xex .xiso .wbfs .rvz .nsp .xci .cia .3ds .chd .cso` (репо с ними отклоняют).
5. **`asset_pattern`**: regex по именам ассетов релиза, выбирающий APK, когда файлов несколько (несколько ABI-вариантов — один паттерн на все, Recompa выберет по устройству). Примеры из каталога: `(?i)\.apk$`.
6. **Подпись**: Recompa доверяет первому увиденному ключу порта и **предупреждает игроков при смене ключа**. Каждый релиз — одним release-ключом; debug-подпись публиковать нельзя. По факту в каталоге: у XHYN-IV и Halo 3 — JAR+v2+v3; у Skate3/Unleashed/NFSMW — v2; у Recompa есть SHA-256 подписанта каждого порта в каталоге.
7. Badge в README: `[![Available on Recompa](https://recompa.app/badge-en.svg)](https://recompa.app/port/<port-id>/)`.
8. Опциональная библиотека **`recompa-sdk`** (`com.github.kalasyan:recompa-sdk:0.1.0` через JitPack, Apache-2.0, minSdk 24, без зависимостей): Recompa сам передаёт порту проверенные файлы игрока — интентами и `content://` URI, без файлового пикера: (a) при открытии порта — extras `extra.PORT_ID/RECOMPA_VERSION/ASSETS` + ClipData + read-permission; (b) по кнопке «Pick with Recompa» — контракт `action.PICK_ASSET` в пакет `io.github.kalasyan.recompa`. Recompa шлёт файлы только приложениям, подписанным известным ключом, и только файлы с хешами из каталога. Без SDK всё работает через `delivery.mode` (`in_app_picker` / `shared_folder` / `intent`).

### Поля `recompa.json` (UTF-8, ≤256 КБ, `additionalProperties: false`)

| Поле | Обяз. | Смысл |
|---|---|---|
| `$schema` | — | `https://recompa.app/schema/recompa.json` |
| `format` | **да** | всегда `1` |
| `kind` | — | `port` (по умолчанию) / `collection` / `emulator` / `port-builder` |
| `name` | — | имя порта (defaults: имя игры) |
| `game` | **да*** | полное имя оригинальной игры |
| `sort_name` | — | ключ сортировки, если по `game` он неверный |
| `original_platform` | **да*** | id платформы каталога: `xbox360`, `n64`, `ps2`, `switch`, `pc`… (полный список — `platforms[]` из index.json) |
| `type` | **да*** | `recomp` / `decomp` / `source-port` / `emulator` |
| `upstream` | — | URL исходного проекта порта |
| `license` | — | SPDX-id лицензии порта |
| `description` | — | 1–2 предложения для игроков, любой язык (Recompa переводит), без Markdown |
| `genres` | — | enum: action adventure platform shooter rpg fighting racing sports strategy simulation puzzle horror arcade music (иначе берутся из IGDB) |
| `dual_screen` | — | использует ли второй экран двухэкранных консолей (AYN Thor и т.п.) |
| `asset_pattern` | — | regex для выбора APK среди ассетов релиза |
| `systems` | для emulator/port-builder | id поддерживаемых платформ |
| `games` | для collection | ≥2 игр: `{id, name, original_platform, assets[], dual_screen, art{}}` |
| `developer` | — | кто делает (для emulator/port-builder) |
| `steam` / `gog_id` / `gog_build` / `epic` | — | привязка к магазину: `{appid, installdir, branch, depots}` / GOG id / build id / Epic title |

\* обязательны для `kind: port` (дефолт). Для `collection` — `games` + `type`; для `emulator`/`port-builder` — `systems`.

### `assets[]` — файлы, которые игрок должен предоставить

| Поле | Смысл |
|---|---|
| `id` | `[a-z0-9_-]+`, уникален (именно его спрашивает recompa-sdk) |
| `label` | что просят у игрока, напр. «Silent Hill: Downpour (Xbox 360, .iso)» |
| `accepted[]` | точные принимаемые дампы: `{sha1 (40 hex), label, format}` — Recompa принимает **только** файлы с этими SHA-1 (не выдумывать) |
| `convert_from` | N64: `["v64","n64"]` — можно побайт-свапнуть до `.z64` |
| `strip_copier_header` | SNES: отбросить 512-байтный copier-header перед проверкой |
| `zip_ok` | можно ли брать из ZIP (default true) |
| `manual` | `true` — настройка вручную (целая папка, Steam): показывается только `instructions_md` |
| `optional` | дополнения (DLC, видео) — не блокируют готовность |
| `delivery` | `{"mode":"in_app_picker"}` — порт открывает системный пикер / `{"mode":"shared_folder","path":"/sdcard/MyPort","filename":"rom.z64"}` — Recompa копирует в папку порта / `{"mode":"intent"}` — шарится интентом |
| `instructions_md` | короткий Markdown с инструкцией |
| `romm_search` | что искать на RomM-сервере игрока, когда по имени ищется не то |
| `pc_files` | PC-игры: какие файлы установки (Steam/GOG/Epic) нужны порту — `include`/`required` (глобы `**`/`*`), `build` (windows/linux/any), `root_marker`, `as` (folder|zip) |

**Запрещено указывать** в файле: `id`, `package`, `signer_sha256`, `abi`, `min_sdk`, `verified`, `official`, `hidden`, `channel`, `repo` — их Recompa читает из APK или назначает сам.

### Публикация в CI

```yaml
- uses: softprops/action-gh-release@v2
  with:
    files: |
      app/build/outputs/apk/release/*.apk
      recompa.json
```
или `gh release upload <tag> recompa.json`; либо `app/src/main/assets/recompa.json` внутри APK. Проверка: `pipx run check-jsonschema --schemafile https://recompa.app/schema/recompa.json recompa.json`.

### Примеры из реальных релизов (проверено)

- `batinium/gta-stories-recompiled` v0.3.3 (release asset `recompa.json`): PS2 `port`, `type: recomp`, `assets[0]` = `disc`, `manual: true`, `zip_ok: false`, `delivery in_app_picker`, `accepted` — два USA-дампа с sha1, `sort_name`, `upstream` gothamor/gta-vcs-recomp, `license: GPL-3.0-only`.
- `PotatoRecomp/B4S-Android` v1.2.1: PS4-порт, `asset_pattern: "(?i)^b4s-.*-android-arm64\.apk$"` (в релизе 4 APK — 2 игры × 2 ABI), `accepted: []` + `manual: true` (пкг-файлы на устройстве), очень подробный `instructions_md`.
- Пример для X360 (шаблон под Silent Hill: Downpour): `original_platform: "xbox360"`, `type: "recomp"`, `upstream` — ReXGlue/порт-репо, `assets[0]` = `{id:"game", label:"Silent Hill: Downpour (Xbox 360, .iso или папка с Default.xex)", accepted:[{sha1…}], zip_ok:false, manual:true, delivery:{mode:"in_app_picker"}}` — именно так оформлены X360-порты каталога (папка/ISO с Default.xex, DLC вторым ассетом `dlc`).
- В самих разобранных X360-APK `assets/recompa.json` **не вшит**, и в их релизах ассета тоже нет — каталог хранит их метаданные сам (модерация через админ-панель `tools/catalog`); для новых портов путь «topic recompa + release asset» — основной.---

## (г) Выводы

### г.1. Стандарт де-факто лаунчера зрелого X360-порта

Сводка по 6 разобранным + README LibertyRecomp (эталонный X360-порт, 242 тыс. загрузок):

1. **Две активити и два процесса.** `LauncherActivity` (main, UI на Java/Kotlin) + игровая `GameActivity`/`NarutoActivity`/`LibertyActivity`/`SDLActivity` с `android:process=":game"` (или `:juego`) — краш/ANR игры не убивает лаунчер; `configChanges` гасит пересоздание; лаунчер запрещает смену драйвера/импорт при запущенной игре («Quit the game before changing drivers»). Дополнительно: `TouchEditorActivity` (XHYN, NFSMW), `ControllerMapActivity`/`ControllerTestUi` (Naruto, XHYN), `ModSettingsActivity`/`ModManagerActivity` (Unleashed), `PrewarmService` в `:prewarm` для прогрева (Halo 3), `ServidorLanService` для LAN (NFSMW).
2. **Экран статуса + установка игровых файлов.** Чипы статуса (`game_missing` / `game_ready` / `staged` / `dlc`), выбор источника: ISO/папка с `Default.xex` (+`dlc`), перенос/копирование хранилища (`chooseStorage`/`copyStorage` в Unleashed; у XHYN — импорт папкой с recovery-копией заменённых файлов `folder-import-recovery`), «recheck»/валидация, логи последнего запуска с GPU/драйвером (`last_launch.txt`, `last-working-driver.properties`).
3. **Графика.** Render mode, внутреннее разрешение + апскейл (Naruto: 640×360 ×2/3/4), FXAA/FSR/резкость, force BC (текстуры BC1-3), FPS-лимит 30/60, показ FPS/profiler, gfx-capture, переключатель шейдер-паков (Halo 3 — скачивание через PackageInstaller), пресеты под GPU.
4. **Тач и геймпады.** Визуальный редактор раскладки с сохранением в JSON (`touch-defaults.json`, `touch-viewport.toml`), политика тача (кто получает события), пресеты кнопок под PS/Xbox/Switch/Steam-промпты, тест контроллера, DeX-режим, game_mode_config в манифесте.
5. **Моды и язык.** Каталог модов (у Skate3 — JSON-каталог из GitHub Pages репозитория), install/manage mods; мультиязычный UI и выбор языка игры/субтитров (NFSMW — 9 языков; Unleashed — localization-раздел).
6. **Самообновление.** Проверка `api.github.com/repos/<repo>/releases/latest`, скачивание APK + запуск PackageInstaller (право REQUEST_INSTALL_PACKAGES есть у 5 из 6 портов), changelog, «все версии».
7. **Подпись и целостность.** Релизная подпись (v2/v3) одним ключом — обязательное требование Recompa; в APK-бандлах драйверов XHYN даже лежат LICENSES всех драйверов.

Минимальный «нормальный лаунчер» по этим меркам: статус игры + Play, графика (разрешение/FPS/BC), тач-редактор, драйверы (System/Bundled/Import ZIP + откат), обновление из GitHub, логи. Для публикации в Recompa — плюс топик `recompa` и `recompa.json` в релизе.

### г.2. Как сделаны кастомные Vulkan-драйверы (Turnip / PanVK / свой ZIP)

**Архитектура (общая для ReX-портов):**

- Рантайм ReXGlue (`librexruntime.so`) линкует **libadrenotools** (bylaws, `libadrenotools-libvulkan`): символы `adrenotools_open_libvulkan`, `adrenotools_import_user_mem`, `adrenotools_mem_cpu_map/gpu_allocate`, `adrenotools_set_turbo`, `adrenotools_validate_gpu_mapping`. Прокси-`libvulkan.so` в APK (XHYN) + hook-библиотеки (`libmain_hook`, `libhook_impl`, `libgsl_alloc_hook`, `libfile_redirect_hook`) подменяют gralloc/GSL-аллокации, чтобы драйвер вне vendor-раздела мог работать с буферами.
- Вход в рантайм — **cvar-параметры** (NFSMW передаёт их аргументами `--android_gpu_driver_dir=… --android_gpu_driver_name=…`, Skate3 — env `SKATE3_VULKAN_DRIVER_DIR/NAME` через `nativeSetenv`, Naruto — env `NARUTO_GPU_DRIVER_DIR/LIBRARY`; в ReX это одно и то же — cvars `android_gpu_driver_dir`, `android_gpu_driver_name`):
  - `android_gpu_driver_dir` — папка в внутреннем хранилище приложения с распакованным драйвером;
  - `android_gpu_driver_name` — имя `.so` (например `libvulkan_freedreno.so`); пусто = системный драйвер;
  - `android_native_lib_dir` — `applicationInfo.nativeLibraryDir`, «где живут adrenotools-хуки»;
  - `android_tmp_dir` — writable-папка, нужна adrenotools на Android ≤9;
  - `android_turnip_env` — проброс Mesa-переменных (`VAR=value~VAR2=value2`, `+` = запятая);
  - `android_turnip_debug` — `TU_DEBUG` (noubwc, sysmem…);
  - `android_gpu_turbo` — KGSL turbo / отключение power control (осторожно, «slower on Snapdragon 8 Elite»).
  - Прочие: `REX_APP_FOLDER`, `REX_LOG_LEVEL`, `REXGLUE_DUMP_XEX_IMAGE_DIR`.
- Fallback-логика обязательна: не загрузился кастомный → системный; связка не осилила Vulkan 1.2 → системный + запись в лог; «last working driver» запоминается и восстанавливается (XHYN). LibertyRecomp: «когда бандл-Turnip не тянет GPU, падаем на системный, если у него Vulkan 1.2».

**Формат драйверного пакета (де-факто стандарт — AdrenoTools/ADPKG):**

ZIP с ровно одним `meta.json` + библиотека:

```json
{
  "schemaVersion": 1,
  "name": "Turnip v26.3.0-R6",
  "author": "StevenMXZ",
  "vendor": "Mesa",
  "driverVersion": "Vulkan 1.4.359",
  "minApi": 28,
  "libraryName": "libvulkan_freedreno.so",
  "packageVersion": "7"
}
```

Плюс опционально `SOURCE.json` (mesa-репо+коммит, NDK, патчи, sha256 всех файлов — для воспроизводимости), `SHA256SUMS.txt`, `NOTICE.txt`/лицензии. Несколько `.so` без meta.json → пакет отклоняется. Зрелые импортёры проверяют: ровно один meta.json, отсутствие path traversal («../»), symlink'ов, дублей, лимит размера/числа файлов, `minApi` против Android устройства, валидный `libraryName`, принадлежность `.so`.

**Репозитории драйверов, которые реально используют порты:**

| Репозиторий | Что даёт | Кто бандлит |
|---|---|---|
| `K11MCH1/AdrenoToolsDrivers` (5,2 тыс.★) | канонический архив ADPKG-Turnip для эмуляторов (Skyline/Strato/Vita3K/Yuzu); формат meta.json, который валидируют Skate3/Naruto/NFSMW/XHYN | импорт «.zip от AdrenoTools» в 4 из 6 портов |
| `StevenMXZ/Adreno-Tools-Drivers` (бывш. `freedreno_turnip-CI`, 1,5 тыс.★) | скрипты сборки Turnip из Mesa как adrenotools-пакета; готовые релизы «Turnip R6» (Mesa 26.3.0, Vulkan 1.4.359, a6xx/a7xx) | бандл в XHYN (`turnip-r6.zip`) и LibertyRecomp («bundled Turnip build is StevenMXZ's 26.3.0-R6») |
| `Vauzi-17/710` (176★) | Turnip для Adreno 710/720/722 (Gen1/Gen2 low/mid), Mesa 27.0, Vulkan 1.4.363 | `Turnip-710-720-722-v4.3.zip` в XHYN, `vulkan.vauzi710_v2_7.so` в Unleashed |
| `JimVulkan/radv-xclipse` (126★) | RADV для Samsung Xclipse (S920/S940/Xclipse 530…), `vulkan.radeon.so`, minApi 34 | `radv-xclipse-1.6/1.8.zip` в XHYN |
| `panvk-kbase-android` (проект panvk-kbase) | PanVK на mali_kbase для Mali-G615+ (CSF, panArch 11), `libvulkan_panfrost.so`, Mesa 26.3.0-devel, minApi 35, с MANIFEST/VALIDATION/runtime-feature-matrix | `panvk-rc3.zip` в XHYN |
| `bylaws/libadrenotools` | сама библиотека загрузки драйвера | линкуется в `librexruntime.so` ReX |
| `WinNative-Emu/Drivers` | Android-рецепты/стабильный IMapper-backend (упомянут в SOURCE.json ESMERINGHOY) | наработки XHYN |
| Собственные сборки порта | XHYN «ESMERINGHOY 27.0.0-devel A7XX/A8XX» (Mesa f28352d117 + патчи gralloc/UBWC/CCU/bandwidth под A7XX/A8XX, NDK r29); Unleashed — 4 пресета под A725/A732/A8xx с gralloc/wfm/ccu-тюнингом | бандлы в APK |

**Версии Turnip и поколения Adreno (практика каталога):**

- Adreno 6xx (Vulkan 1.1 на стоке) — Turnip R6 (26.3.0) и свежие 27.0.0-devel; часто единственный способ получить Vulkan 1.2/1.3, нужный рендереру.
- Adreno 7-Gen1/2 (710/720/722) — отдельные сборки Vauzi (minApi 28, launcher minApi 29).
- Adreno 7-Gen3/4 (725/730/732/740…) — 26.x-сборки с UBWC/CCU-тюнингом (пресеты Unleashed, ESMERINGHOY).
- Adreno 8xx (810/825/830/840) — нужны 26.3+/gralloc-фиксы; Unleashed везёт `mesa26_3_gralloc_a8xx`; LibertyRecomp прямо пишет: «bundled Turnip не поддерживает 8xx — импортируйте Gen8-сборку из эмуляторных репозиториев».
- Mali (Immortalis/G710/G615…) — Turnip неприменим; системный драйвер, либо PanVK-бандлы (XHYN panvk-rc3, minApi 35) и форки вроде `prollynotzjay/LibertyRecompAndroidMaliVer`.
- Samsung Xclipse — RADV-бандлы JimVulkan (minApi 34).

**GPU-детект:** regex по строке GPU (`adreno\D*[678]\d{2}`, `xclipse\D*(530|540|550|920|940|950|960)`), чтение `/sys/class/kgsl/kgsl-3d0/gpu_model` и `gpubusy`, `Build.SOC_MODEL/SOC_MANUFACTURER`; «admission» — бандл разрешён только «допущенным» GPU, иначе системный драйвер; у бандлов с `deviceGameplayValidated: false` это явно помечено в provenance-файле.

### г.3. Практические рекомендации для порта Silent Hill: Downpour (ReXGlue)

1. Структура: `LauncherActivity` + `GameActivity` c `android:process=":game"`, `screenOrientation=landscape`, широкие `configChanges`, `game_mode_config`; права: INTERNET, VIBRATE, REQUEST_INSTALL_PACKAGES (самообновление), BLUETOOTH_CONNECT (геймпады); подпись одним release-ключом (v2+v3).
2. Лаунчер: статус игры (чипы), импорт ISO **и** папки с `Default.xex` (+`dlc` как optional-ассет) с recovery-копией; графика (разрешение, force BC, FPS-лимит, шейдер-кеш-статус); тач-редактор с JSON-пресетами; выбор языка/субтитров; логи + `last_launch.txt` (устройство/GPU/драйвер); обновление через GitHub Releases API.
3. Драйверы: `System` + `Bundled` (2–3 Turnip: R6 для a6xx/a7xx, Vauzi 710-класс, gralloc-a8xx; PanVK/RADV — только если готовы их валидировать) + `Import ZIP` в ADPKG-формате с полной валидацией (meta.json, minApi, libraryName, path traversal, symlink, size cap); GPU-admission по regex + kgsl-детект; запрет смены при запущенной игре; «last working driver» с автооткатом; Advanced-панель Turnip (TU_DEBUG, MESA_DISK_CACHE, воркеры компиляции шейдеров); передавайте в ReX cvars `android_gpu_driver_dir`/`android_gpu_driver_name`/`android_native_lib_dir`/`android_tmp_dir`.
4. В APK держите `assets/recompa.json` и/или кладите его в каждый release; topic `recompa` на репо; в `recompa.json`: `original_platform: "xbox360"`, `type: "recomp"`, `upstream: https://github.com/rexglue/rexglue-sdk`, `assets` — `game` (iso/xex-папка, `manual: true`, `zip_ok: false`) и `dlc` (optional); в CI — `softprops/action-gh-release` с `recompa.json` рядом с APK. Опционально — `com.github.kalasyan:recompa-sdk:0.1.0`, чтобы Recompa сам передавал проверенные файлы.
