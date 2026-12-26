package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

/** The lock screen chosen on the TV (LockSettingsActivity), kept with the launcher's other on-TV settings. */
final class LockChoice {
    static final String STYLE_KEY = "lock_style", WALLPAPER_KEY = "lock_wallpaper", COLOR_KEY = "lock_color";
    /** Minutes Home may sit untouched, over home_idle_clock_minutes. */
    static final String MINUTES_KEY = "lock_minutes";
    static final String[] KEYS = {STYLE_KEY, WALLPAPER_KEY, COLOR_KEY, MINUTES_KEY};

    /** A LockFace style; without a choice, the drifting clock the launcher always had. */
    final String style;
    /** A picture's file name, WallpaperRotation.CHOICE_NONE for black, or null for whatever Home shows. */
    final String wallpaper;
    final String color;

    private LockChoice(String style, String wallpaper, String color) {
        this.style = style;
        this.wallpaper = wallpaper;
        this.color = color;
    }

    static LockChoice load(Context context) {
        SharedPreferences choices = context.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        String style = choices.getString(STYLE_KEY, LockFace.DRIFT);
        return new LockChoice(LockFace.known(style) ? style : LockFace.DRIFT, choices.getString(WALLPAPER_KEY, null),
                choices.getString(COLOR_KEY, LockFace.MATCHED));
    }

    static void clear(SharedPreferences.Editor editor) {
        for (String key : KEYS) editor.remove(key);
    }

    static boolean any(SharedPreferences choices) {
        for (String key : KEYS) if (choices.contains(key)) return true;
        return false;
    }
}
