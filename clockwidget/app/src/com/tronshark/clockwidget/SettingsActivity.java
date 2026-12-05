package com.tronshark.clockwidget;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class SettingsActivity extends Activity {

    private ClockWidgetView preview;
    private FrameLayout previewFrame;
    private LinearLayout root;
    private boolean previewLandscape = false;
    private String selected = Prefs.TIME;

    private TextView selLabel;
    private Button visBtn;
    private SeekBar xSeek, ySeek, sizeSeek;
    private TextView xLabel, yLabel, sizeLabel;
    private TextView colorHex;
    private final int[] rgb = new int[] { 255, 255, 255 };
    private SeekBar rSeek, gSeek, bSeek;
    private TextView rLabel, gLabel, bLabel;
    private View colorSwatch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF111215);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, dp(12), pad, dp(28));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addTitle("Clock Widget");
        addSub("Drag elements in the preview. Use sliders for precise placement. Portrait and landscape are saved separately.");

        addSection("Preview (device ratio)");
        addPreview();

        addSection("Element");
        addElementSelector();

        addSection("Selected element");
        addElementControls();

        addSection("Color");
        addColorControls();

        addSection("Background");
        addBgChoices();

        addSection("Time format");
        addChoiceRow(new String[] { "System default", "12-hour", "24-hour" },
                new String[] { Prefs.TIME_SYSTEM, Prefs.TIME_12, Prefs.TIME_24 },
                "time");

        addSection("Date format");
        addChoiceRow(new String[] { "System default", "Short", "Long", "Medium", "Numeric", "ISO", "Hidden" },
                new String[] { Prefs.DATE_SYSTEM, Prefs.DATE_SHORT, Prefs.DATE_LONG, Prefs.DATE_MEDIUM, Prefs.DATE_NUMERIC, Prefs.DATE_ISO, Prefs.DATE_NONE },
                "date");

        Button full = makeButton("Fullscreen preview (tap to close)");
        full.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(SettingsActivity.this, PreviewActivity.class)); }
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(20);
        root.addView(full, flp);

        setContentView(scroll);
        syncControls();
    }

    @Override protected void onResume() { super.onResume(); if (preview != null) preview.start(); syncControls(); }
    @Override protected void onPause() { if (preview != null) preview.stop(); super.onPause(); }

    private void addPreview() {
        LinearLayout toggleRow = new LinearLayout(this);
        toggleRow.setOrientation(LinearLayout.HORIZONTAL);
        final Button portraitBtn = makeSmallToggle("Portrait");
        final Button landscapeBtn = makeSmallToggle("Landscape");
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp.setMargins(0, 0, dp(6), 0);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp2.setMargins(dp(6), 0, 0, 0);
        toggleRow.addView(portraitBtn, blp);
        toggleRow.addView(landscapeBtn, blp2);
        root.addView(toggleRow);

        previewFrame = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.BLACK);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0xFF33363C);
        previewFrame.setBackground(bg);
        previewFrame.setClipToOutline(true);

        preview = new ClockWidgetView(this);
        preview.setEditMode(true);
        preview.setSelected(selected);
        preview.setOnSelectionChanged(new ClockWidgetView.OnSelectionChanged() {
            @Override public void onSelected(String element) { selected = element; syncControls(); }
            @Override public void onMoved(String element) { if (element.equals(selected)) syncPositionControls(); }
        });
        previewFrame.addView(preview, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(previewFrame);
        applyPreviewOrientation();

        View.OnClickListener toggle = new View.OnClickListener() {
            @Override public void onClick(View v) {
                previewLandscape = (v == landscapeBtn);
                styleToggle(portraitBtn, !previewLandscape);
                styleToggle(landscapeBtn, previewLandscape);
                applyPreviewOrientation();
                preview.reload();
                syncControls();
            }
        };
        portraitBtn.setOnClickListener(toggle);
        landscapeBtn.setOnClickListener(toggle);
        styleToggle(portraitBtn, true);
        styleToggle(landscapeBtn, false);
    }

    private void applyPreviewOrientation() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int deviceW = Math.min(dm.widthPixels, dm.heightPixels);
        int deviceH = Math.max(dm.widthPixels, dm.heightPixels);
        int availW = dm.widthPixels - dp(32);
        int frameW, frameH;
        if (previewLandscape) {
            frameW = availW;
            frameH = Math.round(frameW * (deviceW / (float) deviceH));
        } else {
            int maxH = Math.round(dm.heightPixels * 0.50f);
            frameH = maxH;
            frameW = Math.round(frameH * (deviceW / (float) deviceH));
            if (frameW > availW) { frameW = availW; frameH = Math.round(frameW * (deviceH / (float) deviceW)); }
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(frameW, frameH);
        lp.topMargin = dp(10); lp.bottomMargin = dp(8); lp.gravity = Gravity.CENTER_HORIZONTAL;
        previewFrame.setLayoutParams(lp);
    }

    private void addElementSelector() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < Prefs.ELEMENTS.length; i++) {
            final String el = Prefs.ELEMENTS[i];
            Button b = makeSmallToggle(Prefs.ELEMENT_LABELS[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selected = el; if (preview != null) preview.setSelected(el); syncControls(); }
            });
            b.setTag("el_" + el);
            row.addView(b);
        }
        root.addView(row);

        selLabel = new TextView(this);
        selLabel.setTextColor(0xFF9AA0AA);
        selLabel.setTextSize(13f);
        selLabel.setPadding(0, dp(8), 0, 0);
        root.addView(selLabel);
    }

    private void addElementControls() {
        visBtn = makeButton("Visible: ON");
        visBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !Prefs.visible(SettingsActivity.this, selected, previewLandscape);
                Prefs.setVisible(SettingsActivity.this, selected, previewLandscape, now);
                refreshPreview(); syncControls();
            }
        });
        root.addView(visBtn);

        xLabel = makeLabel("X"); root.addView(xLabel);
        xSeek = makeSeek(100, new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { if (u) { Prefs.setX(SettingsActivity.this, selected, previewLandscape, p); xLabel.setText("X: " + p + "%"); refreshPreview(); } }
            public void onStartTrackingTouch(SeekBar s) {} public void onStopTrackingTouch(SeekBar s) {}
        }); root.addView(xSeek);

        yLabel = makeLabel("Y"); root.addView(yLabel);
        ySeek = makeSeek(100, new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { if (u) { Prefs.setY(SettingsActivity.this, selected, previewLandscape, p); yLabel.setText("Y: " + p + "%"); refreshPreview(); } }
            public void onStartTrackingTouch(SeekBar s) {} public void onStopTrackingTouch(SeekBar s) {}
        }); root.addView(ySeek);

        sizeLabel = makeLabel("Size"); root.addView(sizeLabel);
        sizeSeek = makeSeek(190, new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { int v = 10 + p; if (u) { Prefs.setSize(SettingsActivity.this, selected, previewLandscape, v); sizeLabel.setText("Size: " + v + "%"); refreshPreview(); } }
            public void onStartTrackingTouch(SeekBar s) {} public void onStopTrackingTouch(SeekBar s) {}
        }); root.addView(sizeSeek);

        Button reset = makeButton("Reset selected element");
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Prefs.resetElement(SettingsActivity.this, selected, previewLandscape); refreshPreview(); syncControls(); }
        });
        root.addView(reset);
    }

    private void addColorControls() {
        colorSwatch = new View(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
        slp.bottomMargin = dp(8);
        root.addView(colorSwatch, slp);

        colorHex = new TextView(this);
        colorHex.setTextColor(0xFFBFC5CE);
        colorHex.setTextSize(13f);
        root.addView(colorHex);

        rLabel = makeLabel("Red"); root.addView(rLabel);
        rSeek = makeSeek(255, colorSeekListener(0, rLabel, "Red")); root.addView(rSeek);
        gLabel = makeLabel("Green"); root.addView(gLabel);
        gSeek = makeSeek(255, colorSeekListener(1, gLabel, "Green")); root.addView(gSeek);
        bLabel = makeLabel("Blue"); root.addView(bLabel);
        bSeek = makeSeek(255, colorSeekListener(2, bLabel, "Blue")); root.addView(bSeek);

        TextView presetLabel = new TextView(this);
        presetLabel.setText("Presets:");
        presetLabel.setTextColor(0xFF8A8F98); presetLabel.setTextSize(12f);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(8); root.addView(presetLabel, plp);

        LinearLayout prow = new LinearLayout(this); prow.setOrientation(LinearLayout.HORIZONTAL);
        final int[] presets = new int[] { 0xFFFFFFFF, 0xFFF2F2F2, 0xFFB0B6BF, 0xFF7FC6FF, 0xFFFFB74D, 0xFF81C784, 0xFFFF8A80, 0xFFCE93D8 };
        for (int i = 0; i < presets.length; i++) {
            final int pc = presets[i];
            TextView p = new TextView(this);
            GradientDrawable pd = new GradientDrawable(); pd.setColor(pc); pd.setCornerRadius(dp(14)); pd.setStroke(dp(1), 0xFF666666);
            p.setBackground(pd);
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(dp(32), dp(32));
            lp2.setMargins(dp(4), dp(6), dp(4), 0); p.setLayoutParams(lp2);
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Prefs.setColor(SettingsActivity.this, selected, previewLandscape, pc); refreshPreview(); syncControls(); }
            });
            prow.addView(p);
        }
        root.addView(prow);
    }

    private SeekBar.OnSeekBarChangeListener colorSeekListener(final int idx, final TextView label, final String name) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                rgb[idx] = progress;
                label.setText(name + ": " + progress);
                int c = Color.rgb(rgb[0], rgb[1], rgb[2]);
                colorHex.setText(String.format("#%06X", (0xFFFFFF & c)));
                applySwatch(c);
                if (fromUser) { Prefs.setColor(SettingsActivity.this, selected, previewLandscape, c); refreshPreview(); }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
    }

    private void addBgChoices() {
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        final int[] colors = new int[] { Color.BLACK, 0xFF101114, 0xFF1A1A1A, 0xFF0E1520, 0xFF1C1414, 0xFFF2F2F2 };
        final String[] names = new String[] { "Black", "Dark", "Gray", "Navy", "Red", "White" };
        int current = Prefs.bg(this);
        for (int i = 0; i < colors.length; i++) {
            final int color = colors[i];
            TextView swatch = new TextView(this);
            swatch.setText(names[i]); swatch.setTextSize(11f); swatch.setGravity(Gravity.CENTER);
            swatch.setPadding(dp(6), dp(10), dp(6), dp(10));
            swatch.setTextColor(isLight(color) ? 0xFF222222 : 0xFFEAEAEA);
            GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(10));
            d.setStroke(dp(current == color ? 3 : 1), current == color ? 0xFF4DA3FF : 0xFF55585E);
            swatch.setBackground(d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), 0, dp(3), 0); swatch.setLayoutParams(lp);
            swatch.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Prefs.setBg(SettingsActivity.this, color); refreshPreview(); rebuild(); }
            });
            row.addView(swatch);
        }
        root.addView(row);
    }

    private void addChoiceRow(String[] labels, final String[] values, final String which) {
        LinearLayout wrap = new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL);
        String current = "time".equals(which) ? Prefs.timeFormat(this) : Prefs.dateFormat(this);
        for (int i = 0; i < labels.length; i++) {
            final String value = values[i];
            boolean selectedOpt = value.equals(current);
            TextView tv = new TextView(this);
            tv.setText((selectedOpt ? "[*]  " : "[ ]  ") + labels[i]);
            tv.setTextSize(15f);
            tv.setTextColor(selectedOpt ? 0xFF7FC6FF : 0xFFD5D8DD);
            tv.setPadding(dp(8), dp(10), dp(8), dp(10));
            tv.setBackgroundColor(selectedOpt ? 0xFF1E2A36 : 0x00000000);
            tv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if ("time".equals(which)) Prefs.setTimeFormat(SettingsActivity.this, value);
                    else Prefs.setDateFormat(SettingsActivity.this, value);
                    refreshPreview(); rebuild();
                }
            });
            wrap.addView(tv);
        }
        root.addView(wrap);
    }

    private void syncControls() {
        boolean land = previewLandscape;
        selLabel.setText("Selected: " + labelFor(selected) + "  (" + (land ? "landscape" : "portrait") + ")");
        for (int i = 0; i < Prefs.ELEMENTS.length; i++) {
            String el = Prefs.ELEMENTS[i];
            Button b = (Button) root.findViewWithTag("el_" + el);
            // not found by tag in this simple layout; style by scan not needed
        }
        // style selector buttons by walking
        styleSelectorButtons();
        boolean vis = Prefs.visible(this, selected, land);
        visBtn.setText("Visible: " + (vis ? "ON" : "OFF"));
        syncPositionControls();
        syncColorControls();
        if (preview != null) { preview.setSelected(selected); preview.reload(); }
    }

    private void styleSelectorButtons() {
        // find buttons tagged in element selector row (they're in root children)
        // easier: iterate all views
        styleSelectorButtonsRecursive(root);
    }
    private void styleSelectorButtonsRecursive(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            Object tag = v.getTag();
            if (tag instanceof String && ((String) tag).startsWith("el_")) {
                String el = ((String) tag).substring(3);
                styleToggle((Button) v, el.equals(selected));
            } else if (v instanceof ViewGroup) {
                styleSelectorButtonsRecursive((ViewGroup) v);
            }
        }
    }

    private void syncPositionControls() {
        boolean land = previewLandscape;
        int x = Prefs.x(this, selected, land);
        int y = Prefs.y(this, selected, land);
        int s = Prefs.size(this, selected, land);
        if (xSeek != null) xSeek.setProgress(x);
        if (ySeek != null) ySeek.setProgress(y);
        if (sizeSeek != null) sizeSeek.setProgress(s - 10);
        if (xLabel != null) xLabel.setText("X: " + x + "%");
        if (yLabel != null) yLabel.setText("Y: " + y + "%");
        if (sizeLabel != null) sizeLabel.setText("Size: " + s + "%");
    }

    private void syncColorControls() {
        int c = Prefs.color(this, selected, previewLandscape);
        rgb[0] = Color.red(c); rgb[1] = Color.green(c); rgb[2] = Color.blue(c);
        if (rSeek != null) rSeek.setProgress(rgb[0]);
        if (gSeek != null) gSeek.setProgress(rgb[1]);
        if (bSeek != null) bSeek.setProgress(rgb[2]);
        if (rLabel != null) rLabel.setText("Red: " + rgb[0]);
        if (gLabel != null) gLabel.setText("Green: " + rgb[1]);
        if (bLabel != null) bLabel.setText("Blue: " + rgb[2]);
        if (colorHex != null) colorHex.setText(String.format("#%06X", (0xFFFFFF & c)));
        applySwatch(c);
    }

    private void applySwatch(int c) {
        if (colorSwatch == null) return;
        GradientDrawable d = new GradientDrawable();
        d.setColor(c); d.setCornerRadius(dp(8)); d.setStroke(dp(1), 0xFF666666);
        colorSwatch.setBackground(d);
    }

    private void refreshPreview() { if (preview != null) preview.reload(); }

    private void rebuild() {
        // preserve preview orientation by storing in a static? simpler: use intent
        // but we don't need rebuild for most things; keep for bg/format.
        // just refresh
        refreshPreview();
        syncControls();
    }

    private String labelFor(String el) {
        for (int i = 0; i < Prefs.ELEMENTS.length; i++) if (Prefs.ELEMENTS[i].equals(el)) return Prefs.ELEMENT_LABELS[i];
        return el;
    }

    private TextView makeLabel(String t) {
        TextView tv = new TextView(this); tv.setText(t); tv.setTextColor(0xFFD5D8DD); tv.setTextSize(13f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6); tv.setLayoutParams(lp); return tv;
    }
    private SeekBar makeSeek(int max, SeekBar.OnSeekBarChangeListener l) {
        SeekBar sb = new SeekBar(this); sb.setMax(max); sb.setOnSeekBarChangeListener(l); return sb;
    }
    private void addTitle(String t) { TextView tv = new TextView(this); tv.setText(t); tv.setTextColor(0xFFF2F2F2); tv.setTextSize(24f); tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); root.addView(tv); }
    private void addSub(String t) { TextView tv = new TextView(this); tv.setText(t); tv.setTextColor(0xFF9AA0AA); tv.setTextSize(13f); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.topMargin=dp(4); lp.bottomMargin=dp(4); root.addView(tv, lp); }
    private void addSection(String t) { TextView tv = new TextView(this); tv.setText(t); tv.setTextColor(0xFFE2E5EA); tv.setTextSize(16f); tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.topMargin=dp(16); lp.bottomMargin=dp(8); root.addView(tv, lp); }
    private Button makeButton(String t) { Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setTextColor(0xFFECEEF2); GradientDrawable d = new GradientDrawable(); d.setColor(0xFF2A2D33); d.setCornerRadius(dp(10)); d.setStroke(dp(1), 0xFF44484F); b.setBackground(d); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.topMargin=dp(4); lp.bottomMargin=dp(4); b.setLayoutParams(lp); return b; }
    private Button makeSmallToggle(String t) { Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setTextSize(13f); b.setPadding(dp(6), dp(10), dp(6), dp(10)); return b; }
    private void styleToggle(Button b, boolean selected) { GradientDrawable d = new GradientDrawable(); d.setColor(selected ? 0xFF24486E : 0xFF2A2D33); d.setCornerRadius(dp(10)); d.setStroke(dp(1), selected ? 0xFF5AA8FF : 0xFF44484F); b.setBackground(d); b.setTextColor(selected ? 0xFFFFFFFF : 0xFFBFC5CE); }
    private boolean isLight(int c) { int r = Color.red(c), g = Color.green(c), b = Color.blue(c); return (r * 299 + g * 587 + b * 114) / 1000 >= 140; }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
