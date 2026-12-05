package com.tronshark.flipclock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * A split-flap ("flip clock") clock face drawn entirely on a Canvas, so it
 * needs no layouts, images or fonts beyond the platform's built-in typefaces.
 *
 * Shows HH:MM (following the system 12/24-hour setting), the day of week and
 * date, and the live battery percentage with a charging indicator.
 */
public class FlipClockView extends View {

    private static final long FLIP_MS = 420L;

    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint seamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint seamHiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint digitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint colonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ampmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battNubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final int[] cur = new int[4];
    private final int[] old = new int[4];
    private final long[] flipStart = new long[4];
    private final boolean[] flipping = new boolean[4];

    private boolean initialized = false;
    private boolean is24h = false;
    private boolean pm = false;

    private int batteryPct = -1;
    private boolean charging = false;
    private boolean receiverRegistered = false;
    private boolean running = false;

    private String dateStr = "";
    private SimpleDateFormat dateFmt;
    private String dateFmtKey = null;
    private final StringBuilder sb = new StringBuilder(8);

    // Theme / prefs
    private int bg = Prefs.DEFAULT_BG;
    private Prefs.Theme theme = Prefs.THEMES[0];
    private String timeFormatPref = Prefs.TIME_SYSTEM;
    private String dateFormatPref = Prefs.DATE_SYSTEM;
    private int clockSizePortraitPct = Prefs.DEFAULT_SIZE;
    private int clockSizeLandscapePct = Prefs.DEFAULT_SIZE;
    private String batteryMode = Prefs.BATTERY_BELOW;
    private boolean accentEnabled = false;
    private int accentColor = 0xFF7FC6FF;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            updateTime();
            invalidate();
            long now = SystemClock.uptimeMillis();
            long delay = 1000L - (now % 1000L) + 8L;
            handler.postDelayed(this, delay);
        }
    };

    private final BroadcastReceiver battReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (level >= 0 && scale > 0) {
                batteryPct = Math.round(level * 100f / scale);
            }
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            invalidate();
        }
    };

    public FlipClockView(Context context) {
        super(context);
        reloadPrefs();
        buildPaints();
        applyTheme();
    }

    public void reloadPrefs() {
        Context c = getContext();
        bg = Prefs.bgColor(c);
        theme = Prefs.themeFor(c);
        timeFormatPref = Prefs.timeFormat(c);
        dateFormatPref = Prefs.dateFormat(c);
        clockSizePortraitPct = Prefs.clockSizePortrait(c);
        clockSizeLandscapePct = Prefs.clockSizeLandscape(c);
        batteryMode = Prefs.batteryMode(c);
        accentEnabled = Prefs.accentEnabled(c);
        accentColor = Prefs.accentColor(c);
        dateFmt = null;
        dateFmtKey = null;
        setBackgroundColor(bg);
        applyTheme();
        invalidate();
    }

    private void buildPaints() {
        cardPaint.setStyle(Paint.Style.FILL);

        outlinePaint.setStyle(Paint.Style.STROKE);

        Typeface tf = Typeface.create("sans-serif-black", Typeface.NORMAL);
        if (tf == null || tf.equals(Typeface.DEFAULT)) {
            tf = Typeface.create("sans-serif", Typeface.BOLD);
        }
        digitPaint.setTypeface(tf);
        digitPaint.setTextAlign(Paint.Align.CENTER);

        flapPaint.setTypeface(tf);
        flapPaint.setTextAlign(Paint.Align.CENTER);

        ampmPaint.setTextAlign(Paint.Align.CENTER);
        ampmPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        datePaint.setTextAlign(Paint.Align.CENTER);
        datePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));

        battTextPaint.setTextAlign(Paint.Align.LEFT);
        battTextPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));

        battOutlinePaint.setStyle(Paint.Style.STROKE);
        battFillPaint.setStyle(Paint.Style.FILL);
        battNubPaint.setStyle(Paint.Style.FILL);
        boltPaint.setStyle(Paint.Style.FILL);
    }

    private void applyTheme() {
        Prefs.Theme t = theme;
        outlinePaint.setColor(t.outline);
        seamPaint.setColor(t.seam);
        seamHiPaint.setColor(t.seamHi);
        digitPaint.setColor(t.digit);

        // Muted secondary colors so battery/charging is not eye-catching.
        boolean lightBg = isLightColor(bg);
        int muted = lightBg ? 0xFF6A6E74 : 0xFF7A7F87;
        int muted2 = lightBg ? 0xFF7A7E84 : 0xFF6C7179;
        int accent = accentEnabled ? accentColor : muted;
        int accent2 = accentEnabled ? accentColor : muted2;
        colonPaint.setColor(accent2);
        ampmPaint.setColor(accent);
        datePaint.setColor(accent);
        battTextPaint.setColor(muted2);
        battOutlinePaint.setColor(muted2);
        battNubPaint.setColor(muted2);
        // subtle fill; charging uses a muted green (not neon)
        battFillPaint.setColor(muted);
        boltPaint.setColor(bg);
    }

    private static boolean isLightColor(int c) {
        int r = Color.red(c);
        int g = Color.green(c);
        int b = Color.blue(c);
        // perceived luminance
        return (r * 299 + g * 587 + b * 114) / 1000 >= 140;
    }

    public void start() {
        if (running) return;
        running = true;
        reloadPrefs();
        if (!receiverRegistered) {
            Intent sticky = getContext().registerReceiver(
                    battReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            receiverRegistered = true;
            if (sticky != null) battReceiver.onReceive(getContext(), sticky);
        }
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(ticker);
        if (receiverRegistered) {
            try {
                getContext().unregisterReceiver(battReceiver);
            } catch (Exception ignored) { }
            receiverRegistered = false;
        }
    }

    private void updateTime() {
        Calendar c = Calendar.getInstance();
        int hour = c.get(Calendar.HOUR_OF_DAY);
        int min = c.get(Calendar.MINUTE);

        if (Prefs.TIME_24.equals(timeFormatPref)) {
            is24h = true;
        } else if (Prefs.TIME_12.equals(timeFormatPref)) {
            is24h = false;
        } else {
            is24h = DateFormat.is24HourFormat(getContext());
        }
        pm = hour >= 12;

        int hh;
        if (is24h) {
            hh = hour;
        } else {
            hh = hour % 12;
            if (hh == 0) hh = 12;
        }

        int[] d = { hh / 10, hh % 10, min / 10, min % 10 };
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i < 4; i++) {
            if (!initialized) {
                cur[i] = d[i];
            } else if (d[i] != cur[i]) {
                old[i] = cur[i];
                cur[i] = d[i];
                flipping[i] = true;
                flipStart[i] = now;
            }
        }
        initialized = true;

        String fmtKey = dateFormatPref + "|" + Locale.getDefault();
        if (dateFmt == null || !fmtKey.equals(dateFmtKey)) {
            dateFmt = buildDateFormat();
            dateFmtKey = fmtKey;
        }
        if (dateFmt == null) {
            dateStr = "";
        } else {
            dateStr = dateFmt.format(c.getTime());
        }
    }

    private SimpleDateFormat buildDateFormat() {
        Locale loc = Locale.getDefault();
        String pref = dateFormatPref;
        if (Prefs.DATE_NONE.equals(pref)) {
            return null;
        }
        String pattern;
        if (Prefs.DATE_SHORT.equals(pref)) {
            pattern = DateFormat.getBestDateTimePattern(loc, "EEEMMMd");
        } else if (Prefs.DATE_LONG.equals(pref)) {
            pattern = DateFormat.getBestDateTimePattern(loc, "EEEEMMMMdyyyy");
        } else if (Prefs.DATE_MEDIUM.equals(pref)) {
            pattern = DateFormat.getBestDateTimePattern(loc, "MMMdyyyy");
        } else if (Prefs.DATE_NUMERIC.equals(pref)) {
            pattern = DateFormat.getBestDateTimePattern(loc, "yyyyMMdd");
        } else if (Prefs.DATE_ISO.equals(pref)) {
            pattern = "yyyy-MM-dd";
        } else {
            // system/default
            pattern = DateFormat.getBestDateTimePattern(loc, "EEEEMMMMdyyyy");
        }
        return new SimpleDateFormat(pattern, loc);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float W = getWidth();
        float H = getHeight();
        if (W <= 0 || H <= 0) return;

        // Landscape:  HH : MM in one row (fills the wide panel).
        // Portrait:   hours on top, minutes below, AM/PM above hours.
        boolean landscape = W > H;
        float cardW;
        float cardH;
        float pairGap;
        float colonSpace;
        float hhBlock;
        float totalW;
        float x0;
        float top;
        float radius;
        float dateY;
        float batteryY;
        float rowGap = 0f;

        if (landscape) {
            // The clock is cardW * (4 + 2*0.10 + 0.46) wide.
            float widthFactor = 4f + 2f * 0.10f + 0.46f;
            cardW = Math.min(W * 0.94f / widthFactor, H * 0.50f / 1.42f) * (clockSizeLandscapePct / 100f);
            cardH = cardW * 1.42f;
            pairGap = cardW * 0.10f;
            colonSpace = cardW * 0.46f;
            hhBlock = 2f * cardW + pairGap;
            totalW = 2f * hhBlock + colonSpace;
            x0 = (W - totalW) / 2f;
            radius = cardW * 0.14f;

            // Reserve space for AM/PM so it cannot be clipped at the top.
            float ampmSpace = is24h ? 0f : cardH * 0.14f;
            float dateSize = cardH * 0.17f;
            boolean showDate = !Prefs.DATE_NONE.equals(dateFormatPref);
            float dateH = showDate ? dateSize * 1.25f : 0f;
            float gapDate = showDate ? cardH * 0.20f : cardH * 0.12f;
            boolean showBattery = !Prefs.BATTERY_HIDDEN.equals(batteryMode);
            boolean batteryBottom = Prefs.BATTERY_BOTTOM.equals(batteryMode);
            float battH = showBattery ? cardH * 0.135f : 0f;
            float gapBatt = (showBattery && !batteryBottom) ? cardH * 0.14f : 0f;
            float blockH = ampmSpace + cardH + gapDate + dateH + gapBatt
                    + ((showBattery && !batteryBottom) ? battH : 0f);
            float blockTop = (H - blockH) / 2f;

            top = blockTop + ampmSpace;
            dateY = top + cardH + gapDate + (dateH > 0 ? dateH * 0.80f : 0f);
            if (!showBattery) {
                batteryY = -1f;
            } else if (batteryBottom) {
                batteryY = H - Math.max(dp(14f), H * 0.06f);
            } else {
                batteryY = top + cardH + gapDate + dateH + gapBatt + battH / 2f;
            }
        } else {
            // Stacked: hours row on top, minutes row below.
            // Larger cards so the clock fills the portrait screen.
            cardW = Math.min(W * 0.44f, H * 0.185f) * (clockSizePortraitPct / 100f);
            cardH = cardW * 1.42f;
            pairGap = cardW * 0.10f;
            colonSpace = 0f;
            hhBlock = 2f * cardW + pairGap;
            totalW = hhBlock;
            x0 = (W - totalW) / 2f;
            radius = cardW * 0.14f;
            rowGap = cardH * 0.10f;

            float ampmSpace = is24h ? 0f : cardH * 0.20f;
            float dateSize = cardH * 0.14f;
            boolean showDate = !Prefs.DATE_NONE.equals(dateFormatPref);
            float dateH = showDate ? dateSize * 1.25f : 0f;
            float gapDate = showDate ? cardH * 0.18f : cardH * 0.10f;
            boolean showBattery = !Prefs.BATTERY_HIDDEN.equals(batteryMode);
            boolean batteryBottom = Prefs.BATTERY_BOTTOM.equals(batteryMode);
            float battH = showBattery ? cardH * 0.11f : 0f;
            float gapBatt = (showBattery && !batteryBottom) ? cardH * 0.10f : 0f;
            float blockH = cardH + rowGap + cardH + ampmSpace + gapDate + dateH + gapBatt
                    + ((showBattery && !batteryBottom) ? battH : 0f);
            float blockTop = Math.max(H * 0.04f, (H - blockH) / 2f);

            top = blockTop;
            float bottomTop = top + cardH + rowGap;
            // AM/PM sits just below the minutes row.
            dateY = bottomTop + cardH + ampmSpace + gapDate + (dateH > 0 ? dateH * 0.80f : 0f);
            if (!showBattery) {
                batteryY = -1f;
            } else if (batteryBottom) {
                batteryY = H - Math.max(dp(18f), H * 0.04f);
            } else {
                batteryY = bottomTop + cardH + ampmSpace + gapDate + dateH + gapBatt + battH / 2f;
            }
        }

        float digitSize = cardH * 0.72f;
        digitPaint.setTextSize(digitSize);
        flapPaint.setTextSize(digitSize);
        Paint.FontMetrics fm = digitPaint.getFontMetrics();

        long now = SystemClock.uptimeMillis();
        boolean animating = false;

        float[] xs = new float[4];
        float[] cys = new float[4];
        if (landscape) {
            xs[0] = x0;
            xs[1] = x0 + cardW + pairGap;
            float mmStart = x0 + hhBlock + colonSpace;
            xs[2] = mmStart;
            xs[3] = mmStart + cardW + pairGap;
            float cy = top + cardH / 2f;
            for (int i = 0; i < 4; i++) cys[i] = cy;
        } else {
            float topRow = top + cardH / 2f;
            float bottomRow = top + cardH + rowGap + cardH / 2f;
            xs[0] = x0;
            xs[1] = x0 + cardW + pairGap;
            xs[2] = x0;
            xs[3] = x0 + cardW + pairGap;
            cys[0] = topRow;
            cys[1] = topRow;
            cys[2] = bottomRow;
            cys[3] = bottomRow;
        }

        for (int i = 0; i < 4; i++) {
            RectF card = new RectF(xs[i], cys[i] - cardH / 2f, xs[i] + cardW, cys[i] + cardH / 2f);
            drawCardBase(canvas, card, radius);

            float cx = card.centerX();
            float seamY = card.centerY();
            float baseline = seamY - (fm.ascent + fm.descent) / 2f;
            boolean active = flipping[i];
            float t = 1f;
            if (active) {
                t = (now - flipStart[i]) / (float) FLIP_MS;
                if (t >= 1f) {
                    active = false;
                    flipping[i] = false;
                    t = 1f;
                }
            }

            if (!active) {
                canvas.drawText(digitStr(cur[i]), cx, baseline, digitPaint);
            } else {
                animating = true;
                drawHalfDigit(canvas, cur[i], cx, baseline, card, true);
                drawHalfDigit(canvas, old[i], cx, baseline, card, false);
                if (t < 0.5f) {
                    drawFlap(canvas, old[i], cx, baseline, card, true, 1f - 2f * t);
                } else {
                    drawFlap(canvas, cur[i], cx, baseline, card, false, 2f * t - 1f);
                }
            }

            float seamH = Math.max(2f, cardH * 0.012f);
            canvas.drawRect(card.left, seamY - seamH / 2f, card.right, seamY + seamH / 2f, seamPaint);
            canvas.drawRect(card.left, seamY + seamH / 2f, card.right, seamY + seamH, seamHiPaint);

            outlinePaint.setStrokeWidth(Math.max(2f, cardW * 0.012f));
            canvas.drawRoundRect(card, radius, radius, outlinePaint);
        }

        if (landscape) {
            float colonCX = x0 + hhBlock + colonSpace / 2f;
            float dotR = cardW * 0.052f;
            float clockCY = top + cardH / 2f;
            canvas.drawCircle(colonCX, clockCY - cardH * 0.18f, dotR, colonPaint);
            canvas.drawCircle(colonCX, clockCY + cardH * 0.18f, dotR, colonPaint);
            if (!is24h) {
                ampmPaint.setTextSize(cardH * 0.14f);
                canvas.drawText(pm ? "PM" : "AM", colonCX, top - cardH * 0.10f, ampmPaint);
            }
        } else {
            // AM/PM below the minutes (bottom) row.
            if (!is24h) {
                float bottomTop = top + cardH + rowGap;
                ampmPaint.setTextSize(cardH * 0.14f);
                float ampmY = bottomTop + cardH + cardH * 0.16f;
                canvas.drawText(pm ? "PM" : "AM", x0 + hhBlock / 2f, ampmY, ampmPaint);
            }
        }

        datePaint.setTextSize(cardH * 0.17f);
        canvas.drawText(dateStr, W / 2f, dateY, datePaint);

        if (batteryY >= 0 && !Prefs.BATTERY_HIDDEN.equals(batteryMode)) {
            drawBattery(canvas, W, batteryY, cardH);
        }

        if (animating) postInvalidateOnAnimation();
    }

    private String digitStr(int d) {
        sb.setLength(0);
        sb.append((char) ('0' + d));
        return sb.toString();
    }

    private void drawCardBase(Canvas c, RectF card, float radius) {
        LinearGradient g = new LinearGradient(card.left, card.top, card.left, card.bottom,
                theme.cardTop, theme.cardBottom, Shader.TileMode.CLAMP);
        cardPaint.setShader(g);
        c.drawRoundRect(card, radius, radius, cardPaint);
        cardPaint.setShader(null);
    }

    private void drawHalfDigit(Canvas c, int digit, float cx, float baseline, RectF card, boolean top) {
        c.save();
        if (top) {
            c.clipRect(card.left, card.top, card.right, card.centerY());
        } else {
            c.clipRect(card.left, card.centerY(), card.right, card.bottom);
        }
        c.drawText(digitStr(digit), cx, baseline, digitPaint);
        c.restore();
    }

    private void drawFlap(Canvas c, int digit, float cx, float baseline, RectF card, boolean top, float s) {
        s = Math.max(0.02f, Math.min(1f, s));
        float seamY = card.centerY();
        // Dim the digit slightly as it rotates away/toward the viewer.
        int dc = theme.digit;
        float dim = 0.55f + 0.45f * s;
        flapPaint.setColor(Color.rgb(
                clamp((int) (Color.red(dc) * dim)),
                clamp((int) (Color.green(dc) * dim)),
                clamp((int) (Color.blue(dc) * dim))));
        c.save();
        if (top) {
            c.clipRect(card.left, card.top, card.right, seamY);
        } else {
            c.clipRect(card.left, seamY, card.right, card.bottom);
        }
        c.translate(cx, seamY);
        c.scale(1f, s);
        c.translate(-cx, -seamY);
        c.drawText(digitStr(digit), cx, baseline, flapPaint);
        c.restore();
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private void drawBattery(Canvas c, float W, float y, float cardH) {
        if (batteryPct < 0) return;

        // Deliberately small and muted so it doesn't compete with the clock.
        float bw = cardH * 0.18f;
        float bh = cardH * 0.10f;
        float gap = bh * 0.35f;
        float nubW = bw * 0.10f;
        float nubH = bh * 0.42f;

        String txt = batteryPct + "%" + (charging ? " charging" : "");
        battTextPaint.setTextSize(cardH * 0.105f);
        float tw = battTextPaint.measureText(txt);
        float groupW = bw + nubW + gap + tw;
        float gx = (W - groupW) / 2f;
        float top = y - bh / 2f;

        boolean lightBg = isLightColor(bg);
        int muted = lightBg ? 0xFF7A7E84 : 0xFF5E636B;
        int mutedFill = lightBg ? 0xFF8A8E94 : 0xFF6A6F77;
        int mutedCharge = lightBg ? 0xFF6E9A72 : 0xFF5F8A63; // desaturated green

        battOutlinePaint.setColor(muted);
        battNubPaint.setColor(muted);
        RectF body = new RectF(gx, top, gx + bw, top + bh);
        float r = bh * 0.22f;
        battOutlinePaint.setStrokeWidth(Math.max(1.5f, bh * 0.07f));
        c.drawRoundRect(body, r, r, battOutlinePaint);

        c.drawRoundRect(new RectF(body.right, y - nubH / 2f, body.right + nubW, y + nubH / 2f),
                nubW * 0.4f, nubW * 0.4f, battNubPaint);

        float pad = bh * 0.18f;
        float innerW = (bw - 2f * pad) * Math.max(0, Math.min(100, batteryPct)) / 100f;
        battFillPaint.setColor(charging ? mutedCharge : mutedFill);
        if (innerW > 0.5f) {
            c.drawRoundRect(new RectF(body.left + pad, top + pad,
                            body.left + pad + innerW, body.bottom - pad),
                    r * 0.5f, r * 0.5f, battFillPaint);
        }

        if (charging) {
            boltPaint.setColor(bg);
            drawBolt(c, body.centerX(), y, bh * 0.56f);
        }

        battTextPaint.setColor(muted);
        Paint.FontMetrics fm = battTextPaint.getFontMetrics();
        float ty = y - (fm.ascent + fm.descent) / 2f;
        c.drawText(txt, body.right + nubW + gap, ty, battTextPaint);
    }

    private void drawBolt(Canvas c, float cx, float cy, float h) {
        float w = h * 0.6f;
        Path p = new Path();
        p.moveTo(cx + w * 0.10f, cy - h * 0.50f);
        p.lineTo(cx - w * 0.55f, cy + h * 0.08f);
        p.lineTo(cx - w * 0.05f, cy + h * 0.08f);
        p.lineTo(cx - w * 0.18f, cy + h * 0.55f);
        p.lineTo(cx + w * 0.55f, cy - h * 0.10f);
        p.lineTo(cx + w * 0.05f, cy - h * 0.10f);
        p.close();
        c.drawPath(p, boltPaint);
    }
}
