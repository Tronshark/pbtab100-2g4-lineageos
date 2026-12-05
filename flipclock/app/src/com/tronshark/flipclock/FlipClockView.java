package com.tronshark.flipclock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

import java.util.HashMap;
import java.util.Map;

/**
 * A split-flap ("flip clock") clock face drawn entirely on a Canvas, so it
 * needs no layouts, images or fonts beyond the platform's built-in typefaces.
 *
 * Shows HH:MM (following the system 12/24-hour setting), the day of week and
 * date, and the live battery percentage with a charging indicator.
 */
public class FlipClockView extends View {

    public interface EditorListener {
        void onObjectLongPress(String obj);
        void onEmptyLongPress();
    }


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
    private Bitmap bgBitmap = null;
    private String bgBitmapUri = null;

    // Editor mode
    private boolean editorMode = false;
    private EditorListener editorListener;
    private String selectedObj = Prefs.OBJ_H1;
    private boolean draggingObj = false;
    private float dragStartRawX, dragStartRawY;
    private int dragStartObjX, dragStartObjY;
    private boolean longPressFired = false;
    private boolean pressedOnObject = false;
    private String selectedDigit = null; // h1/h2/m1/m2 inside clock
    private final Runnable longPressRunnable = new Runnable() {
        @Override public void run() {
            longPressFired = true;
            if (editorListener != null) {
                if (pressedOnObject && selectedObj != null) editorListener.onObjectLongPress(selectedObj);
                else editorListener.onEmptyLongPress();
            }
        }
    };

