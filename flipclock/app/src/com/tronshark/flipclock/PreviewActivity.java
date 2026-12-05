package com.tronshark.flipclock;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Launcher preview of the clock face.  Tap the gear to open settings; tap
 * anywhere else to close.
 */
public class PreviewActivity extends Activity {

    private FlipClockView view;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        view = new FlipClockView(this);
        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(view, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        TextView gear = new TextView(this);
        gear.setText("Settings \u2699");
        gear.setTextColor(0xCCBFC5CE);
        gear.setTextSize(14f);
        gear.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x55303030);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0x55AAAAAA);
        gear.setBackground(bg);
        gear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(PreviewActivity.this, SettingsActivity.class));
            }
        });

        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        glp.gravity = Gravity.BOTTOM | Gravity.END;
        glp.setMargins(dp(16), dp(16), dp(16), dp(24));
        root.addView(gear, glp);

        TextView hint = new TextView(this);
        hint.setText("Tap clock to close");
        hint.setTextColor(0x66BFC5CE);
        hint.setTextSize(12f);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        hlp.gravity = Gravity.BOTTOM | Gravity.START;
        hlp.setMargins(dp(18), dp(16), dp(16), dp(30));
        root.addView(hint, hlp);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (view != null) {
            view.start(); // reloads prefs
        }
    }

    @Override
    protected void onPause() {
        if (view != null) {
            view.stop();
        }
        super.onPause();
    }

    private int dp(int v) {
        float d = getResources().getDisplayMetrics().density;
        return Math.round(v * d);
    }
}
