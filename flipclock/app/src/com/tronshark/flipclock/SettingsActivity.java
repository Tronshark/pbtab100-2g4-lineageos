package com.tronshark.flipclock;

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

/**
 * Plain-code settings screen (no XML/layout dependencies) for the clock face.
 * Changes are saved to SharedPreferences and picked up by the clock view.
 */
public class SettingsActivity extends Activity {

    private FlipClockView preview;
    private LinearLayout root;
    private FrameLayout previewFrame;
    private TextView sizeLabel;
    private SeekBar sizeSeek;
    private boolean previewLandscape = false;

    private static final String EXTRA_PREVIEW_LANDSCAPE = "preview_landscape";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        previewLandscape = getIntent().getBooleanExtra(EXTRA_PREVIEW_LANDSCAPE, false);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF111215);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, dp(12), pad, dp(28));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addTitle("Flip Clock settings");
        addSubtitle("Changes apply to the screen saver and preview.");

        addSection("Preview (device ratio)");
        addPreview();

        addSection("Clock size");
        addSizeSlider();

        addSection("Background color");
        addBgChoices();

        addSection("Clock style / color");
        addThemeChoices();

        addSection("Accent color (AM/PM, date, colon)");
        addAccentPicker();

        addSection("Battery / charging");
        addChoiceRow(new String[] { "Show below date", "Show at bottom", "Hidden" },
                new String[] { Prefs.BATTERY_BELOW, Prefs.BATTERY_BOTTOM, Prefs.BATTERY_HIDDEN },
                Prefs.KEY_BATTERY, Prefs.batteryMode(this));

        addSection("Time format");
        addChoiceRow(new String[] { "System default", "12-hour", "24-hour" },
                new String[] { Prefs.TIME_SYSTEM, Prefs.TIME_12, Prefs.TIME_24 },
                Prefs.KEY_TIME_FORMAT, Prefs.timeFormat(this));

        addSection("Date format");
        addChoiceRow(new String[] { "System default", "Short (Sat, Dec 6)", "Long (Saturday, December 6, 2026)", "Medium (Dec 6, 2026)", "Numeric", "ISO (2026-12-06)", "Hidden" },
                new String[] { Prefs.DATE_SYSTEM, Prefs.DATE_SHORT, Prefs.DATE_LONG, Prefs.DATE_MEDIUM, Prefs.DATE_NUMERIC, Prefs.DATE_ISO, Prefs.DATE_NONE },
                Prefs.KEY_DATE_FORMAT, Prefs.dateFormat(this));

        addSection("");
        TextView hint = new TextView(this);
        hint.setText("Tip: size is saved separately for portrait and landscape. "
                + "Use the preview toggle above to adjust each one. "
                + "The screen saver uses these settings automatically.");
        hint.setTextColor(0xFF8A8F98);
        hint.setTextSize(13f);
        hint.setLineSpacing(0f, 1.2f);
        root.addView(hint);

        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (preview != null) preview.start();
    }

    @Override
    protected void onPause() {
        if (preview != null) preview.stop();
        super.onPause();
    }

    private void addPreview() {
        // Orientation toggle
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

        preview = new FlipClockView(this);
        previewFrame.addView(preview, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(previewFrame);
        applyPreviewOrientation(false);

        View.OnClickListener toggle = new View.OnClickListener() {
            @Override public void onClick(View v) {
                previewLandscape = (v == landscapeBtn);
                applyPreviewOrientation(true);
                styleToggle(portraitBtn, !previewLandscape);
                styleToggle(landscapeBtn, previewLandscape);
                syncSizeSlider();
            }
        };
        portraitBtn.setOnClickListener(toggle);
        landscapeBtn.setOnClickListener(toggle);
        styleToggle(portraitBtn, !previewLandscape);
        styleToggle(landscapeBtn, previewLandscape);
    }

    private void applyPreviewOrientation(boolean refresh) {
        // Use the real device screen metrics so the preview matches the device ratio.
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int screenW = dm.widthPixels;
        int screenH = dm.heightPixels;
        int deviceW = Math.min(screenW, screenH);
        int deviceH = Math.max(screenW, screenH);

        int availW = dm.widthPixels - dp(32);
        int frameW;
        int frameH;
        if (previewLandscape) {
            frameW = availW;
            frameH = Math.round(frameW * (deviceW / (float) deviceH));
        } else {
            // Don't make portrait preview absurdly tall; cap height.
            int maxH = Math.round(dm.heightPixels * 0.52f);
            frameH = maxH;
            frameW = Math.round(frameH * (deviceW / (float) deviceH));
            if (frameW > availW) {
                frameW = availW;
                frameH = Math.round(frameW * (deviceH / (float) deviceW));
            }
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(frameW, frameH);
        lp.topMargin = dp(10);
        lp.bottomMargin = dp(8);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        previewFrame.setLayoutParams(lp);
        previewFrame.requestLayout();
        if (refresh && preview != null) {
            preview.reloadPrefs();
            preview.invalidate();
        }
    }

    private void addSizeSlider() {
        sizeLabel = new TextView(this);
        sizeLabel.setTextColor(0xFFD5D8DD);
        sizeLabel.setTextSize(14f);
        root.addView(sizeLabel);

        sizeSeek = new SeekBar(this);
        sizeSeek.setMax(Prefs.MAX_SIZE - Prefs.MIN_SIZE);
        sizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int v = Prefs.MIN_SIZE + progress;
                sizeLabel.setText(sizeLabelText(v));
                if (fromUser) {
                    String key = previewLandscape ? Prefs.KEY_CLOCK_SIZE_LANDSCAPE : Prefs.KEY_CLOCK_SIZE_PORTRAIT;
                    Prefs.putInt(SettingsActivity.this, key, v);
                    refreshPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        lp.bottomMargin = dp(4);
        root.addView(sizeSeek, lp);

        TextView hint = new TextView(this);
        hint.setText("This slider adjusts the size for the preview mode shown above (portrait or landscape). Each mode is saved separately.");
        hint.setTextColor(0xFF8A8F98);
        hint.setTextSize(12f);
        root.addView(hint);

        syncSizeSlider();
    }

    private void syncSizeSlider() {
        int v = previewLandscape ? Prefs.clockSizeLandscape(this) : Prefs.clockSizePortrait(this);
        if (sizeSeek != null) sizeSeek.setProgress(v - Prefs.MIN_SIZE);
        if (sizeLabel != null) sizeLabel.setText(sizeLabelText(v));
    }

    private String sizeLabelText(int v) {
        return (previewLandscape ? "Landscape" : "Portrait") + " size: " + v + "%";
    }

    private void addTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFFF2F2F2);
        tv.setTextSize(24f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(tv);
    }

    private void addSubtitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFF9AA0AA);
        tv.setTextSize(14f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(4);
        root.addView(tv, lp);
    }

    private void addSection(String text) {
        if (text == null || text.isEmpty()) return;
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFFE2E5EA);
        tv.setTextSize(16f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        lp.bottomMargin = dp(8);
        root.addView(tv, lp);
    }

    private void addBgChoices() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int current = Prefs.bgColor(this);
        for (int i = 0; i < Prefs.BG_COLORS.length; i++) {
            final int color = Prefs.BG_COLORS[i];
            final String name = Prefs.BG_NAMES[i];
            TextView swatch = new TextView(this);
            swatch.setText(name);
            swatch.setTextSize(11f);
            swatch.setGravity(Gravity.CENTER);
            swatch.setPadding(dp(6), dp(10), dp(6), dp(10));
            swatch.setTextColor(isLight(color) ? 0xFF222222 : 0xFFEAEAEA);
            GradientDrawable d = new GradientDrawable();
            d.setColor(color);
            d.setCornerRadius(dp(10));
            d.setStroke(dp(current == color ? 3 : 1), current == color ? 0xFF4DA3FF : 0xFF55585E);
            swatch.setBackground(d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            swatch.setLayoutParams(lp);
            swatch.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.putInt(SettingsActivity.this, Prefs.KEY_BG, color);
                    refreshPreview();
                    rebuild();
                }
            });
            row.addView(swatch);
        }
        root.addView(row);
    }

    private void addThemeChoices() {
        String current = Prefs.theme(this);
        LinearLayout row = null;
        for (int i = 0; i < Prefs.THEMES.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = dp(4);
                root.addView(row, rlp);
            }
            final Prefs.Theme t = Prefs.THEMES[i];
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(8), dp(10), dp(8), dp(10));
            GradientDrawable d = new GradientDrawable();
            d.setColor(t.cardBottom);
            d.setCornerRadius(dp(10));
            boolean selected = t.id.equals(current);
            d.setStroke(dp(selected ? 3 : 1), selected ? 0xFF4DA3FF : 0xFF44474D);
            card.setBackground(d);

            TextView sample = new TextView(this);
            sample.setText("12");
            sample.setTextColor(t.digit);
            sample.setTextSize(22f);
            sample.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
            sample.setGravity(Gravity.CENTER);
            card.addView(sample);

            TextView label = new TextView(this);
            label.setText(t.label);
            label.setTextColor(isLight(t.cardBottom) ? 0xFF333333 : 0xFFBFC5CE);
            label.setTextSize(11f);
            label.setGravity(Gravity.CENTER);
            card.addView(label);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            card.setLayoutParams(lp);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.putString(SettingsActivity.this, Prefs.KEY_THEME, t.id);
                    refreshPreview();
                    rebuild();
                }
            });
            row.addView(card);
        }
    }

    private void addAccentPicker() {
        final boolean enabled = Prefs.accentEnabled(this);
        final int color = Prefs.accentColor(this);

        final TextView swatch = new TextView(this);
        swatch.setText(enabled ? "  Accent: ON  " : "  Accent: OFF (default)  ");
        swatch.setTextSize(14f);
        swatch.setPadding(dp(12), dp(10), dp(12), dp(10));
        swatch.setTextColor(isLight(color) ? 0xFF222222 : 0xFFF2F2F2);
        GradientDrawable sd = new GradientDrawable();
        sd.setColor(enabled ? color : 0xFF2A2D33);
        sd.setCornerRadius(dp(10));
        sd.setStroke(dp(1), 0xFF55585E);
        swatch.setBackground(sd);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = dp(8);
        root.addView(swatch, slp);

        final Button toggle = makeActionButton(enabled ? "Disable custom accent (use default)" : "Enable custom accent color");
        root.addView(toggle);

        final LinearLayout sliders = new LinearLayout(this);
        sliders.setOrientation(LinearLayout.VERTICAL);
        sliders.setVisibility(enabled ? View.VISIBLE : View.GONE);
        root.addView(sliders);

        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !Prefs.accentEnabled(SettingsActivity.this);
                Prefs.putBoolean(SettingsActivity.this, Prefs.KEY_ACCENT_ENABLED, now);
                refreshPreview();
                rebuild();
            }
        });

        final TextView hex = new TextView(this);
        hex.setTextColor(0xFFBFC5CE);
        hex.setTextSize(13f);
        sliders.addView(hex);

        final int[] rgb = new int[] { Color.red(color), Color.green(color), Color.blue(color) };
        final String[] names = new String[] { "Red", "Green", "Blue" };
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            final TextView lab = new TextView(this);
            lab.setText(names[i] + ": " + rgb[i]);
            lab.setTextColor(0xFFD5D8DD);
            lab.setTextSize(13f);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = dp(6);
            sliders.addView(lab, llp);

            SeekBar sb = new SeekBar(this);
            sb.setMax(255);
            sb.setProgress(rgb[i]);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    rgb[idx] = progress;
                    lab.setText(names[idx] + ": " + progress);
                    int c = Color.rgb(rgb[0], rgb[1], rgb[2]);
                    hex.setText(String.format("#%06X", (0xFFFFFF & c)));
                    swatch.setText("  Accent: ON  ");
                    swatch.setTextColor(isLight(c) ? 0xFF222222 : 0xFFF2F2F2);
                    GradientDrawable gd = (GradientDrawable) swatch.getBackground();
                    gd.setColor(c);
                    if (fromUser) {
                        Prefs.putInt(SettingsActivity.this, Prefs.KEY_ACCENT, c);
                        Prefs.putBoolean(SettingsActivity.this, Prefs.KEY_ACCENT_ENABLED, true);
                        refreshPreview();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            sliders.addView(sb);
        }
        hex.setText(String.format("#%06X", (0xFFFFFF & Color.rgb(rgb[0], rgb[1], rgb[2]))));

        TextView presetLabel = new TextView(this);
        presetLabel.setText("Quick presets:");
        presetLabel.setTextColor(0xFF8A8F98);
        presetLabel.setTextSize(12f);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(10);
        sliders.addView(presetLabel, plp);

        LinearLayout prow = new LinearLayout(this);
        prow.setOrientation(LinearLayout.HORIZONTAL);
        final int[] presets = new int[] { 0xFF7FC6FF, 0xFFFFB74D, 0xFF81C784, 0xFFFF8A80, 0xFFCE93D8, 0xFFFFFFFF, 0xFFB0BEC5 };
        for (int i = 0; i < presets.length; i++) {
            final int pc = presets[i];
            TextView p = new TextView(this);
            p.setText("   ");
            GradientDrawable pd = new GradientDrawable();
            pd.setColor(pc);
            pd.setCornerRadius(dp(14));
            pd.setStroke(dp(1), 0xFF666666);
            p.setBackground(pd);
            p.setPadding(dp(10), dp(10), dp(10), dp(10));
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp2.setMargins(dp(4), dp(6), dp(4), 0);
            p.setLayoutParams(lp2);
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.putInt(SettingsActivity.this, Prefs.KEY_ACCENT, pc);
                    Prefs.putBoolean(SettingsActivity.this, Prefs.KEY_ACCENT_ENABLED, true);
                    refreshPreview();
                    rebuild();
                }
            });
            prow.addView(p);
        }
        sliders.addView(prow);
    }

    private void addChoiceRow(String[] labels, final String[] values, final String key, String current) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            final String value = values[i];
            final String label = labels[i];
            boolean selected = value.equals(current);
            TextView tv = new TextView(this);
            tv.setText((selected ? "[*]  " : "[ ]  ") + label);
            tv.setTextSize(15f);
            tv.setTextColor(selected ? 0xFF7FC6FF : 0xFFD5D8DD);
            tv.setPadding(dp(8), dp(10), dp(8), dp(10));
            tv.setBackgroundColor(selected ? 0xFF1E2A36 : 0x00000000);
            tv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.putString(SettingsActivity.this, key, value);
                    refreshPreview();
                    rebuild();
                }
            });
            wrap.addView(tv);
        }
        root.addView(wrap);
    }

    private Button makeActionButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xFFECEEF2);
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xFF2A2D33);
        d.setCornerRadius(dp(10));
        d.setStroke(dp(1), 0xFF44484F);
        b.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(4);
        b.setLayoutParams(lp);
        return b;
    }

    private Button makeSmallToggle(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14f);
        b.setPadding(dp(8), dp(10), dp(8), dp(10));
        return b;
    }

    private void styleToggle(Button b, boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(selected ? 0xFF24486E : 0xFF2A2D33);
        d.setCornerRadius(dp(10));
        d.setStroke(dp(1), selected ? 0xFF5AA8FF : 0xFF44484F);
        b.setBackground(d);
        b.setTextColor(selected ? 0xFFFFFFFF : 0xFFBFC5CE);
    }

    private void refreshPreview() {
        if (preview != null) preview.reloadPrefs();
    }

    private void rebuild() {
        Intent i = getIntent();
        i.putExtra(EXTRA_PREVIEW_LANDSCAPE, previewLandscape);
        finish();
        overridePendingTransition(0, 0);
        startActivity(i);
        overridePendingTransition(0, 0);
    }

    private boolean isLight(int c) {
        int r = Color.red(c);
        int g = Color.green(c);
        int b = Color.blue(c);
        return (r * 299 + g * 587 + b * 114) / 1000 >= 140;
    }

    private int dp(int v) {
        float d = getResources().getDisplayMetrics().density;
        return Math.round(v * d);
    }
}
