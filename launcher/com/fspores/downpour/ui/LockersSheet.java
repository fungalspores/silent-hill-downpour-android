package com.fspores.downpour.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.fspores.downpour.R;

/**
 * Hidden section «Зелёные шкафчики»: the in-game green locker codes (pre-order bonus weapons).
 * Not listed anywhere — opens with three taps on the version line of the home screen. The
 * codes are typed in the game itself; this only shows them, and lets the player tick the
 * lockers already emptied.
 */
public final class LockersSheet {
    private static final int LOCKERS = 3;
    private static final int LOCKER_TOP = 0xFF2F7D4A, LOCKER_BOTTOM = 0xFF1F5A33;
    private static final int LOCKER_TEXT = 0xFFEAF6EC, LOCKER_SOFT = 0xFFB8D9BE;
    private static final int LOCKER_DONE = 0xFF1F5A33;

    private final Activity a;
    private final boolean compact;   // short landscape screens (handhelds): three cards in a row
    private final SharedPreferences prefs;

    private LockersSheet(Activity a) {
        this.a = a;
        Configuration c = a.getResources().getConfiguration();
        this.compact = c.orientation == Configuration.ORIENTATION_LANDSCAPE && c.screenHeightDp < 520;
        this.prefs = a.getSharedPreferences("shd_settings", Context.MODE_PRIVATE);
    }

    public static void show(Activity a) {
        new LockersSheet(a).open();
    }

    private void open() {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(build());
        d.setCanceledOnTouchOutside(true);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(0.55f);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setWindowAnimations(R.style.SheetAnimation);
        d.show();
    }

