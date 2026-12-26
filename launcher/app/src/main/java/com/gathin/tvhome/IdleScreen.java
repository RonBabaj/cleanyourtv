package com.gathin.tvhome;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

/** What the idle TV shows, for ClockActivity (Home left untouched) and ClockDream (the system screensaver) alike. */
interface IdleScreen {
    View view();

    void start();

    void stop();

    /** For good: nothing may be started again. */
    void close();

    /** The lock screen chosen on the TV, or the launcher's drifting clock. */
    static IdleScreen create(Context context) {
        Config config = Config.load(context);
        LockChoice choice = LockChoice.load(context);
        if (!LockFace.DRIFT.equals(choice.style)) return new LockScene(context, config, choice);
        View root = LayoutInflater.from(context).inflate(R.layout.dream_clock, null);
        ClockFormat.apply(root, config.clockFormat);
        ClockScene scene = new ClockScene(root);
        scene.useHomeWallpaper(context);
        return scene;
    }
}
