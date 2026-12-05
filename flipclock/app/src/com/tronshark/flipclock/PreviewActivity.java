package com.tronshark.flipclock;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

/**
 * A normal launcher activity that shows the clock face so the design can be
 * checked without waiting for the screen saver.  Tapping anywhere closes it.
 */
public class PreviewActivity extends Activity {

    private FlipClockView view;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        view = new FlipClockView(this);
        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        setContentView(view);

        Toast.makeText(this, "Tap anywhere to close", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (view != null) {
            view.start();
        }
    }

    @Override
    protected void onPause() {
        if (view != null) {
            view.stop();
        }
        super.onPause();
    }
}