    private View build() {
        LinearLayout sheet = Ui.column(a);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Ui.BG);
        bg.setCornerRadii(new float[] {Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), 0, 0, 0, 0});
        sheet.setBackground(bg);
        int px = compact ? Ui.dp(a, 14) : Ui.dp(a, 22);
        sheet.setPadding(px, Ui.dp(a, 8), px, compact ? Ui.dp(a, 12) : Ui.dp(a, 26));

        View grab = new View(a);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF333333);
        g.setCornerRadius(Ui.dp(a, 2));
        grab.setBackground(g);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 4));
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        gp.bottomMargin = Ui.dp(a, compact ? 6 : 12);
        sheet.addView(grab, gp);

        // title: lock badge + name
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView lock = Ui.text(a, "🔒", compact ? 12 : 14, Color.WHITE);
        GradientDrawable lb = new GradientDrawable();
        lb.setShape(GradientDrawable.OVAL);
        lb.setColor(Ui.ACCENT);
        lock.setBackground(lb);
        lock.setGravity(Gravity.CENTER);
        lock.setPadding(Ui.dp(a, 5), Ui.dp(a, 2), Ui.dp(a, 5), Ui.dp(a, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24));
        lp.rightMargin = Ui.dp(a, 10);
        head.addView(lock, lp);
        head.addView(Ui.text(a, a.getString(R.string.lockers_title), compact ? 16 : 20, Ui.TEXT));
        ((TextView) head.getChildAt(1)).setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(head);

        TextView note = Ui.text(a, a.getString(R.string.lockers_note) + (compact ? "" : "\n" + a.getString(R.string.lockers_how)),
                compact ? 11 : 12, Ui.DIM);
        note.setLineSpacing(0, 1.35f);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.topMargin = Ui.dp(a, 2);
        np.bottomMargin = Ui.dp(a, compact ? 8 : 14);
        sheet.addView(note, np);

        boolean row = compact;
        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        for (int i = 0; i < LOCKERS; i++) {
            View card = locker(i + 1);
            LinearLayout.LayoutParams cp = row
                    ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (row) {
                if (i > 0) cp.leftMargin = Ui.dp(a, 10);
            } else {
                if (i > 0) cp.topMargin = Ui.dp(a, 12);
            }
            grid.addView(card, cp);
        }
        sheet.addView(grid);

        if (!compact) {
            TextView hint = Ui.text(a, a.getString(R.string.lockers_hint), 11, 0xFF555555);
            hint.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hp.topMargin = Ui.dp(a, 14);
            sheet.addView(hint, hp);
        }
        return sheet;
    }

    private View locker(int n) {
        LinearLayout card = Ui.column(a);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {LOCKER_TOP, LOCKER_BOTTOM});
        bg.setCornerRadius(Ui.dp(a, 10));
        card.setBackground(bg);
        card.setPadding(Ui.dp(a, compact ? 12 : 16), Ui.dp(a, compact ? 9 : 14), Ui.dp(a, compact ? 12 : 16), Ui.dp(a, compact ? 10 : 14));

        // row 1: label + state chip
        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = Ui.text(a, a.getString(R.string.lockers_n, n), compact ? 10 : 11, LOCKER_SOFT);
        label.setLetterSpacing(0.12f);
        top.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView chip = Ui.text(a, "", 11, 0xFFB3E6BD);
        chip.setPadding(Ui.dp(a, 8), Ui.dp(a, 3), Ui.dp(a, 8), Ui.dp(a, 3));
        chip.setOnClickListener(v -> {
            boolean done = !prefs.getBoolean("locker_done_" + n, false);
            prefs.edit().putBoolean("locker_done_" + n, done).apply();
            styleChip(chip, done);
        });
        styleChip(chip, prefs.getBoolean("locker_done_" + n, false));
        top.addView(chip);
        card.addView(top);

        // code
        TextView code = Ui.text(a, code(n), compact ? 24 : 38, Color.WHITE);
        code.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        code.setLetterSpacing(compact ? 0.06f : 0.18f);
        code.setShadowLayer(14f, 0, 0, 0x4078FFA0);
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kp.topMargin = Ui.dp(a, compact ? 4 : 6);
        kp.bottomMargin = Ui.dp(a, 4);
        card.addView(code, kp);

        // weapons: pill + pill
        LinearLayout weapons = new LinearLayout(a);
        weapons.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = weapons(n);
        for (int i = 0; i < names.length; i++) {
            TextView pill = Ui.text(a, (i > 0 ? "+ " : "") + names[i], compact ? 12 : 13, 0xFFDDF3E1);
            GradientDrawable pb = new GradientDrawable();
            pb.setColor(0x47000000);
            pb.setCornerRadius(Ui.dp(a, 999));
            pill.setBackground(pb);
            pill.setPadding(Ui.dp(a, 9), Ui.dp(a, 4), Ui.dp(a, 9), Ui.dp(a, 4));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) pp.leftMargin = Ui.dp(a, 6);
            weapons.addView(pill, pp);
        }
        card.addView(weapons);

        // where (portrait only)
        if (!compact) {
            TextView where = Ui.text(a, where(n), 11, 0xFFA8C9AE);
            where.setPadding(0, Ui.dp(a, 10), Ui.dp(a, 100), 0);
            card.addView(where);
        }
        return card;
    }

    private void styleChip(TextView chip, boolean done) {
        chip.setText(a.getString(done ? R.string.lockers_chip_done : R.string.lockers_chip_todo));
        GradientDrawable b = new GradientDrawable();
        b.setCornerRadius(Ui.dp(a, 999));
        if (done) {
            b.setColor(Color.WHITE);
            chip.setTextColor(LOCKER_DONE);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            b.setColor(Color.TRANSPARENT);
            b.setStroke(Ui.dp(a, 1), 0x40FFFFFF);
            chip.setTextColor(0xFFB3E6BD);
            chip.setTypeface(Typeface.DEFAULT);
        }
        chip.setBackground(b);
    }

    private static String code(int n) {
        switch (n) {
            case 1: return "171678";
            case 2: return "353479";
            default: return "911977";
        }
    }

    private String[] weapons(int n) {
        switch (n) {
            case 1: return new String[] {a.getString(R.string.locker1_a), a.getString(R.string.locker1_b)};
            case 2: return new String[] {a.getString(R.string.locker2_a), a.getString(R.string.locker2_b)};
            default: return new String[] {a.getString(R.string.locker3_a), a.getString(R.string.locker3_b)};
        }
    }

    private String where(int n) {
        switch (n) {
            case 1: return a.getString(R.string.locker1_where);
            case 2: return a.getString(R.string.locker2_where);
            default: return a.getString(R.string.locker3_where);
        }
    }
}