    public void setEditorMode(boolean v) { editorMode = v; }
    public void setEditorListener(EditorListener l) { editorListener = l; }
    public boolean isLandscape() { return getWidth() > getHeight(); }
    public String getSelectedObj() { return selectedObj; }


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
        loadBgBitmap();
        if (Prefs.BG_VIDEO.equals(Prefs.bgType(c))) {
            setBackgroundColor(Color.TRANSPARENT);
        } else {
            setBackgroundColor(bg);
        }
        applyTheme();
        invalidate();
    }

    private void loadBgBitmap() {
        String type = Prefs.bgType(getContext());
        String uri = Prefs.bgPhoto(getContext());
        if (!Prefs.BG_PHOTO.equals(type) || uri == null || uri.isEmpty()) {
            bgBitmap = null; bgBitmapUri = null; return;
        }
        if (uri.equals(bgBitmapUri) && bgBitmap != null) return;
        try {
            java.io.InputStream in = getContext().getContentResolver().openInputStream(Uri.parse(uri));
            Bitmap bmp = BitmapFactory.decodeStream(in);
            if (in != null) in.close();
            bgBitmap = bmp;
            bgBitmapUri = uri;
        } catch (Exception ex) {
            bgBitmap = null; bgBitmapUri = null;
        }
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
        if (bgBitmap != null && Prefs.BG_PHOTO.equals(Prefs.bgType(getContext()))) {
            float bw = bgBitmap.getWidth();
            float bh = bgBitmap.getHeight();
            float scale = Math.max(W / bw, H / bh);
            float dw = bw * scale;
            float dh = bh * scale;
            float left = (W - dw) / 2f;
            float top = (H - dh) / 2f;
            RectF dst = new RectF(left, top, left + dw, top + dh);
            canvas.drawBitmap(bgBitmap, null, dst, null);
        }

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

        // Clock is one movable box; digits inside are fixed (no move) but individually resizable.
        if (Prefs.objVisible(getContext(), Prefs.OBJ_CLOCK, landscape)) {
            float clockScale = Prefs.objSize(getContext(), Prefs.OBJ_CLOCK, landscape) / 100f;
            float baseCW = cardW * clockScale;
            float baseCH = cardH * clockScale;
            float pairGapPx = baseCW * 0.10f;
            float colonSpacePx = landscape ? baseCW * 0.46f : 0f;
            float boxCX = W * Prefs.objX(getContext(), Prefs.OBJ_CLOCK, landscape) / 100f;
            float boxCY = H * Prefs.objY(getContext(), Prefs.OBJ_CLOCK, landscape) / 100f;

            // compute per-digit sizes (individual resize, clamped so they don't overlap)
            float[] dScale = new float[4];
            String[] dObjs = new String[] { Prefs.OBJ_H1, Prefs.OBJ_H2, Prefs.OBJ_M1, Prefs.OBJ_M2 };
            for (int i=0;i<4;i++) dScale[i] = Prefs.objSize(getContext(), dObjs[i], landscape) / 100f;

            float[] dcx = new float[4];
            float[] dcy = new float[4];
            float[] dcw = new float[4];
            float[] dch = new float[4];

            if (landscape) {
                float total = baseCW*dScale[0] + pairGapPx + baseCW*dScale[1] + colonSpacePx + baseCW*dScale[2] + pairGapPx + baseCW*dScale[3];
                float left = boxCX - total/2f;
                float x = left;
                dcw[0]=baseCW*dScale[0]; dch[0]=baseCH*dScale[0]; dcx[0]=x+dcw[0]/2f; dcy[0]=boxCY; x+=dcw[0]+pairGapPx;
                dcw[1]=baseCW*dScale[1]; dch[1]=baseCH*dScale[1]; dcx[1]=x+dcw[1]/2f; dcy[1]=boxCY; x+=dcw[1]+colonSpacePx;
                dcw[2]=baseCW*dScale[2]; dch[2]=baseCH*dScale[2]; dcx[2]=x+dcw[2]/2f; dcy[2]=boxCY; x+=dcw[2]+pairGapPx;
                dcw[3]=baseCW*dScale[3]; dch[3]=baseCH*dScale[3]; dcx[3]=x+dcw[3]/2f; dcy[3]=boxCY;
            } else {
                float rowGapPx = baseCH * 0.10f;
                float rowW = baseCW*dScale[0] + pairGapPx + baseCW*dScale[1];
                float rowW2 = baseCW*dScale[2] + pairGapPx + baseCW*dScale[3];
                float topRowY = boxCY - (baseCH*Math.max(dScale[0],dScale[1]) + rowGapPx)/2f;
                float botRowY = boxCY + (rowGapPx + baseCH*Math.max(dScale[2],dScale[3]))/2f;
                float x = boxCX - rowW/2f;
                dcw[0]=baseCW*dScale[0]; dch[0]=baseCH*dScale[0]; dcx[0]=x+dcw[0]/2f; dcy[0]=topRowY; x+=dcw[0]+pairGapPx;
                dcw[1]=baseCW*dScale[1]; dch[1]=baseCH*dScale[1]; dcx[1]=x+dcw[1]/2f; dcy[1]=topRowY;
                x = boxCX - rowW2/2f;
                dcw[2]=baseCW*dScale[2]; dch[2]=baseCH*dScale[2]; dcx[2]=x+dcw[2]/2f; dcy[2]=botRowY; x+=dcw[2]+pairGapPx;
                dcw[3]=baseCW*dScale[3]; dch[3]=baseCH*dScale[3]; dcx[3]=x+dcw[3]/2f; dcy[3]=botRowY;
            }

            // record whole clock box for move/drag
            float minL=Float.MAX_VALUE,minT=Float.MAX_VALUE,maxR=-Float.MAX_VALUE,maxB=-Float.MAX_VALUE;
            for (int i=0;i<4;i++){ minL=Math.min(minL,dcx[i]-dcw[i]/2f); minT=Math.min(minT,dcy[i]-dch[i]/2f); maxR=Math.max(maxR,dcx[i]+dcw[i]/2f); maxB=Math.max(maxB,dcy[i]+dch[i]/2f); }
            recordRect(Prefs.OBJ_CLOCK, (minL+maxR)/2f, (minT+maxB)/2f, (maxR-minL), (maxB-minT));

            for (int i = 0; i < 4; i++) {
                float cw = dcw[i]; float ch = dch[i]; float cx = dcx[i]; float cy = dcy[i];
                recordRect(dObjs[i], cx, cy, cw, ch); // for per-digit pinch resize
                RectF card = new RectF(cx - cw/2f, cy - ch/2f, cx + cw/2f, cy + ch/2f);
                drawCardBase(canvas, card, cw * 0.14f);

                float seamY = card.centerY();
                int digitColor = Prefs.objColor(getContext(), Prefs.OBJ_CLOCK, landscape);
                digitPaint.setColor(digitColor);
                digitPaint.setTextSize(ch * 0.72f);
                flapPaint.setTextSize(ch * 0.72f);
                Paint.FontMetrics fm2 = digitPaint.getFontMetrics();
                float baseline = seamY - (fm2.ascent + fm2.descent) / 2f;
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

                float seamH = Math.max(2f, ch * 0.012f);
                canvas.drawRect(card.left, seamY - seamH / 2f, card.right, seamY + seamH / 2f, seamPaint);
                canvas.drawRect(card.left, seamY + seamH / 2f, card.right, seamY + seamH, seamHiPaint);

                outlinePaint.setStrokeWidth(Math.max(2f, cw * 0.012f));
                canvas.drawRoundRect(card, cw * 0.14f, cw * 0.14f, outlinePaint);
            }

            // colon removed by request
        }

        // AM/PM
        if (!is24h && Prefs.objVisible(getContext(), Prefs.OBJ_AMPM, landscape)) {
            float ax = W * Prefs.objX(getContext(), Prefs.OBJ_AMPM, landscape) / 100f;
            float ay = H * Prefs.objY(getContext(), Prefs.OBJ_AMPM, landscape) / 100f;
            float as = Prefs.objSize(getContext(), Prefs.OBJ_AMPM, landscape) / 100f;
            ampmPaint.setColor(Prefs.objColor(getContext(), Prefs.OBJ_AMPM, landscape));
            ampmPaint.setTextSize(cardH * 0.16f * as);
            Paint.FontMetrics afm = ampmPaint.getFontMetrics();
            float aty = ay - (afm.ascent + afm.descent) / 2f;
            canvas.drawText(pm ? "PM" : "AM", ax, aty, ampmPaint);
            float aw = ampmPaint.measureText(pm ? "PM" : "AM");
            recordRect(Prefs.OBJ_AMPM, ax, ay, aw + dp(12), (afm.descent-afm.ascent) + dp(8));
        }

        // Date
        if (Prefs.objVisible(getContext(), Prefs.OBJ_DATE, landscape) && dateStr != null && !dateStr.isEmpty()) {
            float dx = W * Prefs.objX(getContext(), Prefs.OBJ_DATE, landscape) / 100f;
            float dy = H * Prefs.objY(getContext(), Prefs.OBJ_DATE, landscape) / 100f;
            float ds = Prefs.objSize(getContext(), Prefs.OBJ_DATE, landscape) / 100f;
            datePaint.setColor(Prefs.objColor(getContext(), Prefs.OBJ_DATE, landscape));
            datePaint.setTextSize(cardH * 0.17f * ds);
            Paint.FontMetrics dfm = datePaint.getFontMetrics();
            float dty = dy - (dfm.ascent + dfm.descent) / 2f;
            canvas.drawText(dateStr, dx, dty, datePaint);
            float dw = datePaint.measureText(dateStr);
            recordRect(Prefs.OBJ_DATE, dx, dy, dw + dp(12), (dfm.descent-dfm.ascent) + dp(8));
        }

        // Battery
        if (Prefs.objVisible(getContext(), Prefs.OBJ_BATTERY, landscape) && !Prefs.BATTERY_HIDDEN.equals(batteryMode)) {
            float bx = W * Prefs.objX(getContext(), Prefs.OBJ_BATTERY, landscape) / 100f;
            float by = H * Prefs.objY(getContext(), Prefs.OBJ_BATTERY, landscape) / 100f;
            float bs = Prefs.objSize(getContext(), Prefs.OBJ_BATTERY, landscape) / 100f;
            drawBatteryAt(canvas, bx, by, cardH * bs);
            recordRect(Prefs.OBJ_BATTERY, bx, by, cardH * 0.45f * bs, cardH * 0.18f * bs);
        }

        drawEditorOverlay(canvas);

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

    private void drawBatteryAt(Canvas c, float cx, float y, float cardH) {
        // draw battery centered at cx
        drawBatteryCentered(c, cx, y, cardH);
    }

    private void drawBatteryCentered(Canvas c, float centerX, float y, float cardH) {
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
        float gx = centerX - groupW / 2f;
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

        int bColor = Prefs.objColor(getContext(), Prefs.OBJ_BATTERY, getWidth() > getHeight());
        battTextPaint.setColor(bColor);
        Paint.FontMetrics fm = battTextPaint.getFontMetrics();
        float ty = y - (fm.ascent + fm.descent) / 2f;
        c.drawText(txt, body.right + nubW + gap, ty, battTextPaint);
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

    // --- editor support ---
    private final Map<String, RectF> objRects = new HashMap<String, RectF>();
    private boolean overDelete = false;

    private void recordRect(String obj, float cx, float cy, float w, float h) {
        objRects.put(obj, new RectF(cx - w/2f, cy - h/2f, cx + w/2f, cy + h/2f));
    }

    private void drawEditorOverlay(Canvas canvas) {
        if (!editorMode) return;
        float W = getWidth();
        // Delete zone only shows while dragging an object (like home screen remove)
        if (draggingObj && selectedObj != null) {
            Paint zp = new Paint(Paint.ANTI_ALIAS_FLAG);
            zp.setColor(overDelete ? 0x88FF4444 : 0x55333333);
            float zw = dp(140), zh = dp(44);
            RectF dz = new RectF(W/2f - zw/2f, dp(8), W/2f + zw/2f, dp(8)+zh);
            canvas.drawRoundRect(dz, dp(10), dp(10), zp);
            Paint zt = new Paint(Paint.ANTI_ALIAS_FLAG);
            zt.setColor(Color.WHITE); zt.setTextSize(dp(14)); zt.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Delete", W/2f, dp(8)+zh/2f - ((zt.descent()+zt.ascent())/2f), zt);
        }

        if (selectedObj != null && objRects.containsKey(selectedObj) && Prefs.objVisible(getContext(), selectedObj, isLandscape())) {
            RectF r = objRects.get(selectedObj);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE); sp.setStrokeWidth(dp(2)); sp.setColor(0xFF5AA8FF);
            canvas.drawRoundRect(new RectF(r.left-dp(4), r.top-dp(4), r.right+dp(4), r.bottom+dp(4)), dp(6), dp(6), sp);
        }
        // show selected digit inside clock
        if (selectedDigit != null && objRects.containsKey(selectedDigit)) {
            RectF dr = objRects.get(selectedDigit);
            Paint dpnt = new Paint(Paint.ANTI_ALIAS_FLAG);
            dpnt.setStyle(Paint.Style.STROKE); dpnt.setStrokeWidth(dp(2)); dpnt.setColor(0xFFFFB74D);
            canvas.drawRoundRect(new RectF(dr.left-dp(2), dr.top-dp(2), dr.right+dp(2), dr.bottom+dp(2)), dp(6), dp(6), dpnt);
        }
    }

    private boolean isDigitObj(String k) {
        return Prefs.OBJ_H1.equals(k) || Prefs.OBJ_H2.equals(k) || Prefs.OBJ_M1.equals(k) || Prefs.OBJ_M2.equals(k);
    }

    private String hitTestObj(float x, float y) {
        if (selectedObj != null && objRects.containsKey(selectedObj)) {
            RectF r = objRects.get(selectedObj);
            if (r != null && r.contains(x, y)) return selectedObj;
        }
        for (Map.Entry<String, RectF> e : objRects.entrySet()) {
            if (isDigitObj(e.getKey())) continue; // digits are inside clock box
            if (e.getValue().contains(x, y)) return e.getKey();
        }
        return null;
    }

    private String hitTestDigit(float x, float y) {
        String best = null; float bestD = Float.MAX_VALUE;
        for (Map.Entry<String, RectF> e : objRects.entrySet()) {
            if (!isDigitObj(e.getKey())) continue;
            RectF r = e.getValue();
            float dx = x - r.centerX();
            float dy = y - r.centerY();
            float d = (float) Math.sqrt(dx*dx + dy*dy);
            if (r.contains(x,y)) return e.getKey();
            if (d < bestD) { bestD = d; best = e.getKey(); }
        }
        // if pinch center wasn't inside any digit but is near one (within clock area), use nearest
        if (best != null && bestD < dp(120)) return best;
        return null;
    }

    private float pinchStartDist = 0f;
    private int pinchStartSize = 100;
    private boolean pinching = false;

    private float dist(MotionEvent e) {
        if (e.getPointerCount() < 2) return 0f;
        float dx = e.getX(0) - e.getX(1);
        float dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt(dx*dx + dy*dy);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!editorMode) return super.onTouchEvent(e);
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                longPressFired = false;
                pinching = false;
                String hit = hitTestObj(x, y);
                if (hit != null) {
                    pressedOnObject = true;
                    selectedObj = hit;
                    draggingObj = true;
                    dragStartRawX = x; dragStartRawY = y;
                    dragStartObjX = Prefs.objX(getContext(), hit, isLandscape());
                    dragStartObjY = Prefs.objY(getContext(), hit, isLandscape());
                    if (Prefs.OBJ_CLOCK.equals(hit)) {
                        selectedDigit = hitTestDigit(x, y);
                    } else {
                        selectedDigit = null;
                    }
                } else {
                    // keep current selection so pinch-anywhere can resize it
                    pressedOnObject = false;
                    draggingObj = false;
                    dragStartRawX = x; dragStartRawY = y;
                }
                handler.removeCallbacks(longPressRunnable);
                handler.postDelayed(longPressRunnable, 550);
                invalidate();
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() == 2 && selectedObj != null) {
                    pinching = true;
                    draggingObj = false;
                    handler.removeCallbacks(longPressRunnable);
                    pinchStartDist = dist(e);
                    // if pinching inside clock, resize the specific digit under pinch center
                    if (Prefs.OBJ_CLOCK.equals(selectedObj)) {
                        float cxp = (e.getX(0) + e.getX(1)) / 2f;
                        float cyp = (e.getY(0) + e.getY(1)) / 2f;
                        String digit = hitTestDigit(cxp, cyp);
                        selectedDigit = digit;
                        String target = (digit != null) ? digit : Prefs.OBJ_CLOCK;
                        pinchStartSize = Prefs.objSize(getContext(), target, isLandscape());
                    } else {
                        selectedDigit = null;
                        pinchStartSize = Prefs.objSize(getContext(), selectedObj, isLandscape());
                    }
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (pinching && e.getPointerCount() >= 2 && selectedObj != null) {
                    float d = dist(e);
                    if (pinchStartDist > 0) {
                        float ratio = d / pinchStartDist;
                        int ns = clamp(Math.round(pinchStartSize * ratio), 30, 220);
                        String target = (Prefs.OBJ_CLOCK.equals(selectedObj) && selectedDigit != null) ? selectedDigit : selectedObj;
                        Prefs.setObjSize(getContext(), target, isLandscape(), ns);
                        invalidate();
                    }
                    return true;
                }
                if (Math.abs(x - dragStartRawX) > dp(6) || Math.abs(y - dragStartRawY) > dp(6)) {
                    handler.removeCallbacks(longPressRunnable);
                }
                if (draggingObj && selectedObj != null && !longPressFired) {
                    int nx = clamp(dragStartObjX + Math.round((x - dragStartRawX) * 100f / getWidth()), 2, 98);
                    int ny = clamp(dragStartObjY + Math.round((y - dragStartRawY) * 100f / getHeight()), 2, 98);
                    overDelete = (y < dp(70) && Math.abs(x - getWidth()/2f) < dp(90));
                    Prefs.setObjX(getContext(), selectedObj, isLandscape(), nx);
                    Prefs.setObjY(getContext(), selectedObj, isLandscape(), ny);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_UP:
                if (e.getActionMasked() == MotionEvent.ACTION_POINTER_UP) {
                    // end pinch but keep selection
                    if (pinching) { pinching = false; return true; }
                }
                handler.removeCallbacks(longPressRunnable);
                if (!longPressFired && !pinching) {
                    if (overDelete && selectedObj != null) {
                        Prefs.setObjVisible(getContext(), selectedObj, isLandscape(), false);
                        overDelete = false;
                        selectedObj = null;
                        invalidate();
                        return true;
                    }
                }
                draggingObj = false;
                overDelete = false;
                pinching = false;
                invalidate();
                return true;
        }
        return super.onTouchEvent(e);
    }

    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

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
