# Render below 1x (draw_resolution_percent) — SHD port policy

Single source of truth: include/rex/graphics/util/downscale.h
  downscale::TargetDownscaled(w,h)  — only large targets (>=1152x640) are rendered scaled;
                                      small simulation/feedback targets stay at guest size.
  downscale::ScaledSize(side,pct)   — ceil(side*pct/100) aligned UP to 8 (resolve alignment).
  downscale::ForTarget(w,h,pct)     — Mapping {scaled, fx, fy, width, height}; fx = scaled/guest.
  downscale::ScaleRect(...)         — rectangle mapping with aligned far edges.

Call sites (all go through the header):
  - pipeline/texture/cache.cpp  : scaled_resolve flag (TargetDownscaled) + DownscaleCeil (ScaledSize)
  - util/draw.cpp GetResolveInfo : resolve rect scaling only for downscaled targets
  - vulkan/command_processor.cpp : viewport/scissor fractions + RIT/discard draw area (framebuffer size!)
  - pipeline/render_target/cache.cpp : transfer cutout bounds

History (why): at <100% the whole picture turned into "mush" on the title screen (rain/ripple
feedback targets 512x512 float etc. resampled) and edge stripes on gameplay (unaligned sizes
308x308/154x154). Fixed by: aligned sizes + large-targets-only policy + per-target fractions.
Bonfire 0208 (downscaled RT stripe fix) also applied.

## Dynamic resolution (Bonfire 0216 DRS + 0212 thread cores) — 0.2.9
- souls_drs_min_percent (0=off; launcher: 50), souls_drs_budget_ms (launcher: 30 for 30 FPS, 15 for
  60), souls_drs_test_sweep_s (test). Steps 50/55/70/75/90/95/100 of 1280x720, aligned by
  downscale::ScaledSize; SetDrawResolutionPercent live + RequestDrsClear. All steps verified
  clean on the title screen (55% fixed included).
- Launcher "Графика": only "Целевой FPS" (30 default / 60). draw_downscale_min_target_* default
  640x360 (bloom buffers scaled; rain/ripple sims at 512x512 and below stay 1x).
- CLI11 keeps the FIRST occurrence of a repeated option (test hook args come after launcher args).
