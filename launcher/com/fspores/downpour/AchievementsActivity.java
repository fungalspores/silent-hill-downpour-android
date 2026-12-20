package com.fspores.downpour;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;
import java.util.Locale;

/** Achievements read from the XDBF the runtime exports into the user data folder. */
public class AchievementsActivity extends LocaleHelper.LocalizedActivity {

    private static final int BG = 0xFF0A0A0C;
    private static final int CARD = 0xFF16161B;
    private static final int GOLD = 0xFFD4A017;
    private static final int TEXT = 0xFFDDDDDD;
    private static final int DIM = 0xFF888888;

    private LinearLayout list;
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 56, 40, 40);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText(R.string.achievements);
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT);
        root.addView(title);

        progress = new ProgressBar(this);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pp.topMargin = 24;
        pp.gravity = Gravity.CENTER_HORIZONTAL;
        progress.setLayoutParams(pp);
        root.addView(progress);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);
        setContentView(scroll);

        new Thread(this::load, "achievements").start();
    }

    private void load() {
        final File appDir = getExternalFilesDir(null);
        final File xdbf = findFile(appDir, "title.xdbf", 0);
        final File unlocks = findAchievementToml(appDir, 0);
        final int lang = "ru".equals(Locale.getDefault().getLanguage()) || isRussianUi() ? 12 : 1;

        final XdbfAchievements.Parsed[] parsed = {null};
        final String[] error = {null};
        if (xdbf != null) {
            try {
                parsed[0] = XdbfAchievements.parse(xdbf, lang);
                if (unlocks != null) XdbfAchievements.applyUnlocks(parsed[0], unlocks);
            } catch (Exception e) {
                error[0] = e.getMessage() == null ? e.toString() : e.getMessage();
                Log.e("Achievements", "parse", e);
            }
        }
        runOnUiThread(() -> {
            progress.setVisibility(View.GONE);
            if (parsed[0] == null) {
                TextView t = new TextView(this);
                t.setText(error[0] != null ? "✗ " + error[0] : getString(R.string.ach_missing));
                t.setTextColor(DIM);
                t.setTextSize(14);
                t.setPadding(0, 24, 0, 0);
                list.addView(t);
                return;
            }
            render(parsed[0]);
        });
    }

    private boolean isRussianUi() {
        String tag = LocaleHelper.getSaved(this);
        return "ru".equals(tag) || (tag.isEmpty() && "ru".equals(Locale.getDefault().getLanguage()));
    }

    private void render(XdbfAchievements.Parsed p) {
        int unlocked = 0, gs = 0, gsTotal = 0;
        for (XdbfAchievements.Achievement a : p.achievements) {
            gsTotal += a.gamerscore;
            if (a.unlocked) { unlocked++; gs += a.gamerscore; }
        }

        // header: icon + title + progress
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(0, 20, 0, 8);
        list.addView(header);
        if (p.titleIcon != null) {
            Bitmap bm = BitmapFactory.decodeByteArray(p.titleIcon, 0, p.titleIcon.length);
            if (bm != null) {
                android.widget.ImageView iv = new android.widget.ImageView(this);
                int px = (int) (72 * getResources().getDisplayMetrics().density);
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(px, px);
                ip.rightMargin = 24;
                iv.setLayoutParams(ip);
                iv.setImageBitmap(Bitmap.createScaledBitmap(bm, px, px, true));
                header.addView(iv);
            }
        }
        LinearLayout ht = new LinearLayout(this);
        ht.setOrientation(LinearLayout.VERTICAL);
        header.addView(ht);
        TextView name = new TextView(this);
        name.setText(p.title.isEmpty() ? getString(R.string.app_name) : p.title);
        name.setTextSize(18);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(TEXT);
        ht.addView(name);
        TextView stat = new TextView(this);
        stat.setText(getString(R.string.ach_progress, unlocked, p.achievements.size(), gs, gsTotal));
        stat.setTextSize(13);
        stat.setTextColor(GOLD);
        ht.addView(stat);

        List<XdbfAchievements.Achievement> sorted = p.achievements;
        sorted.sort((a, b) -> Boolean.compare(b.unlocked, a.unlocked));
        for (XdbfAchievements.Achievement a : sorted) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBackgroundColor(CARD);
            row.setPadding(20, 16, 20, 16);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.topMargin = 10;
            row.setLayoutParams(rp);
            list.addView(row);

            byte[] img = p.images.get(a.imageId);
            android.widget.ImageView icon = new android.widget.ImageView(this);
            int px = (int) (56 * getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(px, px);
            ip.rightMargin = 20;
            ip.gravity = Gravity.CENTER_VERTICAL;
            icon.setLayoutParams(ip);
            if (img != null) {
                Bitmap bm = BitmapFactory.decodeByteArray(img, 0, img.length);
                if (bm != null) icon.setImageBitmap(Bitmap.createScaledBitmap(bm, px, px, true));
            }
            icon.setBackgroundColor(a.unlocked ? 0xFF2A2A10 : 0xFF222226);
            row.addView(icon);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView label = new TextView(this);
            label.setText(a.label + (a.gamerscore > 0 ? "  ·  " + a.gamerscore + "G" : ""));
            label.setTextSize(14);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setTextColor(a.unlocked ? GOLD : TEXT);
            col.addView(label);

            TextView desc = new TextView(this);
            desc.setText(a.unlocked ? a.description : a.unachievedDescription);
            desc.setTextSize(12);
            desc.setTextColor(a.unlocked ? TEXT : DIM);
            col.addView(desc);
        }
    }

    private static File findFile(File dir, String name, int depth) {
        if (dir == null || depth > 3) return null;
        File[] ch = dir.listFiles();
        if (ch == null) return null;
        for (File f : ch) {
            if (f.isFile() && f.getName().equals(name)) return f;
        }
        for (File f : ch) {
            if (f.isDirectory()) {
                File r = findFile(f, name, depth + 1);
                if (r != null) return r;
            }
        }
        return null;
    }

    private static File findAchievementToml(File dir, int depth) {
        if (dir == null || depth > 3) return null;
        File[] ch = dir.listFiles();
        if (ch == null) return null;
        for (File f : ch) {
            if (f.isFile() && f.getName().toUpperCase(Locale.US).equals("4B4E0823.TOML")) return f;
        }
        for (File f : ch) {
            if (f.isDirectory()) {
                File r = findAchievementToml(f, depth + 1);
                if (r != null) return r;
            }
        }
        return null;
    }
}
