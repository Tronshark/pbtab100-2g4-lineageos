package com.tronshark.clockwidget;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

public final class Prefs {
    private static final String NAME = "clockwidget_prefs";

    public static final String TIME = "time";
    public static final String AMPM = "ampm";
    public static final String DATE = "date";
    public static final String BATTERY = "battery";
    public static final String[] ELEMENTS = new String[] { TIME, AMPM, DATE, BATTERY };
    public static final String[] ELEMENT_LABELS = new String[] { "Time", "AM/PM", "Date", "Battery" };

    public static final String KEY_BG = "bg";
    public static final String KEY_TIME_FORMAT = "time_format"; // system/12/24
    public static final String KEY_DATE_FORMAT = "date_format";

    public static final String TIME_SYSTEM = "system";
    public static final String TIME_12 = "12";
    public static final String TIME_24 = "24";

    public static final String DATE_SYSTEM = "system";
    public static final String DATE_SHORT = "short";
    public static final String DATE_LONG = "long";
    public static final String DATE_MEDIUM = "medium";
    public static final String DATE_NUMERIC = "numeric";
    public static final String DATE_ISO = "iso";
    public static final String DATE_NONE = "none";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    private static String k(String element, boolean land, String prop) {
        return (land ? "l_" : "p_") + element + "_" + prop;
    }

    public static boolean visible(Context c, String el, boolean land) {
        return sp(c).getBoolean(k(el, land, "visible"), defaultVisible(el));
    }
    public static int x(Context c, String el, boolean land) { return sp(c).getInt(k(el, land, "x"), defaultX(el, land)); }
    public static int y(Context c, String el, boolean land) { return sp(c).getInt(k(el, land, "y"), defaultY(el, land)); }
    public static int size(Context c, String el, boolean land) { return sp(c).getInt(k(el, land, "size"), defaultSize(el, land)); }
    public static int color(Context c, String el, boolean land) { return sp(c).getInt(k(el, land, "color"), defaultColor(el)); }

    public static void setVisible(Context c, String el, boolean land, boolean v) { sp(c).edit().putBoolean(k(el, land, "visible"), v).apply(); }
    public static void setX(Context c, String el, boolean land, int v) { sp(c).edit().putInt(k(el, land, "x"), clamp(v,0,100)).apply(); }
    public static void setY(Context c, String el, boolean land, int v) { sp(c).edit().putInt(k(el, land, "y"), clamp(v,0,100)).apply(); }
    public static void setSize(Context c, String el, boolean land, int v) { sp(c).edit().putInt(k(el, land, "size"), clamp(v,10,200)).apply(); }
    public static void setColor(Context c, String el, boolean land, int v) { sp(c).edit().putInt(k(el, land, "color"), v).apply(); }

    public static int bg(Context c) { return sp(c).getInt(KEY_BG, Color.BLACK); }
    public static void setBg(Context c, int v) { sp(c).edit().putInt(KEY_BG, v).apply(); }

    public static String timeFormat(Context c) { return sp(c).getString(KEY_TIME_FORMAT, TIME_SYSTEM); }
    public static void setTimeFormat(Context c, String v) { sp(c).edit().putString(KEY_TIME_FORMAT, v).apply(); }
    public static String dateFormat(Context c) { return sp(c).getString(KEY_DATE_FORMAT, DATE_SYSTEM); }
    public static void setDateFormat(Context c, String v) { sp(c).edit().putString(KEY_DATE_FORMAT, v).apply(); }

    public static void resetElement(Context c, String el, boolean land) {
        SharedPreferences.Editor e = sp(c).edit();
        e.remove(k(el, land, "visible"));
        e.remove(k(el, land, "x"));
        e.remove(k(el, land, "y"));
        e.remove(k(el, land, "size"));
        e.remove(k(el, land, "color"));
        e.apply();
    }

    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    private static boolean defaultVisible(String el) {
        return true; // AM/PM shown but will auto-hide in 24h mode
    }

    private static int defaultX(String el, boolean land) {
        return 50;
    }

    private static int defaultY(String el, boolean land) {
        if (!land) {
            if (TIME.equals(el)) return 36;
            if (AMPM.equals(el)) return 52;
            if (DATE.equals(el)) return 62;
            if (BATTERY.equals(el)) return 72;
        } else {
            if (TIME.equals(el)) return 42;
            if (AMPM.equals(el)) return 42;
            if (DATE.equals(el)) return 68;
            if (BATTERY.equals(el)) return 80;
        }
        return 50;
    }

    private static int defaultSize(String el, boolean land) {
        if (!land) {
            if (TIME.equals(el)) return 100;
            if (AMPM.equals(el)) return 28;
            if (DATE.equals(el)) return 28;
            if (BATTERY.equals(el)) return 22;
        } else {
            if (TIME.equals(el)) return 100;
            if (AMPM.equals(el)) return 26;
            if (DATE.equals(el)) return 26;
            if (BATTERY.equals(el)) return 20;
        }
        return 30;
    }

    private static int defaultColor(String el) {
        if (TIME.equals(el)) return 0xFFF2F2F2;
        if (AMPM.equals(el)) return 0xFFB0B6BF;
        if (DATE.equals(el)) return 0xFFB0B6BF;
        if (BATTERY.equals(el)) return 0xFF8A9098;
        return 0xFFFFFFFF;
    }
}
