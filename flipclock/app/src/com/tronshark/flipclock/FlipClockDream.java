package com.tronshark.flipclock;

import android.service.dreams.DreamService;

/**
 * The actual screen saver (Daydream) entry point.  It simply hosts a
 * {@link FlipClockView} full-screen for as long as the dream is showing.
 *
 * The service is declared in AndroidManifest.xml with
 * android.permission.BIND_DREAM_SERVICE, which is what makes it appear in
 * Settings -> Display -> Screen saver.
 */
public class FlipClockDream extends DreamService {

    private FlipClockView view;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Fill the panel, run without an interactive overlay (a tap dismisses
        // the dream and returns to the lock screen / home), and let the system
        // control panel brightness.
        setFullscreen(true);
        setInteractive(false);
        setScreenBright(false);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        view = new FlipClockView(this);
        setContentView(view);
        view.start();
    }

    @Override
    public void onDreamingStopped() {
        if (view != null) {
            view.stop();
        }
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (view != null) {
            view.stop();
            view = null;
        }
        super.onDetachedFromWindow();
    }
}
