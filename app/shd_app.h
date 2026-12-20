// Silent Hill: Downpour — Android port (ReXGlue, Bonfire-style driver path)
#pragma once

#include <cstdlib>
#include <filesystem>
#include <string>

#include <rex/cvar.h>
#include <rex/filesystem.h>
#include <rex/logging.h>
#include <rex/rex_app.h>
#include <rex/runtime.h>
#include <rex/system/kernel_state.h>

class ShdApp : public rex::ReXApp {
 public:
  using rex::ReXApp::ReXApp;

  static std::unique_ptr<rex::ui::WindowedApp> Create(
      rex::ui::WindowedAppContext& ctx) {
    return std::unique_ptr<ShdApp>(
        new ShdApp(ctx, "shd", PPCImageConfig));
  }

  void OnPostInitLogging() override {
    if (!rex::cvar::HasNonDefaultValue("gpu_plugin")) {
      rex::cvar::SetFlagByName("gpu_plugin", "xenos");
    }
  }

  // SHD_GAME_ROOT (set by GameActivity) — real path of the extracted game
  // (internal storage or the SD card's app folder); REX_APP_DIR carries the
  // rest: user data, caches and the --config toml.
  void OnConfigurePaths(rex::PathConfig& paths) override {
    const char* gameEnv = std::getenv("SHD_GAME_ROOT");
    std::error_code ec;
    if (gameEnv != nullptr && gameEnv[0] != '\0' &&
        std::filesystem::is_directory(std::filesystem::path(gameEnv), ec)) {
      paths.game_data_root = std::filesystem::path(gameEnv);
    }
    const char* appDirEnv = std::getenv("REX_APP_DIR");
    if (appDirEnv != nullptr && appDirEnv[0] != '\0') {
      std::filesystem::path appDir(appDirEnv);
      if (paths.game_data_root.empty()) {
        auto game = appDir / "games" / "downpour-game";
        if (std::filesystem::is_directory(game, ec)) {
          paths.game_data_root = game;
        }
      }
      auto cfg = appDir / "shd.toml";
      if (std::filesystem::exists(cfg, ec)) {
        paths.config_path = cfg;
      }
    }
    // fallbacks (dev): exe-relative game folder
    if (paths.game_data_root.empty()) {
      std::error_code ec;
      for (const char* name : {"game", "game_root"}) {
        const auto dir = rex::filesystem::GetExecutableFolder() / name;
        if (std::filesystem::is_directory(dir, ec)) {
          paths.game_data_root = dir;
          break;
        }
      }
    }
  }

  void OnPreLaunchModule() override {}
};
