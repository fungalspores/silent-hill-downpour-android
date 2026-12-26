package com.fspores.downpour;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.List;

import com.fspores.downpour.core.GameData;
import com.fspores.downpour.core.GameLocation;
import com.fspores.downpour.core.CvarsStore;
import com.fspores.downpour.core.LocaleHelper;
import com.fspores.downpour.core.Log;
import com.fspores.downpour.drivers.DriverRepository;
import com.fspores.downpour.ui.LockersSheet;
import com.fspores.downpour.ui.Ui;

/** Home screen: status, PLAY, ISO import, the other screens, game storage, language. */
public class LauncherActivity extends LocaleHelper.LocalizedActivity {

    private static final int PICK_ISO = 3001;
    private static final int PICK_FOLDER = 3002;
    private static final int GREEN = 0xFF4CAF50;
    private static final int LINK = 0xFF6AA8F0;
    private static final int DONATE = 0xFFBB86FC;

    private TextView statusText;
    private Button playButton;
    private TextView progressText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.init(this);
        Log.i("Launcher", "onCreate");
        Ui.systemBars(this);
        GameData.deployConfig(this);
        buildUi();
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        if (GameData.isReady(this)) new Thread(() -> GameData.prepareStubs(this), "data-stubs").start();
        Intent in = getIntent();
        if (in == null) return;
        // Test hook for adb/shell: am start -n com.fspores.downpour/.LauncherActivity --es screen achievements
        if ("achievements".equals(in.getStringExtra("screen"))) {
            in.removeExtra("screen");
            startActivity(new Intent(this, AchievementsActivity.class));
            return;
        }
        // Test hook: --ez autostart true [--esa cvar_args --opt=v,...] [--es tu_debug ...] [--ez band_detect true]
        if (in.getBooleanExtra("autostart", false) && GameData.isReady(this)) {
            in.removeExtra("autostart");
            Intent gi = new Intent(this, GameActivity.class);
            String[] extra = in.getStringArrayExtra("cvar_args");
            if (extra != null) gi.putExtra("cvar_args", extra);
            if (in.getStringExtra("tu_debug") != null) gi.putExtra("tu_debug", in.getStringExtra("tu_debug"));
            if (in.getBooleanExtra("band_detect", false)) gi.putExtra("band_detect", true);
            startActivity(gi);
            finish(); // test launches: keep the game window in front
        }
    }

    // ---- status ----

    private void refreshStatus() {
        boolean ready = GameData.isReady(this);
        String drv = new DriverRepository(this).activeDriverName();
        statusText.setText(ready
                ? (drv != null ? getString(R.string.status_ready_driver, drv) : getString(R.string.status_ready_system))
                : getString(R.string.status_missing));
        statusText.setTextColor(ready ? GREEN : Ui.DIM);
        playButton.setEnabled(ready);
        playButton.setBackgroundColor(ready ? Ui.ACCENT : 0xFF333333);
        // Android compatibility: the runtime needs Vulkan 1.1. The system may not report it even
        // though a custom driver (Turnip) adds it, so this is a warning, not a block.
        if (ready && DriverRepository.vulkanVersion(this) < DriverRepository.VULKAN_1_1) {
            statusText.append("\n" + getString(R.string.warn_vulkan));
            statusText.setTextColor(0xFFE0A000);
        }
    }

    // ---- screen ----

    private void buildUi() {
        LinearLayout root = Ui.column(this);

        // header: title + version (the version line keeps the hidden 3-tap section)
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout headText = Ui.column(this);
        TextView title = Ui.text(this, "SILENT HILL", 30, Ui.TEXT);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.04f);
        headText.addView(title);
        TextView sub = Ui.text(this, getString(R.string.subtitle), 13, Ui.ACCENT);
        sub.setLetterSpacing(0.14f);
        headText.addView(sub);
        head.addView(headText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(head);

        // hero card: status + PLAY
        LinearLayout card = Ui.card(this);
        Ui.rounded(card, Ui.CARD, 16, 0);
        statusText = Ui.text(this, "", 14, Ui.TEXT);
        card.addView(statusText);
        playButton = Ui.button(this, getString(R.string.play), Ui.ACCENT, 17);
        playButton.setTextColor(Color.WHITE);
        playButton.setAllCaps(false);
        playButton.setLetterSpacing(0.12f);
        playButton.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        Ui.rounded(playButton, Ui.ACCENT, 14, 0);
        playButton.setPadding(Ui.dp(this, 10), Ui.dp(this, 15), Ui.dp(this, 10), Ui.dp(this, 15));
        playButton.setOnClickListener(v -> {
            if (GameData.isReady(this)) startActivity(new Intent(this, GameActivity.class));
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.topMargin = Ui.dp(this, 10);
        card.addView(playButton, cp);
        Ui.add(root, card, 12);

        // the two ways to get the game in — side by side
        LinearLayout imports = new LinearLayout(this);
        imports.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ip.topMargin = Ui.dp(this, 10);
        root.addView(imports, ip);
        View impIso = Ui.action(this, getString(R.string.import_iso_short), getString(R.string.import_iso_sub), v -> pickIso());
        View impDir = Ui.action(this, getString(R.string.import_folder_short), getString(R.string.import_folder_sub), v -> pickFolder());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        imports.addView(impIso, lp);
        LinearLayout.LayoutParams rp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        rp2.leftMargin = Ui.dp(this, 10);
        imports.addView(impDir, rp2);

        // everything else: a 3x2 grid of tiles with the current values
        tileRow(root, 12,
                tile("🛠", R.string.drivers, driverSummary(), v -> startActivity(new Intent(this, DriverActivity.class))),
                tile("🎚", R.string.graphics, graphicsSummary(), v -> startActivity(new Intent(this, GraphicsActivity.class))),
                tile("🗣", R.string.game_language, gameLanguageName(), v -> pickGameLanguage()));
        tileRow(root, 10,
                tile("🌐", R.string.language, launcherLanguageName(), v -> pickLanguage()),
                tile("🏆", R.string.achievements, null, v -> startActivity(new Intent(this, AchievementsActivity.class))),
                tile("📂", R.string.game_location, locationSummary(), v -> pickGameLocation()));
        tileRow(root, 10,
                tile("📤", R.string.send_logs_short, null, v -> sendLogs()),
                tile("💬", R.string.telegram, null, v -> openUrl("https://t.me/FSpores")),
                tile("💜", R.string.support_tile, null, v -> openUrl("https://web.tribute.tg/d/Wtb")));

        // GPU line (the hint matters on Adreno 8xx / Mali)
        String model = DriverRepository.gpuModel();
        String hint = DriverRepository.gpuHintRes(this);
        TextView gpu = Ui.note(this, getString(R.string.gpu, model != null ? model : getString(R.string.gpu_unknown))
                + (hint != null ? "\n" + hint : ""));
        gpu.setPadding(0, Ui.dp(this, 12), 0, 0);
        root.addView(gpu);

        // footer: the version line (keeps the hidden 3-tap section)
        String version = "";
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            version = "v" + pi.versionName + " (" + getString(R.string.build_number, pi.getLongVersionCode()) + ")";
        } catch (Exception ignored) {
        }
        View vr = versionRow(version);
        vr.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        root.addView(vr);

        Ui.showColumn(this, root, 18, 12, 18, 12);
    }

    /** A grid row: three equal tiles with a gap; the row gets the given top margin. */
    private LinearLayout tileRow(LinearLayout root, float topDp, View a, View b, View c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Ui.dp(this, topDp);
        root.addView(row, rp);
        addTile(row, a, 0);
        addTile(row, b, 10);
        addTile(row, c, 10);
        return row;
    }

    private void addTile(LinearLayout row, View t, float leftDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        p.leftMargin = Ui.dp(this, leftDp);
        row.addView(t, p);
    }

    /** A square-ish tile: emoji icon on top, name, current value (dim) under it. */
    private View tile(String icon, int nameRes, String value, View.OnClickListener l) {
        LinearLayout t = Ui.column(this);
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 12));
        android.graphics.drawable.StateListDrawable st = new android.graphics.drawable.StateListDrawable();
        st.addState(new int[]{android.R.attr.state_pressed}, tileDrawable(0xFF20202A));
        st.addState(new int[]{}, tileDrawable(Ui.CARD));
        t.setBackground(st);
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(l);
        TextView ic = Ui.text(this, icon, 24, Ui.TEXT);
        ic.setGravity(android.view.Gravity.CENTER);
        t.addView(ic);
        TextView nm = Ui.text(this, getString(nameRes).replaceAll("^[^A-Za-zА-Яа-я]+", ""), 12, 0xFFCCCCCC);
        nm.setGravity(android.view.Gravity.CENTER);
        nm.setPadding(0, Ui.dp(this, 8), 0, 0);
        nm.setMaxLines(2);
        t.addView(nm);
        if (value != null) {
            TextView v = Ui.text(this, value, 11, Ui.DIM);
            v.setGravity(android.view.Gravity.CENTER);
            v.setPadding(0, Ui.dp(this, 3), 0, 0);
            v.setMaxLines(1);
            t.addView(v);
        }
        return t;
    }

    private android.graphics.drawable.GradientDrawable tileDrawable(int color) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setCornerRadius(Ui.dp(this, 14));
        d.setColor(color);
        return d;
    }

    // ---- tile summaries (what the tiles show as their current value) ----

    private String driverSummary() {
        String drv = new DriverRepository(this).activeDriverName();
        return drv != null ? drv : getString(R.string.tile_system_vulkan);
    }

    private String graphicsSummary() {
        String pe = CvarsStore.getStr(this, "present_effect", "bilinear");
        String label = pe.equals("cas") ? "CAS" : pe.equals("sgsr") ? "SGSR" : "Bilinear";
        String fps = CvarsStore.getStr(this, "target_fps", "30");
        return label + " · " + fps;
    }

    private String gameLanguageName() {
        String id = CvarsStore.getStr(this, "user_language", "1");
        for (int i = 0; i < GAME_LANG_IDS.length; i++) {
            if (Integer.toString(GAME_LANG_IDS[i]).equals(id)) return GAME_LANG_NATIVE[i];
        }
        return GAME_LANG_NATIVE[0];
    }

    private String launcherLanguageName() {
        String tag = LocaleHelper.getSaved(this);
        if (tag.isEmpty()) return getString(R.string.lang_system);
        return "ru".equals(tag) ? "Русский" : tag.equals("en") ? "English" : tag;
    }

    private String locationSummary() {
        File current = GameData.gameDir(this).getParentFile();
        for (GameLocation.Volume v : GameLocation.volumes(this)) {
            if (v.gamesDir.equals(current)) return v.removable ? getString(R.string.loc_sdcard) : getString(R.string.loc_internal);
        }
        return "";
    }

    // ---- hidden section: three taps on the version line open «Зелёные шкафчики» (ui.LockersSheet) ----

    private static final int HIDDEN_TAPS = 3;
    private static final long HIDDEN_TAP_WINDOW_MS = 1600;
    private int hiddenTaps;
    private View[] tapDots;
    private final android.os.Handler hiddenHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable hiddenReset = () -> {
        hiddenTaps = 0;
        showTapDots(0);
    };

    private View versionRow(String version) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        row.addView(Ui.note(this, version));
        tapDots = new View[HIDDEN_TAPS];
        for (int i = 0; i < HIDDEN_TAPS; i++) {
            View dot = new View(this);
            android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
            d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            d.setColor(Ui.ACCENT);
            dot.setBackground(d);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dp(this, 6), Ui.dp(this, 6));
            dp.leftMargin = Ui.dp(this, 4);
            row.addView(dot, dp);
            tapDots[i] = dot;
        }
        showTapDots(0);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = Ui.dp(this, 5);
        row.setLayoutParams(rp);
        row.setOnClickListener(v -> onVersionTap());
        return row;
    }

    private void onVersionTap() {
        hiddenTaps++;
        showTapDots(hiddenTaps);
        hiddenHandler.removeCallbacks(hiddenReset);
        if (hiddenTaps >= HIDDEN_TAPS) {
            hiddenReset.run();
            LockersSheet.show(this);
            return;
        }
        int left = HIDDEN_TAPS - hiddenTaps;
        Toast.makeText(this, getResources().getQuantityString(R.plurals.hidden_taps, left, left), Toast.LENGTH_SHORT).show();
        hiddenHandler.postDelayed(hiddenReset, HIDDEN_TAP_WINDOW_MS);
    }

    private void showTapDots(int n) {
        if (tapDots == null) return;
        for (int i = 0; i < tapDots.length; i++) tapDots[i].setAlpha(i < n ? 1f : 0.22f);
    }

    private Button button(int textRes, android.view.View.OnClickListener l) {
        Button b = Ui.button(this, getString(textRes), Ui.CARD, 14);
        b.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        b.setOnClickListener(l);
        return b;
    }

    // ---- game storage: internal or the SD card's app folder; moves the extracted game ----

    private void pickGameLocation() {
        final List<GameLocation.Volume> vols = GameLocation.volumes(this);
        final File current = GameData.gameDir(this).getParentFile();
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
                    if (new File(newDir, "default.xex").isFile() || !GameData.isReady(this)) {
                        // already extracted there (or nothing to move) — just switch
                        GameLocation.setGameDir(this, newDir);
                        refreshStatus();
                        return;
                    }
                    moveGame(GameData.gameDir(this), newDir);
                })
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void moveGame(final File oldDir, final File newDir) {
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(R.string.moving_game)
                .setView(Ui.progressBox(this, progressText = Ui.text(this, getString(R.string.moving_game), 14, Ui.TEXT)))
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
                    showError(e);
                });
            }
        }, "game-move").start();
    }

    // ---- language: system / every translation shipped in the APK ----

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

    // ---- game language: the Xbox 360 language id the game reads (its own localizations) ----

    private static final int[] GAME_LANG_IDS = {1, 3, 4, 5, 6, 10};
    private static final String[] GAME_LANG_NATIVE = {"English", "Deutsch", "Français", "Español", "Italiano", "Português"};

    private void pickGameLanguage() {
        String cur = CvarsStore.getStr(this, "user_language", "1");
        int checked = 0;
        for (int i = 0; i < GAME_LANG_IDS.length; i++) if (Integer.toString(GAME_LANG_IDS[i]).equals(cur)) checked = i;
        new AlertDialog.Builder(this)
                .setTitle(R.string.game_language_title)
                .setSingleChoiceItems(GAME_LANG_NATIVE, checked, (d, which) -> {
                    CvarsStore.setStr(this, "user_language", Integer.toString(GAME_LANG_IDS[which]));
                    d.dismiss();
                })
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    // ---- ISO import ----

    private void pickIso() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, PICK_ISO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (data == null || data.getData() == null) return;
        if (requestCode == PICK_ISO && resultCode == RESULT_OK) {
            importIso(data.getData());
        } else if (requestCode == PICK_FOLDER && resultCode == RESULT_OK) {
            importFolder(data.getData());
        }
    }

    /** Zip the logs into Downloads and open the share sheet (Telegram / GitHub issue attachments). */
    private void sendLogs() {
        new Thread(() -> {
            try {
                final android.net.Uri uri = GameData.exportLogs(this);
                runOnUiThread(() -> {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("application/zip");
                    send.putExtra(Intent.EXTRA_STREAM, uri);
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(send, getString(R.string.send_logs)));
                });
            } catch (Exception e) {
                Log.e("Logs", "export failed", e);
                runOnUiThread(() -> Toast.makeText(this, getString(R.string.send_logs_failed, e.toString()), Toast.LENGTH_LONG).show());
            }
        }, "logs-export").start();
    }

    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(i, PICK_FOLDER);
    }

    private void importFolder(Uri tree) {
        Log.i("Import", "folder URI: " + tree);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(R.string.import_title)
                .setView(Ui.progressBox(this, progressText = Ui.text(this, getString(R.string.import_checking), 14, Ui.TEXT)))
                .setCancelable(false)
                .show();
        final TextView tv = progressText;
        new Thread(() -> {
            try {
                GameData.importFolder(this, tree, s -> postProgress(tv, s));
                runOnUiThread(() -> {
                    dlg.dismiss();
                    GameData.prepareStubs(this);
                    Toast.makeText(this, getString(R.string.import_done, GameData.gameDir(this).getAbsolutePath()), Toast.LENGTH_LONG).show();
                    refreshStatus();
                });
            } catch (Exception e) {
                Log.e("Import", "folder import failed", e);
                runOnUiThread(() -> {
                    dlg.dismiss();
                    showError(e);
                });
            }
        }, "folder-import").start();
    }

    private void importIso(Uri uri) {
        Log.i("Import", "URI: " + uri);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(R.string.import_title)
                .setView(Ui.progressBox(this, progressText = Ui.text(this, getString(R.string.import_checking), 14, Ui.TEXT)))
                .setCancelable(false)
                .show();
        final TextView tv = progressText;
        new Thread(() -> {
            try {
                GameData.importIso(this, uri, s -> postProgress(tv, s));
                runOnUiThread(() -> {
                    dlg.dismiss();
                    GameData.prepareStubs(this);
                    Toast.makeText(this, getString(R.string.import_done, GameData.gameDir(this).getAbsolutePath()), Toast.LENGTH_LONG).show();
                    refreshStatus();
                });
            } catch (Exception e) {
                Log.e("Import", "failed", e);
                runOnUiThread(() -> {
                    dlg.dismiss();
                    showError(e);
                });
            }
        }, "iso-import").start();
    }

    // ---- small helpers ----

    private void showError(Exception e) {
        String msg = e.getMessage() == null ? e.toString() : e.getMessage();
        if (e instanceof com.fspores.downpour.core.NoSpaceException) {
            com.fspores.downpour.core.NoSpaceException n = (com.fspores.downpour.core.NoSpaceException) e;
            msg = getString(R.string.import_err_nospace, n.free / (1L << 30), (n.needed >> 20) + 256);
        } else if (e instanceof com.fspores.downpour.core.NotAnIsoException) {
            com.fspores.downpour.core.NotAnIsoException.Reason r =
                    ((com.fspores.downpour.core.NotAnIsoException) e).reason;
            int id;
            switch (r) {
                case GOD_CONTAINER: id = R.string.import_err_god; break;
                case UDF_DISC: id = R.string.import_err_udf; break;
                case ARCHIVE: id = R.string.import_err_archive; break;
                case EMPTY_OR_TRUNCATED: id = R.string.import_err_empty; break;
                case SINGLE_FILE: id = R.string.import_err_single_file; break;
                case TOO_SMALL: id = R.string.import_err_too_small; break;
                case NO_GAME_IN_FOLDER: id = R.string.import_err_no_game_in_folder; break;
                default: id = R.string.import_err_unknown; break;
            }
            msg = r == com.fspores.downpour.core.NotAnIsoException.Reason.SINGLE_FILE
                    || r == com.fspores.downpour.core.NotAnIsoException.Reason.NO_GAME_IN_FOLDER
                    ? getString(id) : getString(id) + "\n\n" + getString(R.string.import_err_hint);
        }
        final String text = msg;
        new AlertDialog.Builder(this)
                .setTitle(R.string.import_error)
                .setMessage(text)
                .setPositiveButton(R.string.ok, null)
                .show();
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
}
