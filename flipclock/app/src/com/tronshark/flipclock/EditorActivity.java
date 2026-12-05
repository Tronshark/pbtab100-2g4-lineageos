package com.tronshark.flipclock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class EditorActivity extends Activity implements FlipClockView.EditorListener {

    private static final int REQ_BG_PHOTO = 101;
    private static final int REQ_BG_VIDEO = 102;
    private static final int REQ_OBJ_PHOTO = 103;

    private FlipClockView view;
    private TextView hint;
    private String pendingPhotoObj = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        final android.widget.VideoView vv = new android.widget.VideoView(this);
        root.addView(vv, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        view = new FlipClockView(this);
        view.setEditorMode(true);
        view.setEditorListener(this);
        view.setBackgroundColor(Color.TRANSPARENT);
        root.addView(view, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        try {
            if (Prefs.BG_VIDEO.equals(Prefs.bgType(this))) {
                String vuri = Prefs.bgVideo(this);
                if (vuri != null && !vuri.isEmpty()) {
                    vv.setVideoURI(Uri.parse(vuri));
                    vv.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
                        @Override public void onPrepared(android.media.MediaPlayer mp) { mp.setLooping(true); vv.start(); }
                    });
                }
            } else {
                vv.setVisibility(View.GONE);
            }
        } catch (Exception ignored) { vv.setVisibility(View.GONE); }

        hint = new TextView(this);
        hint.setText("Long press object to edit. Long press empty space to add/background. Drag to top to delete.");
        hint.setTextColor(0xCCFFFFFF);
        hint.setTextSize(12f);
        hint.setBackgroundColor(0x66000000);
        hint.setPadding(dp(10), dp(8), dp(10), dp(8));
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        hlp.gravity = Gravity.BOTTOM;
        root.addView(hint, hlp);

        setContentView(root);
        Toast.makeText(this, "Editor mode: drag objects, long press for options", Toast.LENGTH_LONG).show();
    }

    @Override protected void onResume() { super.onResume(); if (view != null) view.start(); }
    @Override protected void onPause() { if (view != null) view.stop(); super.onPause(); }

    @Override
    public void onObjectLongPress(final String obj) {
        String[] items;
        if (Prefs.OBJ_CLOCK.equals(obj)) {
            items = new String[] { "Change number color", "Change background", "Reset sizes to default", "Hide/remove clock" };
        } else if (Prefs.OBJ_DATE.equals(obj)) {
            items = new String[] { "Change color", "Change date format", "Reset size to default", "Hide/remove" };
        } else if (Prefs.OBJ_BATTERY.equals(obj)) {
            items = new String[] { "Change color", "Reset size to default", "Hide/remove" };
        } else { // AM/PM
            items = new String[] { "Change color", "Reset size to default", "Hide/remove" };
        }
        showIosMenu(label(obj), items, new MenuCb() {
            @Override public void onPick(int which) {
                handleObjectAction(obj, which);
            }
        });
    }

    private void handleObjectAction(final String obj, int which) {
        if (Prefs.OBJ_DATE.equals(obj)) {
            if (which == 0) showColorPicker(obj);
            else if (which == 1) showDateFormatPicker();
            else if (which == 2) { Prefs.resetObj(this,obj,view.isLandscape()); view.reloadPrefs(); }
            else if (which == 3) { Prefs.setObjVisible(this,obj,view.isLandscape(), false); view.reloadPrefs(); }
            return;
        }
        if (Prefs.OBJ_BATTERY.equals(obj) || Prefs.OBJ_AMPM.equals(obj)) {
            if (which == 0) showColorPicker(obj);
            else if (which == 1) { Prefs.resetObj(this,obj,view.isLandscape()); view.reloadPrefs(); }
            else if (which == 2) { Prefs.setObjVisible(this,obj,view.isLandscape(), false); view.reloadPrefs(); }
            return;
        }
        // clock box
        if (which == 0) showColorPicker(Prefs.OBJ_CLOCK);
        else if (which == 1) showBgColorPicker();
        else if (which == 2) { boolean l=view.isLandscape(); Prefs.resetObj(this,Prefs.OBJ_CLOCK,l); Prefs.resetObj(this,Prefs.OBJ_H1,l); Prefs.resetObj(this,Prefs.OBJ_H2,l); Prefs.resetObj(this,Prefs.OBJ_M1,l); Prefs.resetObj(this,Prefs.OBJ_M2,l); view.reloadPrefs(); }
        else if (which == 3) { Prefs.setObjVisible(this,Prefs.OBJ_CLOCK,view.isLandscape(), false); view.reloadPrefs(); }
    }

    @Override
    public void onEmptyLongPress() {
        String[] items = new String[] { "Change background color", "Set background photo / video", "Clear background media", "Add object/widget", "Open full settings" };
        showIosMenu("Background / Add", items, new MenuCb() {
            @Override public void onPick(int which) {
                if (which == 0) showBgColorPicker();
                else if (which == 1) pickBgMedia();
                else if (which == 2) { Prefs.setBgType(EditorActivity.this, Prefs.BG_COLOR); Prefs.setBgPhoto(EditorActivity.this,""); Prefs.setBgVideo(EditorActivity.this,""); view.reloadPrefs(); recreate(); }
                else if (which == 3) showAddObject();
                else if (which == 4) startActivity(new Intent(EditorActivity.this, SettingsActivity.class));
            }
        });
    }

    private void showAddObject() {
        final java.util.ArrayList<String> missing = new java.util.ArrayList<String>();
        final java.util.ArrayList<String> labels = new java.util.ArrayList<String>();
        boolean land = view.isLandscape();
        for (int i = 0; i < Prefs.OBJECTS.length; i++) {
            if (!Prefs.objVisible(this, Prefs.OBJECTS[i], land)) {
                missing.add(Prefs.OBJECTS[i]);
                labels.add(Prefs.OBJECT_LABELS[i]);
            }
        }
        if (missing.isEmpty()) { Toast.makeText(this, "All objects are already visible", Toast.LENGTH_SHORT).show(); return; }
        CharSequence[] arr = labels.toArray(new CharSequence[0]);
        String[] arrS = labels.toArray(new String[0]);
        showIosMenu("Add object", arrS, new MenuCb() {
            @Override public void onPick(int which) {
                String obj = missing.get(which);
                Prefs.setObjVisible(EditorActivity.this, obj, view.isLandscape(), true);
                view.reloadPrefs();
            }
        });
    }

    private void showDateFormatPicker() {
        final String[] labels = new String[] { "System default", "Short", "Long", "Medium", "Numeric", "ISO", "Hidden" };
        final String[] values = new String[] { Prefs.DATE_SYSTEM, Prefs.DATE_SHORT, Prefs.DATE_LONG, Prefs.DATE_MEDIUM, Prefs.DATE_NUMERIC, Prefs.DATE_ISO, Prefs.DATE_NONE };
        showIosMenu("Date format", labels, new MenuCb() {
            @Override public void onPick(int which) { Prefs.putString(EditorActivity.this, Prefs.KEY_DATE_FORMAT, values[which]); view.reloadPrefs(); }
        });
    }

    private void showSizePicker(final String obj) {
        final boolean land = view.isLandscape();
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(16), dp(12), dp(16), 0);
        final TextView t = new TextView(this);
        final SeekBar sb = new SeekBar(this); sb.setMax(200); // 20..220
        int cur = Prefs.objSize(this, obj, land);
        sb.setProgress(cur - 20); t.setText("Size: " + cur + "%");
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) { int v=20+progress; t.setText("Size: "+v+"%"); if(fromUser){ Prefs.setObjSize(EditorActivity.this,obj,land,v); view.reloadPrefs(); } }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {} @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        box.addView(t); box.addView(sb);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog).setTitle("Adjust size").setView(box).setPositiveButton("OK", null).show();
    }

    private void showColorPicker(final String obj) { showRgbPicker("Color", Prefs.objColor(this,obj,view.isLandscape()), new ColorCb(){ public void onColor(int c){ Prefs.setObjColor(EditorActivity.this,obj,view.isLandscape(),c); view.reloadPrefs(); }}); }
    private void showCardColorPicker(final String obj) { showRgbPicker("Card color", Prefs.objColor(this,obj,view.isLandscape()), new ColorCb(){ public void onColor(int c){ Prefs.setObjColor(EditorActivity.this,obj,view.isLandscape(),c); view.reloadPrefs(); }}); }
    private void showBgColorPicker() { showRgbPicker("Background color", Prefs.bgColor(this), new ColorCb(){ public void onColor(int c){ Prefs.putInt(EditorActivity.this,Prefs.KEY_BG,c); Prefs.setBgType(EditorActivity.this,Prefs.BG_COLOR); view.reloadPrefs(); }}); }

    private interface ColorCb { void onColor(int c); }
    private void showRgbPicker(String title, int initial, final ColorCb cb) {
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(16), dp(12), dp(16), 0);
        final View swatch = new View(this); LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)); slp.bottomMargin=dp(8); box.addView(swatch, slp);
        final int[] rgb = new int[]{Color.red(initial), Color.green(initial), Color.blue(initial)};
        final TextView hex = new TextView(this); box.addView(hex);
        final Runnable apply = new Runnable(){ public void run(){ int c=Color.rgb(rgb[0],rgb[1],rgb[2]); swatch.setBackgroundColor(c); hex.setText(String.format("#%06X", (0xFFFFFF&c))); cb.onColor(c);} };
        String[] names = new String[]{"Red","Green","Blue"};
        for (int i=0;i<3;i++){
            final int idx=i; final TextView lab = new TextView(this); lab.setText(names[i]+": "+rgb[i]); box.addView(lab);
            SeekBar sb = new SeekBar(this); sb.setMax(255); sb.setProgress(rgb[i]);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) { rgb[idx]=progress; lab.setText(names[idx]+": "+progress); apply.run(); }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {} @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            box.addView(sb);
        }
        apply.run();
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog).setTitle(title).setView(box).setPositiveButton("OK", null).show();
    }

    private void pickBgMedia() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] { "image/*", "video/*" });
        startActivityForResult(i, REQ_BG_PHOTO); // will detect type in result
    }
    private void pickObjectPhoto(String obj) {
        pendingPhotoObj = obj;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*");
        startActivityForResult(i, REQ_OBJ_PHOTO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
        String s = uri.toString();
        if (requestCode == REQ_BG_PHOTO || requestCode == REQ_BG_VIDEO) {
            String type = getContentResolver().getType(uri);
            if (type != null && type.startsWith("video")) { Prefs.setBgVideo(this, s); Prefs.setBgType(this, Prefs.BG_VIDEO); }
            else { Prefs.setBgPhoto(this, s); Prefs.setBgType(this, Prefs.BG_PHOTO); }
        }
        else if (requestCode == REQ_OBJ_PHOTO && pendingPhotoObj != null) { Prefs.setObjPhoto(this, pendingPhotoObj, view.isLandscape(), s); pendingPhotoObj = null; }
        // recreate so VideoView/photo background refreshes cleanly
        recreate();
    }

    private String label(String obj) {
        for (int i=0;i<Prefs.OBJECTS.length;i++) if (Prefs.OBJECTS[i].equals(obj)) return Prefs.OBJECT_LABELS[i];
        return obj;
    }

    private int dp(int v) { float d = getResources().getDisplayMetrics().density; return Math.round(v * d); }

    private interface MenuCb { void onPick(int which); }

    private void showIosMenu(String title, String[] items, final MenuCb cb) {
        final android.app.Dialog d = new android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        d.setCanceledOnTouchOutside(true);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackgroundColor(0x33000000);
        wrap.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(16), dp(12), dp(16), dp(16));
        sheet.setClickable(true);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xF21C1C1E);
        cardBg.setCornerRadius(dp(22));
        sheet.setBackground(cardBg);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(0xFF9A9AA0);
        t.setTextSize(13f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(10), dp(8), dp(14));
        sheet.addView(t);

        View line = new View(this);
        line.setBackgroundColor(0x33FFFFFF);
        sheet.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView it = new TextView(this);
            it.setText(items[i]);
            it.setTextColor(0xFF4DA3FF);
            it.setTextSize(17f);
            it.setGravity(Gravity.CENTER);
            it.setPadding(dp(12), dp(16), dp(12), dp(16));
            it.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { d.dismiss(); cb.onPick(idx); }
            });
            sheet.addView(it);
            if (i < items.length - 1) {
                View div = new View(this);
                div.setBackgroundColor(0x22FFFFFF);
                sheet.addView(div, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
            }
        }

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        flp.gravity = Gravity.BOTTOM;
        flp.leftMargin = dp(12); flp.rightMargin = dp(12); flp.bottomMargin = dp(12);
        wrap.addView(sheet, flp);

        TextView cancel = new TextView(this);
        cancel.setText("Cancel");
        cancel.setTextColor(0xFF4DA3FF);
        cancel.setTextSize(18f);
        cancel.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(dp(12), dp(16), dp(12), dp(16));
        GradientDrawable cBg = new GradientDrawable(); cBg.setColor(0xFF2C2C2E); cBg.setCornerRadius(dp(16));
        cancel.setBackground(cBg);
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.BOTTOM;
        clp.leftMargin = dp(12); clp.rightMargin = dp(12); clp.bottomMargin = dp(12);
        // put cancel below by adding to sheet area differently: easier to use a container
        // rebuild wrap with container
        wrap.removeView(sheet);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setClickable(true);
        container.addView(sheet);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cancelLp.topMargin = dp(10);
        container.addView(cancel, cancelLp);

        FrameLayout.LayoutParams contLp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        contLp.gravity = Gravity.BOTTOM;
        contLp.leftMargin = dp(12); contLp.rightMargin = dp(12); contLp.bottomMargin = dp(16);
        wrap.addView(container, contLp);

        d.setContentView(wrap);
        d.show();
    }
}
