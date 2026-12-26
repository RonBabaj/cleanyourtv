package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The lock screen's settings: ready-made ones, or a wallpaper, a clock and a colour of your own. Saved at once. */
public final class LockSettingsActivity extends Activity {
    private static final int THUMB_W_DP = 144, THUMB_H_DP = 81, PREVIEW_W_DP = 400;
    private static final int[] MINUTES = {0, 2, 5, 10, 15};
    private static final int[] STYLE_IDS = {R.id.lockBig, R.id.lockCorner, R.id.lockStacked, R.id.lockLine, R.id.lockDrift};
    private static final int[] COLOR_IDS = {R.id.lockMatched, R.id.lockWhite, R.id.lockOrange};
    private static final int[] MINUTE_IDS = {R.id.lockOff, R.id.lock2, R.id.lock5, R.id.lock10, R.id.lock15};

    private SharedPreferences choices;
    private Config config;
    private final List<LockPreset> presets = new ArrayList<>();
    private final List<View> presetTiles = new ArrayList<>();
    /** The wallpaper strip, and what each tile saves: null for Home's, CHOICE_NONE for black, or a file name. */
    private final List<View> wallpaperTiles = new ArrayList<>();
    private final List<String> wallpaperKeys = new ArrayList<>();
    private TextView presetName, wallpaperName;
    private ImageView previewPicture;
    private LockView previewClock;
    /** What the preview's picture is of, so that a late decode of another one is dropped. */
    private File previewFile;
    /** Decodes the pictures one at a time, off the UI thread. */
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    /** The strips show the same pictures: each is decoded once. Touched by the decoder's thread only. */
    private final Map<File, Bitmap> thumbnails = new HashMap<>();

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_lock_settings);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        config = Config.load(this);
        presetName = findViewById(R.id.lockPresetName);
        wallpaperName = findViewById(R.id.lockWallpaperName);

        FrameLayout preview = findViewById(R.id.lockPreview);
        preview.setClipToOutline(true);
        previewPicture = new ImageView(this);
        previewPicture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        previewPicture.setColorFilter(dim());
        previewClock = new LockView(this, config.clockFormat);
        preview.addView(previewPicture, fill());
        preview.addView(previewClock, fill());

        for (int i = 0; i < STYLE_IDS.length; i++) segment(STYLE_IDS[i], LockChoice.STYLE_KEY, LockFace.STYLES[i]);
        for (int i = 0; i < COLOR_IDS.length; i++) segment(COLOR_IDS[i], LockChoice.COLOR_KEY, LockFace.COLORS[i]);
        for (int i = 0; i < MINUTE_IDS.length; i++) {
            final int minutes = MINUTES[i];
            findViewById(MINUTE_IDS[i]).setOnClickListener(v -> {
                // Home reads the time when it is rebuilt, which the change count asks for.
                choices.edit().putInt(LockChoice.MINUTES_KEY, minutes).putLong(Config.SETTINGS_REVISION_KEY,
                        choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
                refresh();
            });
        }
        findViewById(R.id.lockTry).setOnClickListener(v -> startActivity(new Intent(this, ClockActivity.class)));
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            View content = findViewById(android.R.id.content);
            content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            RtlRows.mirror(content);
        }
        buildPresets();
        buildWallpapers();
        refresh();
        int preset = currentPreset();
        if (!presetTiles.isEmpty()) presetTiles.get(Math.max(0, preset)).requestFocus();
    }

    private void segment(int id, String key, String value) {
        findViewById(id).setOnClickListener(v -> {
            choices.edit().putString(key, value).apply();
            refresh();
        });
    }

    private void buildPresets() {
        LinearLayout strip = findViewById(R.id.lockPresets);
        for (LockPreset preset : LockPreset.ALL) {
            File picture = LockScene.picture(this, preset.wallpaper);
            if (picture == null) continue;
            LockView clock = new LockView(this, config.clockFormat);
            View tile = tile(picture, WallpaperNames.label(preset.wallpaper), clock, preset.style, preset.color);
            tile.setOnFocusChangeListener((v, focused) -> namePreset(focused ? preset : null));
            tile.setOnClickListener(v -> {
                choices.edit().putString(LockChoice.STYLE_KEY, preset.style).putString(LockChoice.COLOR_KEY, preset.color)
                        .putString(LockChoice.WALLPAPER_KEY, preset.wallpaper).apply();
                refresh();
            });
            presets.add(preset);
            presetTiles.add(tile);
            add(strip, tile);
        }
    }

    private void buildWallpapers() {
        LinearLayout strip = findViewById(R.id.lockWallpapers);
        addWallpaper(strip, null);
        File dir = Config.dir(this);
        List<File> images = new ArrayList<>(WallpaperRotation.images(dir == null ? null : new File(dir, "wallpapers")));
        File single = dir == null ? null : new File(dir, Config.WALLPAPER_NAME);
        if (single != null && single.isFile()) images.add(0, single);
        for (File image : images) addWallpaper(strip, image.getName());
        addWallpaper(strip, WallpaperRotation.CHOICE_NONE);
    }

    private void addWallpaper(LinearLayout strip, String key) {
        View tile = tile(picture(key), label(key), null, null, null);
        if (key == null || WallpaperRotation.CHOICE_NONE.equals(key)) {
            TextView text = new TextView(this);
            text.setText(label(key));
            text.setTextColor(0xFFFFFFFF);
            text.setTextSize(15);
            text.setGravity(android.view.Gravity.CENTER);
            text.setShadowLayer(dp(4), 0, 0, 0xFF000000);
            ((ViewGroup) tile).addView(text, fill());
        }
        tile.setOnFocusChangeListener((v, focused) -> wallpaperName.setText(label(focused ? key : savedWallpaper())));
        tile.setOnClickListener(v -> {
            SharedPreferences.Editor editor = choices.edit();
            if (key == null) editor.remove(LockChoice.WALLPAPER_KEY);
            else editor.putString(LockChoice.WALLPAPER_KEY, key);
            // The drifting clock keeps to its own background: picking a picture asks for a clock that goes on one.
            if (LockFace.DRIFT.equals(LockChoice.load(this).style)) editor.putString(LockChoice.STYLE_KEY, LockFace.BIG);
            editor.apply();
            refresh();
        });
        wallpaperTiles.add(tile);
        wallpaperKeys.add(key);
        add(strip, tile);
    }

    /** A picture with, for a preset, its clock drawn on it. */
    private View tile(File picture, String name, LockView clock, String style, String color) {
        FrameLayout tile = new FrameLayout(this);
        tile.setBackgroundResource(R.drawable.settings_thumb_bg);
        tile.setForeground(getDrawable(R.drawable.settings_thumb_ring));
        tile.setClipToOutline(true);
        tile.setFocusable(true);
        tile.setContentDescription(name);
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        tile.addView(image, fill());
        if (clock != null) {
            image.setColorFilter(dim());
            tile.addView(clock, fill());
        }
        if (picture != null) {
            decoder.execute(() -> {
                Bitmap small = thumbnails.get(picture);
                if (small == null) small = LauncherSettingsActivity.thumbnail(picture, dp(THUMB_W_DP));
                if (small == null) return;
                thumbnails.put(picture, small);
                Bitmap shown = small;
                int[] sample = clock == null ? null : LockView.sample(small, config.wallpaperDim);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    image.setImageBitmap(shown);
                    if (clock != null) clock.show(style, color, sample);
                });
            });
        }
        return tile;
    }

    private void add(LinearLayout strip, View tile) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(THUMB_W_DP), dp(THUMB_H_DP));
        size.setMarginEnd(dp(10));
        strip.addView(tile, size);
    }

    /** The picture a wallpaper choice shows: for null, the one Home has up; null on black. */
    private File picture(String key) {
        if (WallpaperRotation.CHOICE_NONE.equals(key)) return null;
        File chosen = LockScene.picture(this, key);
        if (chosen != null || config.wallpapers.isEmpty()) return chosen;
        File home = WallpaperRotation.find(config.wallpapers,
                getSharedPreferences("wallpaper_rotation", MODE_PRIVATE).getString("image", ""));
        return home != null ? home : config.wallpapers.get(0);
    }

    private String label(String key) {
        if (key == null) return getString(R.string.lock_wallpaper_home);
        return WallpaperRotation.CHOICE_NONE.equals(key) ? getString(R.string.lock_wallpaper_black) : WallpaperNames.label(key);
    }

    /** The saved choice, or null (Home's) when its picture is gone, as LockScene does. */
    private String savedWallpaper() {
        String key = LockChoice.load(this).wallpaper;
        return wallpaperKeys.contains(key) ? key : null;
    }

    /** The preset that is exactly what is saved, or -1. */
    private int currentPreset() {
        LockChoice choice = LockChoice.load(this);
        for (int i = 0; i < presets.size(); i++) {
            LockPreset preset = presets.get(i);
            if (preset.wallpaper.equals(choice.wallpaper) && preset.style.equals(choice.style)
                    && preset.color.equals(choice.color)) return i;
        }
        return -1;
    }

    private void namePreset(LockPreset focused) {
        int current = currentPreset();
        LockPreset preset = focused != null ? focused : current < 0 ? null : presets.get(current);
        presetName.setText(preset == null ? "" : WallpaperNames.label(preset.wallpaper));
    }

    private void refresh() {
        LockChoice choice = LockChoice.load(this);
        boolean drift = LockFace.DRIFT.equals(choice.style);
        for (int i = 0; i < STYLE_IDS.length; i++)
            findViewById(STYLE_IDS[i]).setSelected(LockFace.STYLES[i].equals(choice.style));
        for (int i = 0; i < COLOR_IDS.length; i++) {
            View color = findViewById(COLOR_IDS[i]);
            color.setSelected(!drift && LockFace.COLORS[i].equals(choice.color));
            color.setAlpha(drift ? 0.5f : 1f);
            color.setEnabled(!drift);
        }
        int minutes = choices.getInt(LockChoice.MINUTES_KEY, config.homeIdleClockMinutes);
        for (int i = 0; i < MINUTE_IDS.length; i++) findViewById(MINUTE_IDS[i]).setSelected(MINUTES[i] == minutes);
        int preset = currentPreset();
        for (int i = 0; i < presetTiles.size(); i++) presetTiles.get(i).setSelected(i == preset);
        int wallpaper = wallpaperKeys.indexOf(savedWallpaper());
        for (int i = 0; i < wallpaperTiles.size(); i++) wallpaperTiles.get(i).setSelected(!drift && i == wallpaper);
        if (!presetTiles.contains(getCurrentFocus())) namePreset(null);
        if (!wallpaperTiles.contains(getCurrentFocus())) wallpaperName.setText(label(savedWallpaper()));
        showPreview(choice, drift);
    }

    /** The drifting clock is previewed as a corner clock on black: "Try it now" shows it move. */
    private void showPreview(LockChoice choice, boolean drift) {
        String style = drift ? LockFace.CORNER : choice.style, color = drift ? LockFace.WHITE_CLOCK : choice.color;
        File file = drift ? null : picture(savedWallpaper());
        previewFile = file;
        previewPicture.setBackgroundColor(file == null ? 0xFF000000 : 0);   // black, not the frame's grey
        if (file == null) {
            previewPicture.setImageDrawable(null);
            previewClock.show(style, color, LockView.sample(null, 0));
            return;
        }
        decoder.execute(() -> {
            Bitmap picture = LauncherSettingsActivity.thumbnail(file, dp(PREVIEW_W_DP));
            int[] sample = LockView.sample(picture, config.wallpaperDim);
            runOnUiThread(() -> {
                if (isDestroyed() || !file.equals(previewFile)) return;
                previewPicture.setImageBitmap(picture);
                previewClock.show(style, color, sample);
            });
        });
    }

    /** Left and Right stay within a strip, or within the card: past an end Android would jump to another row. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        View focused = getCurrentFocus();
        if (event.getAction() == KeyEvent.ACTION_DOWN && focused != null
                && (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            View next = focused.focusSearch(key == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : View.FOCUS_RIGHT);
            if (next != null && next.getParent() != focused.getParent()) return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onDestroy() {
        decoder.shutdownNow();
        super.onDestroy();
    }

    private int dim() {
        return (config.wallpaperDim * 255 / 100) << 24;
    }

    private static FrameLayout.LayoutParams fill() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
