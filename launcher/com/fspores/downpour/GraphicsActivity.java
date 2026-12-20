package com.fspores.downpour;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;

/** Graphics / tuning screen -> cvars.txt + env (applied by GameActivity). */
public class GraphicsActivity extends LocaleHelper.LocalizedActivity {

    private static final int BG = 0xFF0A0A0C;
    private static final int CARD = 0xFF16161B;
    private static final int TEXT = 0xFFDDDDDD;
    private static final int DIM = 0xFF888888;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        setContentView(buildUi());
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 56, 40, 40);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText(R.string.graphics_title);
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT);
        root.addView(title);

        TextView note = new TextView(this);
        note.setText(R.string.graphics_note);
        note.setTextSize(12);
        note.setTextColor(DIM);
        note.setPadding(0, 6, 0, 18);
        root.addView(note);

        chk(root, R.string.fps_overlay, R.string.fps_overlay_sub,
                CvarsStore.get(this, "fps_overlay", false),
                v -> CvarsStore.set(this, "fps_overlay", v));

        // --- target frame rate: dynamic resolution keeps it automatically ---
        TextView fpsLabel = new TextView(this);
        fpsLabel.setText(R.string.target_fps);
        fpsLabel.setTextSize(14);
        fpsLabel.setTextColor(TEXT);
        fpsLabel.setPadding(0, 20, 0, 4);
        root.addView(fpsLabel);
        final int[] FPS = {30, 60};
        android.widget.Spinner fps = new android.widget.Spinner(this);
        fps.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{getString(R.string.target_fps_30), getString(R.string.target_fps_60)}));
        int curFps = CvarsStore.getStr(this, "target_fps", "30").equals("60") ? 1 : 0;
        fps.setSelection(curFps);
        final boolean[] firstFps = {true};
        fps.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (firstFps[0]) { firstFps[0] = false; return; }
                CvarsStore.setStr(GraphicsActivity.this, "target_fps", Integer.toString(FPS[position]));
            }
            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        root.addView(fps);
        TextView fpsNote = new TextView(this);
        fpsNote.setText(R.string.target_fps_sub);
        fpsNote.setTextSize(12);
        fpsNote.setTextColor(DIM);
        fpsNote.setPadding(0, 4, 0, 0);
        root.addView(fpsNote);

        chk(root, R.string.async_shaders, R.string.async_shaders_sub,
                CvarsStore.get(this, "async_shaders", true),
                v -> CvarsStore.set(this, "async_shaders", v));

        // --- present effect (how the guest frame is scaled to the screen) ---
        TextView peLabel = new TextView(this);
        peLabel.setText(R.string.present_effect);
        peLabel.setTextSize(14);
        peLabel.setTextColor(TEXT);
        peLabel.setPadding(0, 20, 0, 4);
        root.addView(peLabel);
        final String[] EFFECTS = {"bilinear", "cas", "sgsr"};
        android.widget.Spinner pe = new android.widget.Spinner(this);
        pe.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, EFFECTS));
        String curEff = CvarsStore.getStr(this, "present_effect", "bilinear");
        for (int i = 0; i < EFFECTS.length; i++) if (EFFECTS[i].equals(curEff)) pe.setSelection(i);
        final boolean[] firstPe = {true};
        pe.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (firstPe[0]) { firstPe[0] = false; return; }
                CvarsStore.setStr(GraphicsActivity.this, "present_effect", EFFECTS[position]);
            }
            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        root.addView(pe);
        TextView peNote = new TextView(this);
        peNote.setText(R.string.present_effect_sub);
        peNote.setTextSize(12);
        peNote.setTextColor(DIM);
        peNote.setPadding(0, 4, 0, 0);
        root.addView(peNote);

        chk(root, R.string.turbo, R.string.turbo_sub,
                CvarsStore.get(this, "turbo", false),
                v -> CvarsStore.set(this, "turbo", v));

        TextView tuLabel = new TextView(this);
        tuLabel.setText(R.string.tu_debug);
        tuLabel.setTextSize(13);
        tuLabel.setTypeface(Typeface.DEFAULT_BOLD);
        tuLabel.setTextColor(TEXT);
        tuLabel.setPadding(0, 24, 0, 4);
        root.addView(tuLabel);

        EditText tu = new EditText(this);
        tu.setText(CvarsStore.getStr(this, "tu_debug", ""));
        tu.setTextColor(TEXT);
        tu.setTextSize(13);
        tu.setBackgroundColor(CARD);
        tu.setPadding(20, 14, 20, 14);
        root.addView(tu);
        tu.setOnFocusChangeListener((v, has) -> {
            if (!has) CvarsStore.setStr(this, "tu_debug", ((EditText) v).getText().toString().trim());
        });

        Button save = new Button(this);
        save.setText(R.string.save);
        save.setTextColor(TEXT);
        save.setTextSize(14);
        save.setBackgroundColor(0xFF8B0000);
        save.setPadding(24, 20, 24, 20);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = 32;
        save.setLayoutParams(p);
        save.setOnClickListener(v -> {
            CvarsStore.setStr(this, "tu_debug", tu.getText().toString().trim());
            finish();
        });
        root.addView(save);

        return scroll;
    }

    private void chk(LinearLayout root, int titleRes, int subRes, boolean val, final Cb cb) {
        CheckBox c = new CheckBox(this);
        c.setText(titleRes);
        c.setTextSize(14);
        c.setTextColor(TEXT);
        c.setChecked(val);
        c.setOnCheckedChangeListener((b, v) -> cb.run(v));
        c.setPadding(0, 12, 0, 0);
        root.addView(c);

        TextView s = new TextView(this);
        s.setText(subRes);
        s.setTextSize(12);
        s.setTextColor(DIM);
        s.setPadding(48, 0, 0, 0);
        root.addView(s);
    }

    private interface Cb {
        void run(boolean v);
    }
}
