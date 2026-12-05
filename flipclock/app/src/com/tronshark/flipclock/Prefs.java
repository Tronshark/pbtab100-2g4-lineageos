package com.tronshark.flipclock;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

/**
 * Small settings store for the clock face.  All values have safe defaults so
 * the clock works with no prior configuration.
 */
public final class Prefs {

    private static final String NAME = "flipclock_prefs";

    public static final String KEY_BG = "bg_color";
    public static final String KEY_THEME = "card_theme";
    public static final String KEY_TIME_FORMAT = "time_format";
    public static final String KEY_DATE_FORMAT = "date_format";
    public static final String KEY_CLOCK_SIZE = "clock_size";          // legacy
    public static final String KEY_CLOCK_SIZE_PORTRAIT = "clock_size_portrait";
    public static final String KEY_CLOCK_SIZE_LANDSCAPE = "clock_size_landscape";
    public static final String KEY_BATTERY = "battery_mode";           // below|bottom|hidden
    public static final String KEY_ACCENT = "accent_color";            // int color, 0 = default
    public static final String KEY_ACCENT_ENABLED = "accent_enabled";  // bool

    public static final int DEFAULT_SIZE = 100;
    public static final int MIN_SIZE = 60;
    public static final int MAX_SIZE = 160;

    public static final String BATTERY_BELOW = "below";
    public static final String BATTERY_BOTTOM = "bottom";
    public static final String BATTERY_HIDDEN = "hidden";

    // Object layout (widget-style editor)
    public static final String OBJ_CLOCK = "clock";
    public static final String OBJ_H1 = "h1";
    public static final String OBJ_H2 = "h2";
    public static final String OBJ_M1 = "m1";
    public static final String OBJ_M2 = "m2";
    public static final String OBJ_AMPM = "ampm";
    public static final String OBJ_DATE = "date";
    public static final String OBJ_BATTERY = "battery";
    // Movable objects on screen (clock is a single box containing H1/H2/M1/M2)
    public static final String[] OBJECTS = new String[]{OBJ_CLOCK,OBJ_AMPM,OBJ_DATE,OBJ_BATTERY};
    public static final String[] OBJECT_LABELS = new String[]{"Clock","AM/PM","Date","Battery"};
    public static final String[] DIGITS = new String[]{OBJ_H1,OBJ_H2,OBJ_M1,OBJ_M2};

    public static final String KEY_BG_TYPE = "bg_type"; // color|photo|video
    public static final String KEY_BG_PHOTO = "bg_photo";
    public static final String KEY_BG_VIDEO = "bg_video";
    public static final String BG_COLOR = "color";
    public static final String BG_PHOTO = "photo";
    public static final String BG_VIDEO = "video";


    // Time format values
    public static final String TIME_SYSTEM = "system";
    public static final String TIME_12 = "12";
    public static final String TIME_24 = "24";

    // Date format values
    public static final String DATE_SYSTEM = "system";
    public static final String DATE_SHORT = "short";    // Sat, Dec 6
    public static final String DATE_LONG = "long";      // Saturday, December 6, 2026
    public static final String DATE_MEDIUM = "medium";  // Dec 6, 2026
    public static final String DATE_NUMERIC = "numeric";// 12/06/2026 (locale)
    public static final String DATE_ISO = "iso";        // 2026-12-06
    public static final String DATE_NONE = "none";

    // Theme ids
    public static final String THEME_DARK = "dark";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_CREAM = "cream";
    public static final String THEME_BLUE = "blue";
    public static final String THEME_RED = "red";
    public static final String THEME_GREEN = "green";

    public static final int DEFAULT_BG = Color.BLACK;

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static int bgColor(Context c) {
        return sp(c).getInt(KEY_BG, DEFAULT_BG);
    }

    public static String theme(Context c) {
        return sp(c).getString(KEY_THEME, THEME_DARK);
    }

    public static String timeFormat(Context c) {
        return sp(c).getString(KEY_TIME_FORMAT, TIME_SYSTEM);
    }

    public static String dateFormat(Context c) {
        return sp(c).getString(KEY_DATE_FORMAT, DATE_SYSTEM);
    }

    public static int clockSize(Context c) {
        // legacy fallback
        int v = sp(c).getInt(KEY_CLOCK_SIZE, DEFAULT_SIZE);
        if (v < MIN_SIZE) return MIN_SIZE;
        if (v > MAX_SIZE) return MAX_SIZE;
        return v;
    }

