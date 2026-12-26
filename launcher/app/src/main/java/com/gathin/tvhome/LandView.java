package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.List;

/** The wallpaper. A picture with land of its own (wallpaper_land) rebuilds its rocks and its ground for every focused app. */
final class LandView extends ImageView {
    /** The longest step the land takes in one frame: a late frame slows it down instead of making it jump. */
    private static final long STEP_MS = 34;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] mesh = new float[LandMorph.FLOATS];
    private final float[] foot = new float[3];
    private Bitmap picture;
    private LandMorph land;
    private LandGround ground;
    /** Stars that change with the land; null in most skies. */
    private LandStars stars;
    /** What to paint, from far to near: the strip of each row, and which rock or (as -1 - n) layer of ground it is. */
    private Bitmap[] strips;
    private int[] parts;
    private static final int SKY = Integer.MIN_VALUE, LIGHT = SKY + 1;
    /** The light the stars' word is projected with. */
    private float[] beam;
    private final float[] spot = new float[3];
    private final Paint light = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint letters = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint shade = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final float[] slab = new float[LandGround.VERTICES * 2];
    private final int[] shades = new int[LandGround.VERTICES];
    private final RectF still = new RectF();
    private final Rect part = new Rect();
    private final float[] box = new float[4];
    /** The strip of the layer in {@link #slab}. */
    private Bitmap strip;
    private String app;
    /** The land is on the move since the frame drawn at this time. */
    private boolean moving;
    private long last;

    LandView(Context context) {
        super(context);
        shadow.setShader(new RadialGradient(0f, 0f, 1f, 0x66000814, 0x00000814, Shader.TileMode.CLAMP));
        shade.setColorFilter(new PorterDuffColorFilter(0xFF000814, PorterDuff.Mode.SRC_IN));
        glow.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));   // light on the sky, not paint over it
        light.setShader(new RadialGradient(0f, 0f, 1f, new int[]{0xFFF5FFFA, 0xF0F0FFFA, 0x70D8FAF5, 0x20C8F5F5, 0x00C8F5F5},
                new float[]{0f, 0.17f, 0.25f, 0.55f, 1f}, Shader.TileMode.CLAMP));
    }

    /** Shows a picture: a finished one ({@code rows} null), or a bare one with layers of ground and rocks to put on it. */
    void show(Bitmap bitmap, float[][] rows, Bitmap[] strips) {
        clear();
        picture = bitmap;
        if (rows != null && strips != null) {
            List<float[]> rocks = new ArrayList<>(), layers = new ArrayList<>();
            parts = new int[rows.length];
            for (int i = 0; i < rows.length; i++) {
                if (LandStars.isBeam(rows[i])) {
                    beam = rows[i];
                    parts[i] = LIGHT;
                    continue;
                }
                if (LandStars.isStars(rows[i])) {
                    stars = new LandStars(rows[i]);
                    parts[i] = SKY;
                    continue;
                }
                List<float[]> kind = LandGround.isLayer(rows[i]) ? layers : rocks;
                parts[i] = kind == layers ? -1 - layers.size() : rocks.size();
                kind.add(rows[i]);
            }
            this.strips = strips;
            land = new LandMorph(rocks.toArray(new float[0][]));
            ground = new LandGround(layers.toArray(new float[0][]));
            aim(app == null ? "" : app);
            snap();
        }
        setImageBitmap(bitmap);
        invalidate();
    }

    void clear() {
        moving = false;
        picture = null;
        land = null;
        ground = null;
        stars = null;
        beam = null;
        strips = null;
        parts = null;
        setImageDrawable(null);
    }

    private void aim(String key) {
        land.aim(key);
        ground.aim(key);
    }

    private void snap() {
        land.snap();
        ground.snap();
        if (stars != null) stars.snap();
    }

    /** The land turns into this app's; nothing happens for the app it already shows. */
    void shape(String key, boolean animated) {
        if (key == null || key.equals(app)) return;
        app = key;
        if (land == null) return;
        aim(key);
        if (stars != null) stars.turn();
        if (!animated || getWidth() == 0) {
            settle();
            return;
        }
        if (!moving) last = 0;
        moving = true;
        postInvalidateOnAnimation();
    }

    /** At once in the last formation asked for, e.g. when Home is left, so nothing moves behind an app. */
    void settle() {
        moving = false;
        if (land == null) return;
        snap();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (land == null || picture == null || picture.isRecycled()) {
            super.onDraw(canvas);
            return;
        }
        // The ground covers the rest of the picture: painting it twice costs time the land needs.
        canvas.save();
        canvas.clipRect(0f, 0f, getWidth(), Math.min(getHeight(), ground.horizon() * getWidth()));
        super.onDraw(canvas);
        canvas.restore();
        if (moving) {
            long time = AnimationUtils.currentAnimationTimeMillis();
            long passed = last == 0 ? 16 : Math.min(STEP_MS, time - last);
            last = time;
            if (passed > 0) {
                float seconds = passed / 1000f;
                moving = land.advance(seconds) | ground.advance(seconds) | (stars != null && stars.advance(seconds));
            }
            if (moving) postInvalidateOnAnimation();
        }
        float width = getWidth();
        int layer = -1;
        Bitmap word = null;
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == LIGHT) {
                if (stars != null) project(canvas, strips[i], width);
            } else if (parts[i] == SKY) {
                sky(canvas, width);
                word = strips[i];
            } else if (parts[i] < 0) {
                layer = -1 - parts[i];
                strip = strips[i];
                ground.mesh(layer, width, slab, shades);
                ground(canvas, layer);
            } else {
                rock(canvas, parts[i], strips[i], layer, width);
            }
        }
        if (word != null) letters(canvas, word, width);   // in front of the rocks, its light behind them
    }

    private void project(Canvas canvas, Bitmap rays, float width) {
        float open = stars.beam();
        if (open <= 0f) return;
        LandStars.beam(beam, open, width, box);
        still.set(box[0], box[1], box[2], box[3]);
        glow.setAlpha(Math.round(255f * Math.min(1f, open * 1.6f)));
        canvas.drawBitmap(rays, null, still, glow);
    }

    /** The word the stars light up. It is always readable: no rock ever covers it. */
    private void letters(Canvas canvas, Bitmap word, float width) {
        float lit = stars.light(), open = stars.beam();
        if (open > 0f) {
            stars.bounds(beam, open, width, box);
            still.set(box[0], box[1], box[2], box[3]);
            int half = word.getHeight() / 2;
            if (lit < 1f) {   // out of focus until the light has opened
                part.set(0, half, word.getWidth(), 2 * half);
                letters.setAlpha(Math.round(255f * open * (1f - lit)));
                canvas.drawBitmap(word, part, still, letters);
            }
            if (lit > 0f) {   // a soft shadow lifts the letters off the rocks behind them
                part.set(0, half, word.getWidth(), 2 * half);
                still.offset(0f, width * 0.004f);
                shade.setAlpha(Math.round(150f * lit));
                canvas.drawBitmap(word, part, still, shade);
                still.offset(0f, -width * 0.004f);
            }
            part.set(0, 0, word.getWidth(), half);
            letters.setAlpha(Math.round(255f * lit));
            if (lit > 0f) canvas.drawBitmap(word, part, still, letters);
        }
    }

    /** The stars on their way to the word or back. */
    private void sky(Canvas canvas, float width) {
        float lit = stars.light();
        if (lit >= 1f) return;
        for (int i = 0; i < stars.count(); i++) {
            stars.star(i, width, lit, spot);
            if (spot[2] <= 0f) continue;
            canvas.save();
            canvas.translate(spot[0], spot[1]);
            canvas.scale(spot[2], spot[2]);
            canvas.drawCircle(0f, 0f, 1f, light);
            canvas.restore();
        }
    }

    /** Paints the layer whose mesh was worked out last. */
    private void ground(Canvas canvas, int layer) {
        if (ground.moves(layer)) {
            canvas.drawBitmapMesh(strip, LandGround.COLUMNS, LandGround.ROWS, slab, 0, shades, 0, paint);
        } else {
            ground.bounds(layer, getWidth(), box);
            still.set(box[0], box[1], box[2], box[3]);
            canvas.drawBitmap(strip, null, still, paint);
        }
    }

    private void rock(Canvas canvas, int i, Bitmap stone, int layer, float width) {
        land.stand(i, ground.lift(layer, land.x(i, 0)), ground.lift(layer, land.x(i, 1)));
        for (int end = 0; end < 2; end++) {
            land.foot(i, end, width, foot);
            if (foot[2] <= 0f) continue;
            canvas.save();
            canvas.translate(foot[0] + foot[2] * 0.7f, foot[1] + foot[2] * 0.18f);
            canvas.scale(foot[2] * 2.3f, foot[2] * 0.42f);
            canvas.drawCircle(0f, 0f, 1f, shadow);
            canvas.restore();
        }
        land.mesh(i, width, mesh);
        canvas.drawBitmapMesh(stone, LandMorph.ACROSS, LandMorph.ALONG, mesh, 0, null, 0, paint);
    }
}
