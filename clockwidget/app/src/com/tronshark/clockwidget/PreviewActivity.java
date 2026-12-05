package com.tronshark.clockwidget;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

public class PreviewActivity extends Activity {
    private ClockWidgetView view;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new ClockWidgetView(this);
        view.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        setContentView(view);
    }

    @Override protected void onResume() { super.onResume(); if (view != null) view.start(); }
    @Override protected void onPause() { if (view != null) view.stop(); super.onPause(); }
}
