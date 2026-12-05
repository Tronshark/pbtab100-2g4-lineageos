package com.tronshark.clockwidget;

import android.service.dreams.DreamService;

public class ClockDream extends DreamService {
    private ClockWidgetView view;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setFullscreen(true);
        setInteractive(false);
        setScreenBright(false);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        view = new ClockWidgetView(this);
        setContentView(view);
        view.start();
    }

    @Override
    public void onDreamingStopped() {
        if (view != null) view.stop();
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (view != null) { view.stop(); view = null; }
        super.onDetachedFromWindow();
    }
}