    public static int clockSizePortrait(Context c) {
        SharedPreferences p = sp(c);
        int def = clockSize(c);
        int v = p.getInt(KEY_CLOCK_SIZE_PORTRAIT, def);
        if (v < MIN_SIZE) return MIN_SIZE;
        if (v > MAX_SIZE) return MAX_SIZE;
        return v;
    }

    public static int clockSizeLandscape(Context c) {
        SharedPreferences p = sp(c);
        int def = clockSize(c);
        int v = p.getInt(KEY_CLOCK_SIZE_LANDSCAPE, def);
        if (v < MIN_SIZE) return MIN_SIZE;
        if (v > MAX_SIZE) return MAX_SIZE;
        return v;
    }

    public static String batteryMode(Context c) {
        return sp(c).getString(KEY_BATTERY, BATTERY_BELOW);
    }

    public static boolean accentEnabled(Context c) {
        return sp(c).getBoolean(KEY_ACCENT_ENABLED, false);
    }

    public static int accentColor(Context c) {
        return sp(c).getInt(KEY_ACCENT, 0xFF7FC6FF);
    }

    public static void putInt(Context c, String key, int value) {
        sp(c).edit().putInt(key, value).apply();
    }

    public static void putString(Context c, String key, String value) {
        sp(c).edit().putString(key, value).apply();
    }

    public static void putBoolean(Context c, String key, boolean value) {
        sp(c).edit().putBoolean(key, value).apply();
    }

    private static String ok(String obj, boolean land, String prop) { return (land?"l_":"p_") + obj + "_" + prop; }
    public static boolean objVisible(Context c, String obj, boolean land) { return sp(c).getBoolean(ok(obj,land,"v"), true); }
    public static int objX(Context c, String obj, boolean land) { return sp(c).getInt(ok(obj,land,"x"), defX(obj,land)); }
    public static int objY(Context c, String obj, boolean land) { return sp(c).getInt(ok(obj,land,"y"), defY(obj,land)); }
    public static int objSize(Context c, String obj, boolean land) { return sp(c).getInt(ok(obj,land,"s"), defS(obj,land)); }
    public static int objColor(Context c, String obj, boolean land) { return sp(c).getInt(ok(obj,land,"c"), defC(obj)); }
    public static String objPhoto(Context c, String obj, boolean land) { return sp(c).getString(ok(obj,land,"photo"), ""); }
    public static void setObjVisible(Context c, String obj, boolean land, boolean v){ sp(c).edit().putBoolean(ok(obj,land,"v"),v).apply(); }
    public static void setObjX(Context c, String obj, boolean land, int v){ sp(c).edit().putInt(ok(obj,land,"x"),clamp(v,0,100)).apply(); }
    public static void setObjY(Context c, String obj, boolean land, int v){ sp(c).edit().putInt(ok(obj,land,"y"),clamp(v,0,100)).apply(); }
    public static void setObjSize(Context c, String obj, boolean land, int v){ sp(c).edit().putInt(ok(obj,land,"s"),clamp(v,20,220)).apply(); }
    public static void setObjColor(Context c, String obj, boolean land, int v){ sp(c).edit().putInt(ok(obj,land,"c"),v).apply(); }
    public static void setObjPhoto(Context c, String obj, boolean land, String v){ sp(c).edit().putString(ok(obj,land,"photo"),v).apply(); }
    public static void resetObj(Context c, String obj, boolean land){
        SharedPreferences.Editor e = sp(c).edit();
        e.remove(ok(obj,land,"v")); e.remove(ok(obj,land,"x")); e.remove(ok(obj,land,"y")); e.remove(ok(obj,land,"s")); e.remove(ok(obj,land,"c")); e.remove(ok(obj,land,"photo")); e.apply();
    }
    public static String bgType(Context c){ return sp(c).getString(KEY_BG_TYPE, BG_COLOR); }
    public static String bgPhoto(Context c){ return sp(c).getString(KEY_BG_PHOTO, ""); }
    public static String bgVideo(Context c){ return sp(c).getString(KEY_BG_VIDEO, ""); }
    public static void setBgType(Context c,String v){ sp(c).edit().putString(KEY_BG_TYPE,v).apply(); }
    public static void setBgPhoto(Context c,String v){ sp(c).edit().putString(KEY_BG_PHOTO,v).apply(); }
    public static void setBgVideo(Context c,String v){ sp(c).edit().putString(KEY_BG_VIDEO,v).apply(); }

