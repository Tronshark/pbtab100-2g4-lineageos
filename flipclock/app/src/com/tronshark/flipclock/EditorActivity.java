package com.tronshark.flipclock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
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
            items = new String[] { "Resize whole clock (pinch also works)", "Resize Hour 1", "Resize Hour 2", "Resize Minute 1", "Resize Minute 2", "Reset whole clock size", "Reset H1/H2/M1/M2 sizes", "Change number color", "Change clock background", "Hide/remove clock" };
        } else if (Prefs.OBJ_DATE.equals(obj)) {
            items = new String[] { "Change color", "Adjust size", "Reset size to default", "Change date format", "Hide/remove" };
        } else if (Prefs.OBJ_BATTERY.equals(obj)) {
            items = new String[] { "Change color", "Adjust size", "Reset size to default", "Hide/remove" };
        } else { // AM/PM
            items = new String[] { "Change color", "Adjust size", "Reset size to default", "Hide/remove" };
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(label(obj))
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        handleObjectAction(obj, which);
                    }
                })
                .show();
    }

    private void handleObjectAction(final String obj, int which) {
        if (Prefs.OBJ_DATE.equals(obj)) {
            if (which == 0) showColorPicker(obj);
            else if (which == 1) showSizePicker(obj);
            else if (which == 2) { Prefs.resetObj(this,obj,view.isLandscape()); view.reloadPrefs(); }
            else if (which == 3) showDateFormatPicker();
            else if (which == 4) { Prefs.setObjVisible(this,obj,view.isLandscape(), false); view.reloadPrefs(); }
            return;
        }
        if (Prefs.OBJ_BATTERY.equals(obj) || Prefs.OBJ_AMPM.equals(obj)) {
            if (which == 0) showColorPicker(obj);
            else if (which == 1) showSizePicker(obj);
            else if (which == 2) { Prefs.resetObj(this,obj,view.isLandscape()); view.reloadPrefs(); }
            else if (which == 3) { Prefs.setObjVisible(this,obj,view.isLandscape(), false); view.reloadPrefs(); }
            return;
        }
        // clock box
        if (which == 0) showSizePicker(Prefs.OBJ_CLOCK);
        else if (which == 1) showSizePicker(Prefs.OBJ_H1);
        else if (which == 2) showSizePicker(Prefs.OBJ_H2);
        else if (which == 3) showSizePicker(Prefs.OBJ_M1);
        else if (which == 4) showSizePicker(Prefs.OBJ_M2);
        else if (which == 5) { boolean l=view.isLandscape(); Prefs.resetObj(this,Prefs.OBJ_CLOCK,l); Prefs.resetObj(this,Prefs.OBJ_H1,l); Prefs.resetObj(this,Prefs.OBJ_H2,l); Prefs.resetObj(this,Prefs.OBJ_M1,l); Prefs.resetObj(this,Prefs.OBJ_M2,l); view.reloadPrefs(); }
        else if (which == 6) { boolean l=view.isLandscape(); Prefs.resetObj(this,Prefs.OBJ_H1,l); Prefs.resetObj(this,Prefs.OBJ_H2,l); Prefs.resetObj(this,Prefs.OBJ_M1,l); Prefs.resetObj(this,Prefs.OBJ_M2,l); view.reloadPrefs(); }
        else if (which == 7) showColorPicker(Prefs.OBJ_CLOCK);
        else if (which == 8) showBgColorPicker();
        else if (which == 9) { Prefs.setObjVisible(this,Prefs.OBJ_CLOCK,view.isLandscape(), false); view.reloadPrefs(); }
    }

    @Override
    public void onEmptyLongPress() {
        String[] items = new String[] { "Change background color", "Set background photo", "Set background video", "Clear background media", "Add object/widget", "Open full settings" };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle("Background / Add")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) showBgColorPicker();
                        else if (which == 1) pickBgPhoto();
                        else if (which == 2) pickBgVideo();
                        else if (which == 3) { Prefs.setBgType(EditorActivity.this, Prefs.BG_COLOR); Prefs.setBgPhoto(EditorActivity.this,""); Prefs.setBgVideo(EditorActivity.this,""); view.reloadPrefs(); }
                        else if (which == 4) showAddObject();
                        else if (which == 5) startActivity(new Intent(EditorActivity.this, SettingsActivity.class));
                    }
                })
                .show();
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
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog).setTitle("Add object").setItems(arr, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                String obj = missing.get(which);
                Prefs.setObjVisible(EditorActivity.this, obj, view.isLandscape(), true);
                view.reloadPrefs();
            }
        }).show();
    }

    private void showDateFormatPicker() {
        final String[] labels = new String[] { "System default", "Short", "Long", "Medium", "Numeric", "ISO", "Hidden" };
        final String[] values = new String[] { Prefs.DATE_SYSTEM, Prefs.DATE_SHORT, Prefs.DATE_LONG, Prefs.DATE_MEDIUM, Prefs.DATE_NUMERIC, Prefs.DATE_ISO, Prefs.DATE_NONE };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog).setTitle("Date format").setItems(labels, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) { Prefs.putString(EditorActivity.this, Prefs.KEY_DATE_FORMAT, values[which]); view.reloadPrefs(); }
        }).show();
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

    private void pickBgPhoto() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*");
        startActivityForResult(i, REQ_BG_PHOTO);
    }
    private void pickBgVideo() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("video/*");
        startActivityForResult(i, REQ_BG_VIDEO);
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
        if (requestCode == REQ_BG_PHOTO) { Prefs.setBgPhoto(this, s); Prefs.setBgType(this, Prefs.BG_PHOTO); }
        else if (requestCode == REQ_BG_VIDEO) { Prefs.setBgVideo(this, s); Prefs.setBgType(this, Prefs.BG_VIDEO); }
        else if (requestCode == REQ_OBJ_PHOTO && pendingPhotoObj != null) { Prefs.setObjPhoto(this, pendingPhotoObj, view.isLandscape(), s); pendingPhotoObj = null; }
        // recreate so VideoView/photo background refreshes cleanly
        recreate();
    }

    private String label(String obj) {
        for (int i=0;i<Prefs.OBJECTS.length;i++) if (Prefs.OBJECTS[i].equals(obj)) return Prefs.OBJECT_LABELS[i];
        return obj;
    }

    private int dp(int v) { float d = getResources().getDisplayMetrics().density; return Math.round(v * d); }
}
