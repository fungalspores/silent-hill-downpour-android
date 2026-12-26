package com.fspores.downpour.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.WeakHashMap;
import com.fspores.downpour.*;
import com.fspores.downpour.ui.*;

/**
 * Small UI kit shared by all screens: density-independent paddings (dp, not raw pixels) and
 * system bar handling. Everything here is Android-version safe from minSdk.
 *
 * Android 15+ (targetSdk 35) draws the app edge-to-edge: the status and navigation bars are
 * transparent and {@code navigationBarColor} is ignored, so screens must pad their content by the
 * insets themselves and must not let the system put a light contrast scrim over the dark UI.
 */
public final class Ui {
    public static final int BG = 0xFF0A0A0C;
    public static final int CARD = 0xFF16161B;
    public static final int ACCENT = 0xFF8B0000;
    public static final int TEXT = 0xFFDDDDDD;
    public static final int DIM = 0xFF888888;
    public static final int GOLD = 0xFFD4A017;
    public static final int BLACK = 0xFF000000;

    private Ui() {}

    /** Pixels for a value given in dp (the same physical size on every density). */
    public static int dp(Context c, float dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    /**
     * Dark window, light system bar icons, no system contrast scrim: the areas behind the
     * transparent bars are painted by our dark background, never by a light system color.
     */
    public static void systemBars(Activity a) {
        Window w = a.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(BG));
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 29) {
            w.setNavigationBarContrastEnforced(false);
            w.setStatusBarContrastEnforced(false);
        }
    }

    /**
     * Light (white) system bar icons on our dark UI. Needs the decor view: PhoneWindow's
     * getInsetsController() throws while the window has no content yet, so call this after
     * setContentView (showColumn does it for the standard screens).
     */
    public static void lightBars(Activity a) {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            WindowInsetsController c = a.getWindow().getDecorView().getWindowInsetsController();
            if (c != null) {
                c.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } catch (Throwable ignored) {
            // cosmetic only: never let system bar styling break a screen
        }
    }

    // Base paddings (dp) kept per view so the insets listener can re-apply them.
    private static final WeakHashMap<View, int[]> basePadding = new WeakHashMap<>();

    /**
     * Padding = base (dp) + current system bar insets (status bar, display cutout, navigation
     * bar), re-applied on every insets change (rotation, display size, bar mode). Before API 30
     * the system already insets the content itself, so only the base is used.
     */
    public static void padWithInsets(View v, float left, float top, float right, float bottom) {
        final Context c = v.getContext();
        final int pl = dp(c, left), pt = dp(c, top), pr = dp(c, right), pb = dp(c, bottom);
        v.setPadding(pl, pt, pr, pb);
        if (Build.VERSION.SDK_INT < 30) return;
        basePadding.put(v, new int[] {pl, pt, pr, pb});
        v.setOnApplyWindowInsetsListener((view, insets) -> {
            int[] b = basePadding.get(view);
            if (b == null) return insets;
            Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(b[0] + i.left, b[1] + i.top, b[2] + i.right, b[3] + i.bottom);
            return insets;
        });
    }

    /**
     * The standard screen of the launcher: a dark ScrollView filling the window, the given column
     * inside it with default padding plus system bar insets. Call after the content is built.
     */
    public static void showColumn(Activity a, LinearLayout root) {
        ScrollView scroll = new ScrollView(a);
        scroll.setBackgroundColor(BG);
        padWithInsets(root, 16, 12, 16, 16);
        scroll.addView(root);
        a.setContentView(scroll);
        lightBars(a);
    }

    /** Same as {@link #showColumn}, with custom base padding in dp. */
    public static void showColumn(Activity a, LinearLayout root, float left, float top, float right, float bottom) {
        ScrollView scroll = new ScrollView(a);
        scroll.setBackgroundColor(BG);
        padWithInsets(root, left, top, right, bottom);
        scroll.addView(root);
        a.setContentView(scroll);
        lightBars(a);
    }

    // ---- widgets: one look for every screen, no per-activity copies ----

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /** A dark card (background CARD, 13x11 dp padding). */
    public static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackgroundColor(CARD);
        l.setPadding(dp(c, 13), dp(c, 11), dp(c, 13), dp(c, 11));
        return l;
    }

    public static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    /** Screen title: 24 sp bold. */
    public static TextView title(Context c, CharSequence s) {
        TextView t = text(c, s, 24, TEXT);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    /** Section heading: 15 sp bold. */
    public static TextView heading(Context c, CharSequence s) {
        TextView t = text(c, s, 15, TEXT);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    /** Secondary line: 12 sp dim. */
    public static TextView note(Context c, CharSequence s) {
        return text(c, s, 12, DIM);
    }

    /** Button in the launcher style: text color TEXT on the given background, 8x7 dp padding. */
    public static Button button(Context c, CharSequence s, int background, float sp) {
        Button b = new Button(c);
        b.setText(s);
        b.setTextColor(TEXT);
        b.setTextSize(sp);
        b.setBackgroundColor(background);
        b.setPadding(dp(c, 8), dp(c, 7), dp(c, 8), dp(c, 7));
        return b;
    }

    /** Rounded-rectangle background (optionally with a 1 dp stroke) for cards, tiles and buttons. */
    public static void rounded(View v, int color, float radiusDp, int strokeColor) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setCornerRadius(dp(v.getContext(), radiusDp));
        d.setColor(color);
        if (strokeColor != 0) d.setStroke(dp(v.getContext(), 1), strokeColor);
        v.setBackground(d);
    }

    /** A launcher "remote" button: rounded, 13 sp, two lines (title + dim subtitle when given). */
    public static LinearLayout action(Context c, CharSequence title, CharSequence sub, View.OnClickListener l) {
        LinearLayout b = column(c);
        b.setGravity(android.view.Gravity.CENTER);
        int pad = dp(c, 11);
        b.setPadding(pad, dp(c, 10), pad, dp(c, 10));
        rounded(b, 0xFF1F1F26, 13, 0xFF2A2A33);
        TextView t = text(c, title, 13, TEXT);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setGravity(android.view.Gravity.CENTER);
        b.addView(t);
        if (sub != null) {
            TextView s2 = text(c, sub, 11, DIM);
            s2.setGravity(android.view.Gravity.CENTER);
            s2.setPadding(0, dp(c, 3), 0, 0);
            b.addView(s2);
        }
        android.graphics.drawable.StateListDrawable st = new android.graphics.drawable.StateListDrawable();
        st.addState(new int[]{android.R.attr.state_pressed}, pressed(c, 0xFF2A2A33, 13));
        st.addState(new int[]{}, roundedDrawable(c, 0xFF1F1F26, 13, 0xFF2A2A33));
        b.setBackground(st);
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(l);
        return b;
    }

    private static android.graphics.drawable.GradientDrawable roundedDrawable(Context c, int color, float r, int stroke) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setCornerRadius(dp(c, r));
        d.setColor(color);
        if (stroke != 0) d.setStroke(dp(c, 1), stroke);
        return d;
    }

    private static android.graphics.drawable.GradientDrawable pressed(Context c, int color, float r) {
        android.graphics.drawable.GradientDrawable d = roundedDrawable(c, color, r, 0);
        d.setAlpha(90);
        return d;
    }

    /** Adds a view to a vertical column, full width, with the given top margin in dp. */
    public static void add(LinearLayout root, View v, float topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(v.getContext(), topDp);
        root.addView(v, p);
    }

    /** Layout params for a row member: wrap content, left margin in dp, vertically centered. */
    public static void inner(View v, float leftDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.leftMargin = dp(v.getContext(), leftDp);
        p.gravity = android.view.Gravity.CENTER_VERTICAL;
        v.setLayoutParams(p);
    }

    /** Indented dialog body: the given message view with a progress bar under it. */
    public static LinearLayout progressBox(Context c, TextView message) {
        LinearLayout box = column(c);
        box.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        box.addView(message);
        android.widget.ProgressBar pb = new android.widget.ProgressBar(c);
        pb.setIndeterminate(true);
        add(box, pb, 3);
        return box;
    }
}
