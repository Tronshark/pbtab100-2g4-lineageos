package com.tronshark.clockwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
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

/**
 * Widget-style clock canvas. Elements (time/date/ampm/battery) are positioned
 * and styled via Prefs and can be dragged in edit mode.
 */
public class ClockWidgetView extends View {

    public interface OnSelectionChanged {
        void onSelected(String element);
        void onMoved(String element);
    }

    private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ampmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battNubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean running = false;
    private boolean receiverRegistered = false;
    private int batteryPct = -1;
    private boolean charging = false;
    private String timeStr = "12:00";
    private String ampmStr = "AM";
    private String dateStr = "";
    private boolean is24h = false;
    private SimpleDateFormat dateFmt;
    private String dateFmtKey = null;

    private boolean editMode = false;
    private String selected = Prefs.TIME;
    private OnSelectionChanged listener;

    private float dragStartX, dragStartY;
    private int dragStartPrefX, dragStartPrefY;
    private boolean dragging = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            updateTime();
            invalidate();
            long now = SystemClock.uptimeMillis();
            long delay = 1000L - (now % 1000L) + 10L;
            handler.postDelayed(this, delay);
        }
    };

    private final BroadcastReceiver battReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (level >= 0 && scale > 0) batteryPct = Math.round(level * 100f / scale);
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            invalidate();
        }
    };

    public ClockWidgetView(Context context) {
        super(context);
        initPaints();
    }

    private void initPaints() {
        Typeface bold = Typeface.create("sans-serif-thin", Typeface.NORMAL);
        timePaint.setTypeface(bold);
        timePaint.setTextAlign(Paint.Align.CENTER);

        ampmPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        ampmPaint.setTextAlign(Paint.Align.CENTER);

        datePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        datePaint.setTextAlign(Paint.Align.CENTER);

        battTextPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        battTextPaint.setTextAlign(Paint.Align.LEFT);
        battOutlinePaint.setStyle(Paint.Style.STROKE);
        battFillPaint.setStyle(Paint.Style.FILL);
        battNubPaint.setStyle(Paint.Style.FILL);
        boltPaint.setStyle(Paint.Style.FILL);

        selectPaint.setStyle(Paint.Style.STROKE);
        selectPaint.setColor(0xFF5AA8FF);
        selectPaint.setStrokeWidth(dp(1.5f));
    }

    public void setEditMode(boolean edit) { this.editMode = edit; invalidate(); }
    public void setSelected(String el) { this.selected = el; invalidate(); }
    public String getSelected() { return selected; }
    public void setOnSelectionChanged(OnSelectionChanged l) { this.listener = l; }

    public void start() {
        if (running) return;
        running = true;
        reload();
        if (!receiverRegistered) {
            Intent sticky = getContext().registerReceiver(battReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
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
            try { getContext().unregisterReceiver(battReceiver); } catch (Exception ignored) {}
            receiverRegistered = false;
        }
    }

    public void reload() {
        setBackgroundColor(Prefs.bg(getContext()));
        dateFmt = null;
        dateFmtKey = null;
        updateTime();
        invalidate();
    }

    private boolean isLandscape() { return getWidth() > getHeight(); }

    private void updateTime() {
        Calendar c = Calendar.getInstance();
        int hour = c.get(Calendar.HOUR_OF_DAY);
        int min = c.get(Calendar.MINUTE);
        String tf = Prefs.timeFormat(getContext());
        if (Prefs.TIME_24.equals(tf)) is24h = true;
        else if (Prefs.TIME_12.equals(tf)) is24h = false;
        else is24h = DateFormat.is24HourFormat(getContext());

        ampmStr = hour >= 12 ? "PM" : "AM";
        int hh;
        if (is24h) hh = hour;
        else { hh = hour % 12; if (hh == 0) hh = 12; }
        if (is24h) timeStr = String.format(Locale.US, "%02d:%02d", hh, min);
        else timeStr = String.format(Locale.US, "%d:%02d", hh, min);

        String df = Prefs.dateFormat(getContext());
        String key = df + "|" + Locale.getDefault();
        if (dateFmt == null || !key.equals(dateFmtKey)) {
            dateFmt = buildDateFormat(df);
            dateFmtKey = key;
        }
        dateStr = (dateFmt == null) ? "" : dateFmt.format(c.getTime());
    }

    private SimpleDateFormat buildDateFormat(String pref) {
        Locale loc = Locale.getDefault();
        if (Prefs.DATE_NONE.equals(pref)) return null;
        String pattern;
        if (Prefs.DATE_SHORT.equals(pref)) pattern = DateFormat.getBestDateTimePattern(loc, "EEEMMMd");
        else if (Prefs.DATE_LONG.equals(pref)) pattern = DateFormat.getBestDateTimePattern(loc, "EEEEMMMMdyyyy");
        else if (Prefs.DATE_MEDIUM.equals(pref)) pattern = DateFormat.getBestDateTimePattern(loc, "MMMdyyyy");
        else if (Prefs.DATE_NUMERIC.equals(pref)) pattern = DateFormat.getBestDateTimePattern(loc, "yyyyMMdd");
        else if (Prefs.DATE_ISO.equals(pref)) pattern = "yyyy-MM-dd";
        else pattern = DateFormat.getBestDateTimePattern(loc, "EEEEMMMMdyyyy");
        return new SimpleDateFormat(pattern, loc);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float W = getWidth(), H = getHeight();
        if (W <= 0 || H <= 0) return;
        boolean land = isLandscape();
        Context c = getContext();

        drawTime(canvas, c, land, W, H);
        if (!is24h) drawAmpm(canvas, c, land, W, H);
        drawDate(canvas, c, land, W, H);
        drawBattery(canvas, c, land, W, H);
    }

    private void drawTime(Canvas canvas, Context c, boolean land, float W, float H) {
        if (!Prefs.visible(c, Prefs.TIME, land)) { if (editMode && Prefs.TIME.equals(selected)) drawSelection(canvas, W*0.5f,H*0.3f,100,50); return; }
        float size = Prefs.size(c, Prefs.TIME, land);
        timePaint.setColor(Prefs.color(c, Prefs.TIME, land));
        timePaint.setTextSize(Math.min(W, H) * 0.22f * (size / 100f));
        float x = W * Prefs.x(c, Prefs.TIME, land) / 100f;
        float y = H * Prefs.y(c, Prefs.TIME, land) / 100f;
        // center text vertically around y
        Paint.FontMetrics fm = timePaint.getFontMetrics();
        float ty = y - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(timeStr, x, ty, timePaint);
        if (editMode && Prefs.TIME.equals(selected)) {
            float w = timePaint.measureText(timeStr);
            drawSelection(canvas, x, y, w + dp(20), (fm.descent - fm.ascent) + dp(10));
        }
    }

    private void drawAmpm(Canvas canvas, Context c, boolean land, float W, float H) {
        if (!Prefs.visible(c, Prefs.AMPM, land)) return;
        float size = Prefs.size(c, Prefs.AMPM, land);
        ampmPaint.setColor(Prefs.color(c, Prefs.AMPM, land));
        ampmPaint.setTextSize(Math.min(W, H) * 0.06f * (size / 100f));
        float x = W * Prefs.x(c, Prefs.AMPM, land) / 100f;
        float y = H * Prefs.y(c, Prefs.AMPM, land) / 100f;
        Paint.FontMetrics fm = ampmPaint.getFontMetrics();
        float ty = y - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(ampmStr, x, ty, ampmPaint);
        if (editMode && Prefs.AMPM.equals(selected)) {
            float w = ampmPaint.measureText(ampmStr);
            drawSelection(canvas, x, y, w + dp(16), (fm.descent - fm.ascent) + dp(8));
        }
    }

    private void drawDate(Canvas canvas, Context c, boolean land, float W, float H) {
        if (!Prefs.visible(c, Prefs.DATE, land) || dateStr == null || dateStr.isEmpty()) return;
        float size = Prefs.size(c, Prefs.DATE, land);
        datePaint.setColor(Prefs.color(c, Prefs.DATE, land));
        datePaint.setTextSize(Math.min(W, H) * 0.05f * (size / 100f));
        float x = W * Prefs.x(c, Prefs.DATE, land) / 100f;
        float y = H * Prefs.y(c, Prefs.DATE, land) / 100f;
        Paint.FontMetrics fm = datePaint.getFontMetrics();
        float ty = y - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(dateStr, x, ty, datePaint);
        if (editMode && Prefs.DATE.equals(selected)) {
            float w = datePaint.measureText(dateStr);
            drawSelection(canvas, x, y, w + dp(16), (fm.descent - fm.ascent) + dp(8));
        }
    }

    private void drawBattery(Canvas canvas, Context c, boolean land, float W, float H) {
        if (!Prefs.visible(c, Prefs.BATTERY, land) || batteryPct < 0) return;
        float size = Prefs.size(c, Prefs.BATTERY, land);
        int color = Prefs.color(c, Prefs.BATTERY, land);
        float x = W * Prefs.x(c, Prefs.BATTERY, land) / 100f;
        float y = H * Prefs.y(c, Prefs.BATTERY, land) / 100f;
        float scale = Math.min(W, H) * 0.012f * (size / 100f);
        float bw = 28f * scale;
        float bh = 14f * scale;
        float gap = 6f * scale;
        float nubW = 3f * scale;
        float nubH = 6f * scale;

        String txt = batteryPct + "%" + (charging ? " charging" : "");
        battTextPaint.setColor(color);
        battTextPaint.setTextSize(12f * scale);
        float tw = battTextPaint.measureText(txt);
        float groupW = bw + nubW + gap + tw;
        float gx = x - groupW / 2f;
        float top = y - bh / 2f;

        battOutlinePaint.setColor(color);
        battOutlinePaint.setStrokeWidth(Math.max(1.5f, 1.2f * scale));
        battNubPaint.setColor(color);
        battFillPaint.setColor(charging ? blend(color, 0xFF6FA86F, 0.5f) : color);
        boltPaint.setColor(Prefs.bg(c));

        RectF body = new RectF(gx, top, gx + bw, top + bh);
        float r = 2f * scale;
        canvas.drawRoundRect(body, r, r, battOutlinePaint);
        canvas.drawRoundRect(new RectF(body.right, y - nubH / 2f, body.right + nubW, y + nubH / 2f), scale, scale, battNubPaint);
        float pad = 1.8f * scale;
        float innerW = (bw - 2f * pad) * Math.max(0, Math.min(100, batteryPct)) / 100f;
        if (innerW > 0.5f) {
            canvas.drawRoundRect(new RectF(body.left + pad, top + pad, body.left + pad + innerW, body.bottom - pad), scale, scale, battFillPaint);
        }
        if (charging) {
            drawBolt(canvas, body.centerX(), y, bh * 0.65f);
        }
        Paint.FontMetrics fm = battTextPaint.getFontMetrics();
        float ty = y - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(txt, body.right + nubW + gap, ty, battTextPaint);

        if (editMode && Prefs.BATTERY.equals(selected)) {
            drawSelection(canvas, x, y, groupW + dp(12), bh + dp(10));
        }
    }

    private void drawBolt(Canvas c, float cx, float cy, float h) {
        float w = h * 0.6f;
        android.graphics.Path p = new android.graphics.Path();
        p.moveTo(cx + w * 0.10f, cy - h * 0.50f);
        p.lineTo(cx - w * 0.55f, cy + h * 0.08f);
        p.lineTo(cx - w * 0.05f, cy + h * 0.08f);
        p.lineTo(cx - w * 0.18f, cy + h * 0.55f);
        p.lineTo(cx + w * 0.55f, cy - h * 0.10f);
        p.lineTo(cx + w * 0.05f, cy - h * 0.10f);
        p.close();
        c.drawPath(p, boltPaint);
    }

    private void drawSelection(Canvas c, float cx, float cy, float w, float h) {
        RectF r = new RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        selectPaint.setColor(0xFF5AA8FF);
        c.drawRoundRect(r, dp(4), dp(4), selectPaint);
        // corner handles
        float hs = dp(3);
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setColor(0xFF5AA8FF);
        c.drawCircle(r.left, r.top, hs, hp);
        c.drawCircle(r.right, r.top, hs, hp);
        c.drawCircle(r.left, r.bottom, hs, hp);
        c.drawCircle(r.right, r.bottom, hs, hp);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!editMode) return super.onTouchEvent(e);
        float x = e.getX();
        float y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                String hit = hitTest(x, y);
                if (hit != null) {
                    selected = hit;
                    if (listener != null) listener.onSelected(hit);
                }
                dragging = (selected != null);
                dragStartX = x; dragStartY = y;
                dragStartPrefX = Prefs.x(getContext(), selected, isLandscape());
                dragStartPrefY = Prefs.y(getContext(), selected, isLandscape());
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging && selected != null) {
                    float dx = x - dragStartX;
                    float dy = y - dragStartY;
                    int nx = clamp(dragStartPrefX + Math.round(dx * 100f / getWidth()), 0, 100);
                    int ny = clamp(dragStartPrefY + Math.round(dy * 100f / getHeight()), 0, 100);
                    Prefs.setX(getContext(), selected, isLandscape(), nx);
                    Prefs.setY(getContext(), selected, isLandscape(), ny);
                    if (listener != null) listener.onMoved(selected);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
        }
        return super.onTouchEvent(e);
    }

    private String hitTest(float px, float py) {
        // pick nearest element center within a reasonable radius
        String best = null;
        float bestD = dp(60);
        for (String el : Prefs.ELEMENTS) {
            if (!Prefs.visible(getContext(), el, isLandscape())) continue;
            if (Prefs.AMPM.equals(el) && is24h) continue;
            float ex = getWidth() * Prefs.x(getContext(), el, isLandscape()) / 100f;
            float ey = getHeight() * Prefs.y(getContext(), el, isLandscape()) / 100f;
            float d = (float) Math.hypot(px - ex, py - ey);
            if (d < bestD) { bestD = d; best = el; }
        }
        return best;
    }

    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private static int blend(int c1, int c2, float t) {
        int r = (int) (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t);
        int g = (int) (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t);
        int b = (int) (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t);
        return Color.rgb(clamp(r,0,255), clamp(g,0,255), clamp(b,0,255));
    }
}
