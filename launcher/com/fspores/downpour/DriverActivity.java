package com.fspores.downpour;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import com.fspores.downpour.core.*;
import com.fspores.downpour.drivers.*;
import com.fspores.downpour.ui.*;

/**
 * Drivers screen: system / installed / download from community repos / import own ZIP.
 */
public class DriverActivity extends LocaleHelper.LocalizedActivity {

    private static final int PICK_ZIP = 4001;

    private static final int BG = 0xFF0A0A0C;
    private static final int CARD = 0xFF16161B;
    private static final int OK = 0xFF2E7D32;
    private static final int TEXT = 0xFFDDDDDD;
    private static final int DIM = 0xFF888888;

    private DriverRepository repo;
    private LinearLayout installedBox;
    private LinearLayout downloadBox;
    private TextView statusText;
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.init(this);
        repo = new DriverRepository(this);
        Ui.systemBars(this);
        buildUi();
        refreshInstalled();

        String failed = repo.consumeFailedMarker();
        if (failed != null) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.rejected_title)
                    .setMessage(getString(R.string.rejected_msg, failed))
                    .setPositiveButton(R.string.ok, null)
                    .show();
        } else {
            checkLastLaunchDriver();
        }
        fetchSources();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(R.string.drivers_title);
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT);
        root.addView(title);

        statusText = new TextView(this);
        statusText.setTextSize(13);
        statusText.setTextColor(DIM);
        statusText.setPadding(Ui.dp(this, 0), Ui.dp(this, 2), Ui.dp(this, 0), Ui.dp(this, 7));
        root.addView(statusText);

        String hint = DriverRepository.gpuHintRes(this);
        if (hint != null) {
            TextView h = new TextView(this);
            h.setText("⚠ " + hint);
            h.setTextSize(12);
            h.setTextColor(0xFFB08830);
            h.setPadding(Ui.dp(this, 0), Ui.dp(this, 0), Ui.dp(this, 0), Ui.dp(this, 6));
            root.addView(h);
        }

        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        root.addView(progress);

        // --- actions ---
        Button systemBtn = mkBtn(R.string.use_system);
        systemBtn.setOnClickListener(v -> {
            repo.clearActive();
            refreshInstalled();
        });
        root.addView(systemBtn);

        Button importBtn = mkBtn(R.string.import_zip);
        importBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, PICK_ZIP);
        });
        root.addView(importBtn);

        // --- installed ---
        installedBox = addSection(root, R.string.installed, false);
        downloadBox = addSection(root, R.string.download, false);

        Ui.showColumn(this, root);
    }

    private void refreshInstalled() {
        installedBox.removeAllViews();
        String active = repo.activeDriverName();
        statusText.setText(active != null
                ? getString(R.string.active, active)
                : getString(R.string.active_system));
        statusText.setTextColor(active != null ? OK : DIM);

        List<DriverRepository.Installed> list = repo.listInstalled();
        if (list.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(R.string.nothing_installed);
            none.setTextColor(DIM);
            none.setTextSize(13);
            layout(none, 4);
            installedBox.addView(none);
            return;
        }
        for (DriverRepository.Installed d : list) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBackgroundColor(CARD);
            row.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
            layout(row, 4);
            installedBox.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            TextView name = new TextView(this);
            boolean isActive = d.name.equals(active);
            name.setText((isActive ? "● " : "○ ") + d.name
                    + (d.meta != null && !d.meta.trim().isEmpty() ? "\n" + d.meta.trim() : "")
                    + "\n" + d.libraryName);
            name.setTextSize(13);
            name.setTextColor(isActive ? OK : TEXT);
            name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            if (!isActive) {
                Button use = mkSmallBtn(R.string.enable);
                use.setOnClickListener(v -> {
                    try {
                        repo.activate(d.name);
                    } catch (Exception e) {
                        toast(e.getMessage());
                    }
                    refreshInstalled();
                });
                row.addView(use);
            }

            Button del = mkSmallBtn(R.string.delete);
            del.setOnClickListener(v -> {
                repo.delete(d.name);
                if (d.name.equals(active)) repo.clearActive();
                refreshInstalled();
            });
            layoutInner(del, 5);
            row.addView(del);
        }
    }

    private void fetchSources() {
        downloadBox.removeAllViews();
        TextView loading = new TextView(this);
        loading.setText(R.string.loading_releases);
        loading.setTextColor(DIM);
        loading.setTextSize(13);
        layout(loading, 4);
        downloadBox.addView(loading);

        final boolean[] any = {false};
        new Thread(() -> {
            for (final DriverRepository.Source src : DriverRepository.SOURCES) {
                List<DriverRepository.Release> rels;
                try {
                    rels = repo.fetchReleases(src);
                } catch (Exception e) {
                    final String why = e.getMessage();
                    runOnUiThread(() -> {
                        downloadBox.addView(mkSourceLabel(src.label));
                        TextView err = new TextView(this);
                        err.setText(getString(R.string.source_unavailable, why));
                        err.setTextColor(0xFF703B3B);
                        err.setTextSize(12);
                        downloadBox.addView(err);
                    });
                    continue;
                }
                any[0] = true;
                final List<DriverRepository.Release> fRels = rels;
                runOnUiThread(() -> {
                    downloadBox.removeView(loading);
                    int n = 0;
                    for (DriverRepository.Release rel : fRels) n += rel.assets.size();
                    LinearLayout srcBox = addSection(downloadBox,
                            getString(R.string.source_section, src.label, n), false);
                    for (DriverRepository.Release rel : fRels) {
                        for (DriverRepository.Asset a : rel.assets) {
                            Button b = mkBtnText(rel.tag + " · " + a.name
                                    + (a.size > 1048576 ? " (" + a.size / 1048576 + " MB)" : ""));
                            b.setOnClickListener(v -> installAsset(src, a));
                            srcBox.addView(b);
                        }
                    }
                });
            }
            runOnUiThread(() -> {
                downloadBox.removeView(loading);
                if (!any[0]) {
                    TextView t = new TextView(this);
                    t.setText(R.string.no_sources);
                    t.setTextColor(DIM);
                    downloadBox.addView(t);
                }
            });
        }, "driver-fetch").start();
    }

    private void installAsset(DriverRepository.Source src, DriverRepository.Asset asset) {
        setStatus(getString(R.string.downloading, asset.name));
        progress.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                InputStream in = repo.download(asset.url);
                String[] err = {null};
                String name;
                if (asset.name.endsWith(".zip")) {
                    name = repo.installZip(in, asset.name.replaceAll("\\.(zip|7z)$", ""), err);
                } else {
                    name = repo.installSo(asset.name, in);
                }
                finishInstall(name, err[0]);
            } catch (Exception e) {
                failInstall(e);
            }
        }, "driver-install").start();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == PICK_ZIP && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            String fn = queryName(uri);
            setStatus(getString(R.string.importing_file, fn));
            progress.setVisibility(View.VISIBLE);
            new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    String[] err = {null};
                    String name;
                    if (fn != null && fn.endsWith(".so")) {
                        name = repo.installSo(fn, in);
                    } else {
                        name = repo.installZip(in, fn, err);
                    }
                    finishInstall(name, err[0]);
                } catch (Exception e) {
                    failInstall(e);
                }
            }, "driver-import").start();
        }
    }

    private void finishInstall(String name, String err) {
        runOnUiThread(() -> {
            progress.setVisibility(View.GONE);
            if (name == null) {
                setStatus("✗ " + err);
                return;
            }
            try {
                repo.activate(name);
                setStatus(getString(R.string.installed_enabled, name));
            } catch (Exception e) {
                setStatus(getString(R.string.installed_only, name));
            }
            refreshInstalled();
        });
    }

    private void failInstall(Exception e) {
        final String msg = e.getMessage();
        runOnUiThread(() -> {
            progress.setVisibility(View.GONE);
            setStatus("✗ " + (msg == null ? e.toString() : msg));
        });
    }

    /** Read the runtime log of the last launch: did the alternative driver actually work? */
    private void checkLastLaunchDriver() {
        try {
            File logs = new File(getExternalFilesDir(null), "logs");
            File rt = new File(logs, "shd_last.log");
            if (!rt.isFile()) return;
            String text = readText(rt);
            String why = null;
            for (String line : text.split("\n")) {
                if (line.contains("driver alternativo") && line.contains("falhou")) why = line.trim();
            }
            if (why == null) return;
            StringBuilder msg = new StringBuilder(getString(R.string.not_loaded_msg, ""));
            int i = why.indexOf("] ");
            while (i >= 0 && why.indexOf("] ", i + 2) >= 0) i = why.indexOf("] ", i + 2);
            String reason = i >= 0 ? why.substring(i + 2) : why;
            int p = msg.length() - 2;
            msg.insert(p, reason);
            File mesa = new File(logs, "mesa.log");
            if (mesa.isFile()) {
                String m = readText(mesa);
                String[] lines = m.split("\n");
                msg.append(getString(R.string.mesa_tail));
                for (int k = Math.max(0, lines.length - 12); k < lines.length; k++) {
                    msg.append(lines[k].trim()).append('\n');
                }
            }
            new AlertDialog.Builder(this)
                    .setTitle(R.string.not_loaded_title)
                    .setMessage(msg.toString().trim())
                    .setPositiveButton(R.string.ok, null)
                    .show();
        } catch (Exception ignored) { }
    }

    private String queryName(Uri uri) {
        try (android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Exception ignored) { }
        return uri.getLastPathSegment();
    }

    private static String readText(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] all = new byte[(int) Math.min(f.length(), 1 << 20)];
            int r = in.read(all);
            return new String(all, 0, Math.max(r, 0), "UTF-8");
        }
    }

    // ---------- small view helpers ----------

    private void setStatus(String s) {
        statusText.setText(s);
        statusText.setTextColor(DIM);
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    private TextView mkLabel(int resId) {
        TextView t = Ui.heading(this, getString(resId));
        layout(t, 10);
        return t;
    }

    /** Collapsible block: header "▸ title" toggles the body. Returns the body container. */
    private LinearLayout addSection(LinearLayout parent, int titleRes, boolean expanded) {
        return addSection(parent, getString(titleRes), expanded);
    }

    private LinearLayout addSection(LinearLayout parent, String title, boolean expanded) {
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(expanded ? View.VISIBLE : View.GONE);
        final TextView head = Ui.text(this, (expanded ? "▾ " : "▸ ") + title, 13, 0xFFBBBBBB);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setPadding(Ui.dp(this, 4), Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 7));
        head.setOnClickListener(v -> {
            boolean open = body.getVisibility() == View.VISIBLE;
            body.setVisibility(open ? View.GONE : View.VISIBLE);
            head.setText((open ? "▸ " : "▾ ") + title);
        });
        layout(head, 3);
        parent.addView(head);
        parent.addView(body);
        return body;
    }

    private TextView mkSourceLabel(String s) {
        TextView t = Ui.text(this, s, 13, 0xFFBBBBBB);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        layout(t, 7);
        return t;
    }

    private Button mkBtn(int resId) {
        return mkBtnText(getString(resId));
    }

    private Button mkBtnText(String s) {
        Button b = Ui.button(this, s, Ui.CARD, 13);
        layout(b, 4);
        return b;
    }

    private Button mkSmallBtn(int resId) {
        Button b = Ui.button(this, getString(resId), 0xFF26262E, 12);
        b.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
        Ui.inner(b, 3);
        return b;
    }

    private static void layout(View v, int topMargin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(v.getContext(), topMargin);
        v.setLayoutParams(p);
    }

    private static void layoutInner(View v, int leftMargin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.leftMargin = Ui.dp(v.getContext(), leftMargin);
        p.gravity = Gravity.CENTER_VERTICAL;
        v.setLayoutParams(p);
    }
}