    private static int clamp(int v,int min,int max){ return Math.max(min, Math.min(max,v)); }
    private static int defS(String obj, boolean land){ if (OBJ_AMPM.equals(obj)) return 30; if (OBJ_DATE.equals(obj)) return 28; if (OBJ_BATTERY.equals(obj)) return 22; return 100; }
    private static int defC(String obj){ if (OBJ_DATE.equals(obj)||OBJ_AMPM.equals(obj)||OBJ_BATTERY.equals(obj)) return 0xFFB0B6BF; return 0xFFF2F2F2; }
    private static int defX(String obj, boolean land){
        if (!land){
            if (OBJ_H1.equals(obj)) return 30; if (OBJ_H2.equals(obj)) return 70;
            if (OBJ_M1.equals(obj)) return 30; if (OBJ_M2.equals(obj)) return 70;
            return 50;
        } else {
            if (OBJ_H1.equals(obj)) return 22; if (OBJ_H2.equals(obj)) return 40;
            if (OBJ_M1.equals(obj)) return 60; if (OBJ_M2.equals(obj)) return 78;
            return 50;
        }
    }
    private static int defY(String obj, boolean land){
        if (!land){
            if (OBJ_H1.equals(obj)||OBJ_H2.equals(obj)) return 30;
            if (OBJ_M1.equals(obj)||OBJ_M2.equals(obj)) return 58;
            if (OBJ_AMPM.equals(obj)) return 72; if (OBJ_DATE.equals(obj)) return 80; if (OBJ_BATTERY.equals(obj)) return 88;
        } else {
            if (OBJ_H1.equals(obj)||OBJ_H2.equals(obj)||OBJ_M1.equals(obj)||OBJ_M2.equals(obj)) return 42;
            if (OBJ_AMPM.equals(obj)) return 24; if (OBJ_DATE.equals(obj)) return 68; if (OBJ_BATTERY.equals(obj)) return 82;
        }
        return 50;
    }

    public static final class Theme {
        public final String id;
        public final String label;
        public final int cardTop;
        public final int cardBottom;
        public final int digit;
        public final int seam;
        public final int seamHi;
        public final int outline;

        public Theme(String id, String label, int cardTop, int cardBottom,
                     int digit, int seam, int seamHi, int outline) {
            this.id = id;
            this.label = label;
            this.cardTop = cardTop;
            this.cardBottom = cardBottom;
            this.digit = digit;
            this.seam = seam;
            this.seamHi = seamHi;
            this.outline = outline;
        }
    }

    public static final Theme[] THEMES = new Theme[] {
            new Theme(THEME_DARK, "Dark flap",
                    0xFF26262A, 0xFF161618, 0xFFF5F5F7,
                    0xFF060607, 0xFF2E2E31, 0xFF2C2C2E),
            new Theme(THEME_LIGHT, "Light flap",
                    0xFFF2F2F4, 0xFFDCDDE2, 0xFF1A1A1C,
                    0xFFB8BAC2, 0xFFF8F8FA, 0xFFC8CAD2),
            new Theme(THEME_CREAM, "Cream",
                    0xFFF3ECD8, 0xFFE3D8BC, 0xFF2A2418,
                    0xFFC8B890, 0xFFFAF4E4, 0xFFD0C4A4),
            new Theme(THEME_BLUE, "Midnight blue",
                    0xFF1C2740, 0xFF101828, 0xFFE8EEF8,
                    0xFF0A1020, 0xFF2C3A58, 0xFF263250),
            new Theme(THEME_RED, "Red",
                    0xFF3A1C1E, 0xFF241012, 0xFFF8ECEC,
                    0xFF1A0A0C, 0xFF5A2C30, 0xFF4A2428),
            new Theme(THEME_GREEN, "Green terminal",
                    0xFF162218, 0xFF0E1810, 0xFF7CFF8A,
                    0xFF081008, 0xFF284030, 0xFF203828),
    };

    public static Theme themeFor(Context c) {
        String id = theme(c);
        for (Theme t : THEMES) {
            if (t.id.equals(id)) return t;
        }
        return THEMES[0];
    }

    public static final int[] BG_COLORS = new int[] {
            Color.BLACK,
            0xFF101114,
            0xFF1A1A1A,
            0xFF0E1520,
            0xFF141A14,
            0xFF1C1414,
            0xFFF2F2F2,
    };

    public static final String[] BG_NAMES = new String[] {
            "Black",
            "Dark gray",
            "Charcoal",
            "Navy",
            "Dark green",
            "Dark red",
            "White",
    };
}
