package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.io.File;

/**
 * The lock screen: a LockFace over a wallpaper of its own or Home's. Every minute the time changes, the clock steps a few
 * pixels aside so nothing burns in, and a picture with land of its own (wallpaper_land) takes another shape.
 */
final class LockScene implements IdleScreen {
    private static final long MINUTE_MS = 60_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final FrameLayout root;
    private final LockView clock;
    private final LockChoice choice;
    private final Config config;
    /** Null on black. */
    private final WallpaperPlayer player;
    /** The picture the clock's colour was taken from. */
    private File sampled;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            minute(true);
            handler.postDelayed(this, untilNextMinute());
        }
    };

    LockScene(Context context, Config config, LockChoice choice) {
        this.config = config;
        this.choice = choice;
        root = new FrameLayout(context);
        root.setBackgroundColor(0xFF000000);
        clock = new LockView(context, config.clockFormat);
        // Kept as a picture of its own, so the moving land behind it does not redraw the text's shadows.
        clock.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        clock.show(choice.style, choice.color, LockView.sample(null, 0));
        root.addView(clock, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        player = WallpaperRotation.CHOICE_NONE.equals(choice.wallpaper) ? null
                : WallpaperPlayer.forLock(context, root, config, picture(context, choice.wallpaper));
    }

    /** The chosen picture, or null for Home's: without a choice, or when the picture is gone. */
    static File picture(Context context, String name) {
        File dir = Config.dir(context);
        if (dir == null || name == null) return null;
        // As in Config: a theme's single wallpaper.jpg sits next to the collection's folder.
        File file = Config.WALLPAPER_NAME.equals(name) ? new File(dir, name) : new File(new File(dir, "wallpapers"), name);
        return file.isFile() ? file : null;
    }

    @Override
    public View view() {
        return root;
    }

    @Override
    public void start() {
        if (player != null) player.start();
        minute(false);
        clock.setAlpha(0f);
        clock.animate().alpha(1f).setDuration(900).start();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, untilNextMinute());
    }

    @Override
    public void stop() {
        handler.removeCallbacks(tick);
        clock.animate().cancel();
        if (player != null) player.stop();
    }

    @Override
    public void close() {
        stop();
        if (player != null) player.close();
    }

    private void minute(boolean animated) {
        long minute = System.currentTimeMillis() / MINUTE_MS;
        float[] nudge = LockFace.nudge(minute);
        float unit = root.getResources().getDisplayMetrics().widthPixels / 1920f;
        clock.setTranslationX(nudge[0] * unit);
        clock.setTranslationY(nudge[1] * unit);
        if (player != null) {
            player.update();
            File shown = player.shown();
            // The big clock hangs where the stars gather: they stay stars instead of a word behind the time.
            if (!(LockFace.BIG.equals(choice.style) && player.hasStars())) player.shape("lock" + minute, animated);
            if (shown != null && !shown.equals(sampled)) {
                sampled = shown;
                Bitmap small = LauncherSettingsActivity.thumbnail(shown, 240);
                clock.show(choice.style, choice.color, LockView.sample(small, config.wallpaperDim));
                if (small != null) small.recycle();
                return;
            }
        }
        clock.tick();
    }

    private static long untilNextMinute() {
        return MINUTE_MS - System.currentTimeMillis() % MINUTE_MS + 20;
    }
}
