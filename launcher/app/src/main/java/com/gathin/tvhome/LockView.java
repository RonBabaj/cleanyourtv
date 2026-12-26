package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.view.View;

import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/** Draws a LockFace over whatever is behind it, at any size: the TV's whole screen or a thumbnail in the settings. */
final class LockView extends View {
    /** Enough of the picture to find its colour and how bright it is behind the clock. */
    private static final int SAMPLE_W = 48, SAMPLE_H = 27;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface[] weights;
    private final boolean is24;
    private final String datePattern;
    private String style = LockFace.BIG;
    private List<LockFace.Item> items = Collections.emptyList();
    private LockTint.Pick tint = new LockTint.Pick(0xFFFFFFFF, 0f);
    private boolean lightText = true;

    LockView(Context context, String clockFormat) {
        super(context);
        weights = new Typeface[]{typeface(context, R.string.font_light), typeface(context, R.string.font_regular),
                typeface(context, R.string.font_medium)};
        is24 = ClockFormat.is24(context, clockFormat);
        datePattern = context.getString(R.string.date_format);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private static Typeface typeface(Context context, int font) {
        try {
            return UiFont.get(context, font);
        } catch (RuntimeException missing) {
            return Typeface.DEFAULT;
        }
    }

    /** The picture reduced for {@link #show}, darkened by {@code dim} percent as it is on screen; null for black. */
    static int[] sample(Bitmap picture, int dim) {
        int[] pixels = new int[SAMPLE_W * SAMPLE_H];
        if (picture == null) return pixels;
        Bitmap small = Bitmap.createScaledBitmap(picture, SAMPLE_W, SAMPLE_H, true);
        small.getPixels(pixels, 0, SAMPLE_W, 0, 0, SAMPLE_W, SAMPLE_H);
        if (small != picture) small.recycle();
        for (int i = 0; i < pixels.length; i++) {
            int c = pixels[i];
            pixels[i] = 0xFF000000 | (c >> 16 & 255) * (100 - dim) / 100 << 16
                    | (c >> 8 & 255) * (100 - dim) / 100 << 8 | (c & 255) * (100 - dim) / 100;
        }
        return pixels;
    }

    void show(String style, String color, int[] sample) {
        this.style = style;
        tint = LockTint.pick(sample, SAMPLE_W, SAMPLE_H, LockFace.area(style), LockFace.fixed(color));
        lightText = LockTint.luminance(tint.color) > 0.3;
        tick();
    }

    /** Puts the time as it is now. */
    void tick() {
        Calendar now = Calendar.getInstance();
        items = LockFace.items(style, DateFormat.format(is24 ? "HH:mm" : "h:mm", now).toString(),
                is24 ? "" : DateFormat.format("a", now).toString(), DateFormat.format(datePattern, now).toString());
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float unit = getWidth() / 1920f;
        if (unit <= 0) return;
        if (tint.shade > 0) shade(canvas);
        for (LockFace.Item item : items) {
            text.setTypeface(weights[item.weight]);
            text.setTextSize(item.size * unit);
            text.setLetterSpacing(item.spacing);
            text.setTextAlign(item.align == LockFace.LEFT ? Paint.Align.LEFT : Paint.Align.CENTER);
            text.setColor(tint.color);
            text.setAlpha(Math.round(255 * item.alpha));
            if (lightText) text.setShadowLayer(18 * unit, 0, 3 * unit, 0x66000000);
            else text.clearShadowLayer();
            canvas.drawText(item.text, item.x * unit, item.y * unit, text);
        }
    }

    /** A soft darkening around the clock with no edge to see; the rest of the picture keeps its brightness. */
    private void shade(Canvas canvas) {
        float[] area = LockFace.area(style);
        float w = getWidth(), h = getHeight();
        float cx = (area[0] + area[2]) / 2 * w, cy = (area[1] + area[3]) / 2 * h;
        int black = Math.round(255 * tint.shade) << 24;
        RadialGradient gradient = new RadialGradient(0, 0, 1, new int[]{black, black, black >>> 25 << 24, 0},
                new float[]{0f, 0.45f, 0.72f, 1f}, Shader.TileMode.CLAMP);
        Matrix place = new Matrix();
        place.setScale((area[2] - area[0]) * w * 1.15f, (area[3] - area[1]) * h * 1.25f);
        place.postTranslate(cx, cy);
        gradient.setLocalMatrix(place);
        shade.setShader(gradient);
        canvas.drawRect(0, 0, w, h, shade);
    }
}
