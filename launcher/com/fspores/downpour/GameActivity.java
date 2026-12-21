package com.fspores.downpour;

import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import org.libsdl.app.SDLActivity;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import com.fspores.downpour.core.*;
import com.fspores.downpour.diag.*;
import com.fspores.downpour.drivers.*;
import com.fspores.downpour.ui.*;

/**
 * The game itself. Runs in the separate :game process (see manifest) so a
 * native crash never takes the launcher down.
 *
 * Driver + env recipe follows Bonfire exactly: everything BEFORE super.onCreate().
 */
public class GameActivity extends SDLActivity {

    private static final String TAG = "ShdGame";
    public static final String GAME_ID = "downpour";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Log.init(this);
        Log.i(TAG, "GameActivity onCreate, api " + Build.VERSION.SDK_INT
                + ", gpu " + DriverRepository.gpuModel());
        // Android 15+ edge-to-edge: pure black behind the surface and the letterbox, no light
        // system scrim over the game when the bars are swiped in.
        Ui.systemBars(this);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.BLACK));
        File appDir = getExternalFilesDir(null);
        // extracted game may live on the SD card — pass its real path to the runtime
        setEnv("SHD_GAME_ROOT", GameLocation.gameDir(this).getAbsolutePath());

        // --- env: must be set before any native library is loaded ---
        setEnv("REX_APP_DIR", appDir.getAbsolutePath());
        setEnv("REX_NATIVE_LIB_DIR", getApplicationInfo().nativeLibraryDir);
        setEnv("REX_ASYNC_SHADER_COMPILATION", CvarsStore.get(this, "async_shaders", true) ? "true" : "false");
        setEnv("SDL_POLL_SENTINEL", "0");

        // log file (rotated once per launch)
        File logs = new File(appDir, "logs");
        //noinspection ResultOfMethodCallIgnored
        logs.mkdirs();
        setEnv("REX_LOG_FILE", new File(logs, "shd_last.log").getAbsolutePath());

        // --- custom Vulkan driver (Turnip / RADV / PanVK / own ZIP) ---
        installCustomVulkanDriver(appDir);
        applyTurnipAutoEnv(appDir);
        CvarsStore.removeLegacyCvarsFile(this, appDir);

        super.onCreate(savedInstanceState);
        Ui.lightBars(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Log.i(TAG, "GameActivity created, api " + Build.VERSION.SDK_INT);
        if (CvarsStore.get(this, "fps_overlay", false)) setupFpsOverlay();
        boolean band = getIntent() != null && getIntent().getBooleanExtra("band_detect", false);
        if (band || CvarsStore.get(this, "band_detect", false)) startBandDetector(0);
    }

    /** BandDetector needs the SDL SurfaceView, which appears a moment after onCreate. */
    private void startBandDetector(int attempt) {
        if (!BandDetector.start(this)) {
            if (attempt < 20) new android.os.Handler(android.os.Looper.getMainLooper())
                    .postDelayed(() -> startBandDetector(attempt + 1), 500);
            else Log.e("Band", "no SurfaceView, detector not started", null);
        }
    }

    /** Current dynamic-resolution percent from the runtime (100 = full 720p). */
    public static native int nativeDrsPercent();

    /** Bonfire installCustomVulkanDriver: stage .so into filesDir/driver + env. */
    private void installCustomVulkanDriver(File appDir) {
        unsetEnv("REX_VULKAN_DRIVER_DIR");
        unsetEnv("REX_VULKAN_DRIVER_NAME");

        File internalDir = new File(getFilesDir(), "driver");
        File activeDir = new File(appDir, "driver");
        File failMarker = new File(activeDir, ".failed");
        if (failMarker.isFile()) {
            //noinspection ResultOfMethodCallIgnored
            failMarker.delete();
        }

        File[] candidates = activeDir.listFiles((d, n) -> !n.startsWith(".") && n.endsWith(".so"));
        if (candidates == null || candidates.length == 0) {
            Io.deleteRecursively(internalDir);
            Log.i(TAG, "Vulkan: системный драйвер");
            return;
        }

        String active = new DriverRepository(this).activeDriverName();
        String mainLib = candidates[0].getName();
        for (File c : candidates) if (c.getName().startsWith("libvulkan")) mainLib = c.getName();

        try {
            Io.deleteRecursively(internalDir);
            //noinspection ResultOfMethodCallIgnored
            internalDir.mkdirs();
            for (File so : candidates) {
                File dst = new File(internalDir, so.getName());
                Files.copy(so.toPath(), dst.toPath());
                dst.setReadable(true, false);
                dst.setExecutable(true, false);
            }
            setEnv("REX_VULKAN_DRIVER_DIR", internalDir.getAbsolutePath() + "/");
            setEnv("REX_VULKAN_DRIVER_NAME", mainLib);
            // Mesa (Turnip) diagnostics to a file — logcat is unreadable on HONOR
            setEnv("MESA_LOG_FILE", new File(new File(appDir, "logs"), "mesa.log").getAbsolutePath());
            Log.i(TAG, "Vulkan: кастомный драйвер " + mainLib + " (" + active + ")");
        } catch (IOException e) {
            Log.e(TAG, "driver staging failed -> system driver", e);
            Io.deleteRecursively(internalDir);
        }
    }

    /** Mesa Turnip auto tuning by SoC (Bonfire TurnipSupport table); a manual TU_DEBUG from the Graphics screen wins. */
    private void applyTurnipAutoEnv(File appDir) {
        String manual = CvarsStore.getStr(this, "tu_debug", "").trim();
        if (getIntent() != null && getIntent().getStringExtra("tu_debug") != null) {
            manual = getIntent().getStringExtra("tu_debug");
        }
        if (!manual.isEmpty()) {
            setEnv("TU_DEBUG", manual);
            return;
        }
        String model = DriverRepository.gpuModel();
        if (model == null) return;
        String m = model.toLowerCase();
        boolean hasDriver = new File(appDir, "driver").isDirectory();
        if (!hasDriver) return;
        String tu = null;
        if (m.contains("829") || m.contains("830") || m.contains("840")) {
            tu = "sysmem"; // a7xx/a8xx
        } else if (m.contains("630") || m.contains("640") || m.contains("650") || m.contains("660")) {
            tu = "push_consts_per_stage"; // a6xx
        }
        if (tu != null) setEnv("TU_DEBUG", tu);
    }

    // --- SDLActivity overrides ---

    @Override
    protected String[] getLibraries() {
        List<String> libs = new ArrayList<>();
        libs.add("SDL3");
        libs.add("rexruntime");
        libs.add("rexgpu-xenos");
        libs.add(GAME_ID);
        return libs.toArray(new String[0]);
    }

    @Override
    protected String getMainSharedObject() {
        return getApplicationInfo().nativeLibraryDir + "/lib" + GAME_ID + ".so";
    }

    @Override
    protected String[] getArguments() {
        File appDir = getExternalFilesDir(null);
        List<String> args = new ArrayList<>();
        args.add("--config=" + new File(appDir, "shd.toml").getAbsolutePath());
        // Every ReX cvar is also a CLI option (rex::cvar::Init → CLI11): the
        // launcher settings go straight to the runtime, nothing in between.
        if (CvarsStore.get(this, "turbo", false)) args.add("--adrenotools_turbo=true");
        args.add("--present_effect=" + CvarsStore.getStr(this, "present_effect", "bilinear"));
        args.add("--async_shader_compilation=" + CvarsStore.get(this, "async_shaders", true));
        // Dynamic resolution (Bonfire DRS): the game renders below 1x at a percent chosen per
        // frame from the GPU time, between the floor and the top, to hold the target frame rate.
        int targetFps = CvarsStore.getStr(this, "target_fps", "30").equals("60") ? 60 : 30;
        args.add("--souls_drs_min_percent=50");
        args.add("--souls_drs_budget_ms=" + (targetFps == 60 ? 15 : 30));
        args.add("--draw_resolution_percent=100");
        // steps to skip (e.g. ones that leave a band at the bottom) — "drs_steps" setting, hidden
        String steps = CvarsStore.getStr(this, "drs_steps", "").trim();
        if (!steps.isEmpty()) args.add("--souls_drs_steps=" + steps);
        // test hook: extra cvar options passed through the autostart intent (--esa cvar_args a,b)
        String[] extra = getIntent() != null ? getIntent().getStringArrayExtra("cvar_args") : null;
        if (extra != null) for (String e : extra) if (e != null && e.startsWith("--")) args.add(e);
        Log.i(TAG, "args: " + args);
        return args.toArray(new String[0]);
    }

    @Override
    protected void onDestroy() {
        // native global state (SDL/ReX/adrenotools) does not survive reuse
        if (fpsHandler != null) fpsHandler.removeCallbacks(fpsTick);
        super.onDestroy();
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    // ---------- FPS overlay ----------

    private android.os.Handler fpsHandler;
    private Runnable fpsTick;
    private long lastGuest = -1, lastPresent = -1;
    private long lastTime = -1;

    /** Counters from rexruntime: {guest VdSwap, host presents}. */
    public static native long[] nativeFrameCounters();

    private void setupFpsOverlay() {
        try {
            System.loadLibrary(GAME_ID);
        } catch (Throwable ignored) { }
        final android.widget.TextView tv = new android.widget.TextView(this);
        tv.setText("FPS --");
        tv.setTextSize(15);
        tv.setTextColor(0xFFFFFFFF);
        tv.setBackgroundColor(0x88000000);
        tv.setPadding(Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 6), Ui.dp(this, 3));
        tv.setElevation(100f);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.TOP | android.view.Gravity.START);
        lp.setMargins(Ui.dp(this, 10), Ui.dp(this, 19), 0, 0);
        ((android.view.ViewGroup) findViewById(android.R.id.content)).addView(tv, lp);

        fpsHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        fpsTick = new Runnable() {
            @Override
            public void run() {
                long now = System.nanoTime();
                long[] c = null;
                try {
                    c = nativeFrameCounters();
                } catch (Throwable ignored) { }
                if (c != null && c.length == 2) {
                    if (lastTime > 0) {
                        double dt = (now - lastTime) / 1e9;
                        if (dt > 0.2) {
                            double fps = (c[0] - lastGuest) / dt;
                            double pres = (c[1] - lastPresent) / dt;
                            String text = String.format(java.util.Locale.US, "FPS %.1f", fps);
                            if (Math.abs(pres - fps) > 0.5) text += String.format(java.util.Locale.US, "  (%.1f shown)", pres);
                            if (fps > 0) text += String.format(java.util.Locale.US, "  %.1f ms", 1000.0 / fps);
                            // the current dynamic-resolution step: "55%" means the band report is
                            // about that step
                            int drs = nativeDrsPercent();
                            if (drs > 0 && drs < 100) text += "  · " + drs + "%";
                            tv.setText(text);
                            lastGuest = c[0];
                            lastPresent = c[1];
                            lastTime = now;
                        }
                    } else {
                        lastGuest = c[0];
                        lastPresent = c[1];
                        lastTime = now;
                    }
                }
                if (fpsHandler != null) fpsHandler.postDelayed(this, 500);
            }
        };
        fpsHandler.postDelayed(fpsTick, 1000);
        Log.i(TAG, "FPS overlay enabled");
    }

    private static void setEnv(String k, String v) {
        try {
            android.system.Os.setenv(k, v, true);
        } catch (Exception e) {
            Log.e(TAG, "setenv " + k, e);
        }
    }

    private static void unsetEnv(String k) {
        try {
            android.system.Os.unsetenv(k);
        } catch (Exception e) {
            Log.d(TAG, "unsetenv " + k);
        }
    }
}
