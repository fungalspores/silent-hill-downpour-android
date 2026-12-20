package com.fspores.downpour;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.List;

public class LauncherActivity extends LocaleHelper.LocalizedActivity {

    private static final int PICK_ISO = 3001;

    private static final int BG = 0xFF0A0A0C;
    private static final int CARD = 0xFF16161B;
    private static final int ACCENT = 0xFF8B0000;
    private static final int TEXT = 0xFFDDDDDD;
    private static final int DIM = 0xFF888888;

    private TextView statusText;
    private Button playButton;
    private TextView progressText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.init(this);
        Log.i("Launcher", "onCreate");
        getWindow().setStatusBarColor(BG);
        deployDefaultConfig();
        setContentView(buildUi());
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        if (gameReady()) new Thread(this::prepareGameData, "data-stubs").start();
        // Test hook for adb/shell: am start -n com.fspores.downpour/.LauncherActivity --ez autostart true
        if (getIntent() != null && "achievements".equals(getIntent().getStringExtra("screen"))) {
            getIntent().removeExtra("screen");
            startActivity(new Intent(this, AchievementsActivity.class));
            return;
        }
        if (getIntent() != null && getIntent().getBooleanExtra("autostart", false) && gameReady()) {
            getIntent().removeExtra("autostart");
            Intent gi = new Intent(this, GameActivity.class);
            String[] extra = getIntent().getStringArrayExtra("cvar_args");
            if (extra != null) gi.putExtra("cvar_args", extra);
            if (getIntent().getStringExtra("tu_debug") != null) {
                gi.putExtra("tu_debug", getIntent().getStringExtra("tu_debug"));
            }
            startActivity(gi);
            finish(); // test launches: keep the game window in front
        }
    }

    private File appDir() { return getExternalFilesDir(null); }
    private File gameDir() { return GameLocation.gameDir(this); }

    private boolean gameReady() {
        return new File(gameDir(), "default.xex").isFile()
                && new File(gameDir(), "SHGame").isDirectory();
    }

    /** Cheap stubs for files the game probes (warnings only, but they were in the working build). */
    private void prepareGameData() {
        File root = gameDir();
        if (!gameReady()) return;
        try {
            File binaries = new File(root, "Binaries");
            //noinspection ResultOfMethodCallIgnored
            binaries.mkdirs();
            File epic = new File(binaries, "EpicInternal.txt");
            if (!epic.isFile() && !epic.createNewFile()) Log.e("Data", "EpicInternal.txt", null);

            File cooked = new File(root, "SHGame/CookedXenon");
            File eng = new File(cooked, "Loc_General-eng_SF.xxx");
            File jpn = new File(cooked, "Loc_General-jpn_SF.xxx");
            if (eng.isFile() && !jpn.isFile()) {
                DriverRepository.copy(eng, jpn);
                Log.i("Data", "Loc_General-jpn_SF.xxx <- eng");
            }
        } catch (Exception e) {
            Log.e("Data", "stubs", e);
        }
    }

    /** Deploy the bundled shd.toml on first run, or rewrite it when its format marker changes. */
    private void deployDefaultConfig() {
        try {
            File dst = new File(appDir(), "shd.toml");
            boolean rewrite = !dst.isFile();
            if (!rewrite) {
                //noinspection ResultOfMethodCallIgnored
                rewrite = !TomlEditor.fileContains(dst, "# format: 2");
            }
            if (rewrite) {
                if (dst.isFile()) {
                    // keep the user's choices that still exist in the new format
                    String lang = new TomlEditor(dst).get("user_language");
                    String pct = new TomlEditor(dst).get("draw_resolution_percent");
                    try (InputStream in = getAssets().open("shd.toml");
                         FileOutputStream out = new FileOutputStream(dst)) {
                        DriverRepository.pipe(in, out);
                    }
                    TomlEditor t = new TomlEditor(dst);
                    if (lang != null) t.set("user_language", lang);
                    if (pct != null) t.set("draw_resolution_percent", pct);
                } else {
                    try (InputStream in = getAssets().open("shd.toml");
                         FileOutputStream out = new FileOutputStream(dst)) {
                        DriverRepository.pipe(in, out);
                    }
                }
                Log.i("Launcher", "shd.toml deployed (format 2)");
            }
        } catch (Exception e) {
            Log.e("Launcher", "config deploy", e);
        }
    }

    private void refreshStatus() {
        boolean ready = gameReady();
        String drv = new DriverRepository(this).activeDriverName();
        statusText.setText(ready
                ? (drv != null ? getString(R.string.status_ready_driver, drv) : getString(R.string.status_ready_system))
                : getString(R.string.status_missing));
        statusText.setTextColor(ready ? 0xFF4CAF50 : DIM);
        playButton.setEnabled(ready);
        playButton.setBackgroundColor(ready ? ACCENT : 0xFF333333);
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 72, 48, 48);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("SILENT HILL");
        title.setTextSize(34);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText(R.string.subtitle);
        sub.setTextSize(14);
        sub.setTextColor(ACCENT);
        sub.setPadding(0, 0, 0, 4);
        root.addView(sub);

        TextView ver = new TextView(this);
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            ver.setText("v" + pi.versionName + " (сборка " + pi.getLongVersionCode() + ")");
        } catch (Exception e) {
            ver.setText("");
        }
        ver.setTextSize(11);
        ver.setTextColor(DIM);
        ver.setPadding(0, 0, 0, 28);
        root.addView(ver);

        // game card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(32, 28, 32, 28);
        root.addView(card, match());

        statusText = new TextView(this);
        statusText.setTextSize(15);
        card.addView(statusText);
        statusText.setPadding(0, 0, 0, 20);

        playButton = new Button(this);
        playButton.setText(R.string.play);
        playButton.setTextColor(Color.WHITE);
        playButton.setTextSize(17);
        playButton.setPadding(24, 28, 24, 28);
        playButton.setOnClickListener(v -> {
            if (!gameReady()) return;
            startActivity(new Intent(this, GameActivity.class));
        });
        card.addView(playButton, match());

        Button importBtn = new Button(this);
        importBtn.setText(R.string.import_iso);
        importBtn.setTextColor(TEXT);
        importBtn.setTextSize(14);
        importBtn.setBackgroundColor(CARD);
        importBtn.setPadding(24, 20, 24, 20);
        importBtn.setOnClickListener(v -> pickIso());
        layout(importBtn, 28);
        root.addView(importBtn, match());

        Button driversBtn = new Button(this);
        driversBtn.setText(R.string.drivers);
        driversBtn.setTextColor(TEXT);
        driversBtn.setTextSize(14);
        driversBtn.setBackgroundColor(CARD);
        driversBtn.setPadding(24, 20, 24, 20);
        driversBtn.setOnClickListener(v ->
                startActivity(new Intent(this, DriverActivity.class)));
        layout(driversBtn, 16);
        root.addView(driversBtn, match());

        Button gfxBtn = new Button(this);
        gfxBtn.setText(R.string.graphics);
        gfxBtn.setTextColor(TEXT);
        gfxBtn.setTextSize(14);
        gfxBtn.setBackgroundColor(CARD);
        gfxBtn.setPadding(24, 20, 24, 20);
        gfxBtn.setOnClickListener(v ->
                startActivity(new Intent(this, GraphicsActivity.class)));
        layout(gfxBtn, 16);
        root.addView(gfxBtn, match());

        Button langBtn = new Button(this);
        langBtn.setText(R.string.language);
        langBtn.setTextColor(TEXT);
        langBtn.setTextSize(14);
        langBtn.setBackgroundColor(CARD);
        langBtn.setPadding(24, 20, 24, 20);
        langBtn.setOnClickListener(v -> pickLanguage());
        layout(langBtn, 16);
        root.addView(langBtn, match());

        Button achBtn = new Button(this);
        achBtn.setText(R.string.achievements);
        achBtn.setTextColor(TEXT);
        achBtn.setTextSize(14);
        achBtn.setBackgroundColor(CARD);
        achBtn.setPadding(24, 20, 24, 20);
        achBtn.setOnClickListener(v -> startActivity(new Intent(this, AchievementsActivity.class)));
        layout(achBtn, 16);
        root.addView(achBtn, match());

        Button locBtn = new Button(this);
        locBtn.setText(R.string.game_location);
        locBtn.setTextColor(TEXT);
        locBtn.setTextSize(14);
        locBtn.setBackgroundColor(CARD);
        locBtn.setPadding(24, 20, 24, 20);
        locBtn.setOnClickListener(v -> pickGameLocation());
        layout(locBtn, 16);
        root.addView(locBtn, match());

        String model = DriverRepository.gpuModel();
        String hint = DriverRepository.gpuHintRes(this);
        TextView gpu = new TextView(this);
        gpu.setText(getString(R.string.gpu, model != null ? model : getString(R.string.gpu_unknown))
                + (hint != null ? "\n" + hint : ""));
        gpu.setTextSize(12);
        gpu.setTextColor(DIM);
        gpu.setPadding(0, 28, 0, 0);
        root.addView(gpu);

        // author / support line — small, tappable, out of the way
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setPadding(0, 36, 0, 0);
        root.addView(foot);
        TextView tg = new TextView(this);
        tg.setText("💬 " + getString(R.string.made_by, "t.me/FSpores"));
        tg.setTextSize(12);
        tg.setTextColor(0xFF6AA8F0);
        tg.setPadding(0, 0, 32, 0);
        tg.setOnClickListener(v -> openUrl("https://t.me/FSpores"));
        foot.addView(tg);
        TextView dn = new TextView(this);
        dn.setText("💜 " + getString(R.string.support));
        dn.setTextSize(12);
        dn.setTextColor(0xFFBB86FC);
        dn.setOnClickListener(v -> openUrl("https://web.tribute.tg/d/Wtb"));
        foot.addView(dn);

        return scroll;
    }

    /** Language picker: system / every translation shipped in the APK. */
    /** Game storage: internal or the SD card's app folder; moves the extracted game if needed. */
    private void pickGameLocation() {
        final List<GameLocation.Volume> vols = GameLocation.volumes(this);
        final File current = gameDir().getParentFile();
        CharSequence[] labels = new CharSequence[vols.size()];
        int checked = 0;
        for (int i = 0; i < vols.size(); i++) {
            GameLocation.Volume v = vols.get(i);
            String name = v.removable ? getString(R.string.loc_sdcard) : getString(R.string.loc_internal);
            labels[i] = name + "  ·  " + getString(R.string.free_gb, v.freeBytes / 1073741824L);
            if (v.gamesDir.equals(current)) checked = i;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.game_location)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    d.dismiss();
                    final GameLocation.Volume v = vols.get(which);
                    if (v.gamesDir.equals(current)) return;
                    final File newDir = new File(v.gamesDir, "downpour-game");
                    if (new File(newDir, "default.xex").isFile()) {
                        // already extracted there — just switch
                        GameLocation.setGameDir(this, newDir);
                        refreshStatus();
                        return;
                    }
                    final File oldDir = gameDir();
                    if (!gameReady()) {
                        GameLocation.setGameDir(this, newDir);
                        refreshStatus();
                        return;
                    }
                    moveGame(oldDir, newDir);
                })
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void moveGame(final File oldDir, final File newDir) {
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(R.string.moving_game)
                .setView(buildProgressView(getString(R.string.moving_game)))
                .setCancelable(false)
                .show();
        final TextView tv = progressText;
        new Thread(() -> {
            try {
                //noinspection ResultOfMethodCallIgnored
                newDir.getParentFile().mkdirs();
                long total = GameLocation.moveTree(oldDir, newDir, done ->
                        postProgress(tv, getString(R.string.moving_progress, done)));
                GameLocation.setGameDir(this, newDir);
                Log.i("Move", "game moved to " + newDir + " (" + total + " files)");
                runOnUiThread(() -> {
                    dlg.dismiss();
                    refreshStatus();
                });
            } catch (Exception e) {
                Log.e("Move", "failed", e);
                runOnUiThread(() -> {
                    dlg.dismiss();
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.import_error)
                            .setMessage(e.getMessage() == null ? e.toString() : e.getMessage())
                            .setPositiveButton(R.string.ok, null)
                            .show();
                });
            }
        }, "game-move").start();
    }

    private void pickLanguage() {
        final String[] tags = {"", "en", "ru"};
        final String[] labels = {getString(R.string.lang_system), "English", "Русский"};
        String current = LocaleHelper.getSaved(this);
        int checked = 0;
        for (int i = 0; i < tags.length; i++) if (tags[i].equals(current)) checked = i;
        new AlertDialog.Builder(this)
                .setTitle(R.string.lang_title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    LocaleHelper.setSaved(this, tags[which]);
                    d.dismiss();
                    recreate();
                })
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void pickIso() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, PICK_ISO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_ISO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            importIso(data.getData());
        }
    }

    private void importIso(Uri uri) {
        Log.i("Import", "URI: " + uri);
        File games = gameDir().getParentFile();
        //noinspection ResultOfMethodCallIgnored
        games.mkdirs();
        File isoCopy = new File(games, "import.iso");

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(R.string.import_title)
                .setView(buildProgressView(getString(R.string.import_checking)))
                .setCancelable(false)
                .show();
        final TextView tv = progressText;

        new Thread(() -> {
            try {
                // 1. copy ISO into app storage (SAF streams are not seekable)
                long t0 = System.currentTimeMillis();
                try (InputStream in = getContentResolver().openInputStream(uri);
                     FileOutputStream out = new FileOutputStream(isoCopy)) {
                    if (in == null) throw new IOException("openInputStream returned null for " + uri);
                    byte[] buf = new byte[1024 * 1024];
                    long total = 0;
                    int r;
                    while ((r = in.read(buf)) > 0) {
                        out.write(buf, 0, r);
                        total += r;
                        postProgress(tv, getString(R.string.import_copying, total / 1048576));
                    }
                    Log.i("Import", "copied " + total + " bytes in " + (System.currentTimeMillis() - t0) + " ms");
                }
                postProgress(tv, getString(R.string.import_gdfx));
                try (RandomAccessFile raf = new RandomAccessFile(isoCopy, "r")) {
                    GdfxExtractor.validate(raf);
                }
                Log.i("Import", "GDFX valid, extracting to " + gameDir());
                // 2. extract
                postProgress(tv, getString(R.string.import_extracting));
                final long[] last = {0};
                try (RandomAccessFile raf = new RandomAccessFile(isoCopy, "r")) {
                    GdfxExtractor.extractAll(raf, gameDir(), (path, done, total) -> {
                        long now = System.currentTimeMillis();
                        if (now - last[0] > 250) {
                            last[0] = now;
                            postProgress(tv, getString(R.string.import_progress, done, total, path));
                        }
                    });
                }
                Log.i("Import", "extract done");
                // 3. drop the iso copy, keep only extracted files
                //noinspection ResultOfMethodCallIgnored
                isoCopy.delete();
                runOnUiThread(() -> {
                    dlg.dismiss();
                    prepareGameData();
                    Toast.makeText(this, getString(R.string.import_done, gameDir().getAbsolutePath()), Toast.LENGTH_LONG).show();
                    refreshStatus();
                });
            } catch (Exception e) {
                //noinspection ResultOfMethodCallIgnored
                isoCopy.delete();
                Log.e("Import", "failed", e);
                String msg = e.getMessage();
                runOnUiThread(() -> {
                    dlg.dismiss();
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.import_error)
                            .setMessage(msg == null ? e.toString() : msg)
                            .setPositiveButton(R.string.ok, null)
                            .show();
                });
            }
        }, "iso-import").start();
    }

    private View buildProgressView(String initial) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(this);
        progressText = tv;
        tv.setText(initial);
        tv.setTextColor(TEXT);
        box.addView(tv);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminate(true);
        layout(pb, 16);
        box.addView(pb);
        box.setPadding(24, 16, 24, 16);
        return box;
    }

    private void postProgress(TextView tv, String s) {
        runOnUiThread(() -> {
            if (tv != null) tv.setText(s);
        });
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, url, Toast.LENGTH_LONG).show();
        }
    }

    private static LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private static void layout(View v, int topMargin) {
        LinearLayout.LayoutParams p = match();
        p.topMargin = topMargin;
        v.setLayoutParams(p);
    }
}
