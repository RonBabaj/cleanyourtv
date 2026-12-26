package com.gathin.tvhome;

import android.service.dreams.DreamService;

/**
 * Screensaver: the lock screen chosen in the launcher's settings (LockScene), or without a choice the thin clock and date
 * on black over a slow ambient glow (ClockScene). No network.
 */
public class ClockDream extends DreamService {

    private IdleScreen scene;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);   // any key wakes the TV back to where it was
        setFullscreen(true);
        setScreenBright(false);
        scene = IdleScreen.create(this);
        setContentView(scene.view());
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        scene.start();
    }

    @Override
    public void onDreamingStopped() {
        scene.stop();
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (scene != null) scene.close();
        super.onDetachedFromWindow();
    }
}
