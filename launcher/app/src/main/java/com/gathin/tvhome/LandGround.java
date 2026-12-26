package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The ground under the rocks of {@link LandMorph}: layers of painted land from the horizon to the viewer, each with an
 * outline of its own. For every app the land takes another form (long swells, sharp dunes, shelves, a hill, a valley,
 * ripples) and the far ridge with it (mesas, buttes, a wall, steps, or peaks), rising and sinking from one to the next.
 *
 * A layer is a row of ten numbers like a rock's, with a last number of {@link #DUNES} or more: {@code 0, y, rise, face,
 * light, style, stripTop, stripW, stripH, kind}, as fractions of the screen's width. {@code rise} is how high the
 * outline can go above y, {@code face} how far down the layer reaches, {@code light} the side the light comes from.
 */
final class LandGround {
    static final int DUNES = 10, RIDGE = 11, STILL = 12;
    static final int COLUMNS = 96, ROWS = 5;
    static final int VERTICES = (COLUMNS + 1) * (ROWS + 1);
    static final int LONG = 0, SHARP = 1, SHELVES = 2, HILL = 3, VALLEY = 4, RIPPLES = 5, FORMS = 6;
    /** The layers reach this far past both sides of the screen. */
    private static final float OVER = 0.01f;
    private static final int POINTS = COLUMNS + 1;

    private final float[][] layers;
    private final LandSpring[] outline;
    private final Map<String, Integer> chosen = new HashMap<>();
    private final List<Integer> order = new ArrayList<>();
    private int form;
    private long seed;

    LandGround(float[][] layers) {
        this.layers = layers;
        outline = new LandSpring[layers.length];
        for (int i = 0; i < layers.length; i++) outline[i] = new LandSpring(POINTS);
    }

    static boolean isLayer(float[] row) {
        return row.length > 9 && row[9] >= DUNES && row[9] <= STILL;
    }

    int form() {
        return form;
    }

    /** Heads for this app's land; never the form of any of the three apps before it. */
    void aim(String app) {
        long own = 7046029254386353131L;
        for (int i = 0; i < app.length(); i++) own = 31 * own + app.charAt(i);
        seed = own;
        Integer known = chosen.get(app);
        if (known == null) {
            boolean[] used = new boolean[FORMS];
            for (int back = 1; back <= 3 && back <= order.size(); back++) used[order.get(order.size() - back)] = true;
            int pick = (int) (next() * FORMS);
            while (used[pick]) pick = (pick + 1) % FORMS;
            known = pick;
            chosen.put(app, known);
            order.add(known);
        }
        form = known;
        seed = ~own;
        for (int i = 0; i < layers.length; i++) {
            int kind = (int) layers[i][9];
            if (kind == DUNES) dunes(outline[i].goal);
            else if (kind == RIDGE) ridge(outline[i].goal, layers[i][5] > 0f);
        }
    }

    void snap() {
        for (LandSpring line : outline) line.snap();
    }

    boolean advance(float seconds) {
        boolean moving = false;
        for (int i = 0; i < layers.length; i++) {
            if (!moves(i)) continue;
            float still = 0.4f / 1920f / Math.max(0.005f, layers[i][2]);
            for (int from = 0; from < POINTS; from += 8) {   // the change rolls across the land, each layer its own way
                float x = from / (float) COLUMNS;
                float pace = 0.86f + 0.22f * (i % 2 == 0 ? x : 1f - x);
                moving |= outline[i].advance(from, Math.min(POINTS, from + 8), pace, seconds, still);
            }
        }
        return moving;
    }

    /** Below this the dunes always cover the picture behind them, as a share of the width. */
    float horizon() {
        for (float[] q : layers) {
            if ((int) q[9] == DUNES) return q[1] + 0.5f * q[2];
        }
        return Float.MAX_VALUE;
    }

    /** Whether a layer changes shape; the others are drawn as they are, into {@link #bounds}. */
    boolean moves(int layer) {
        return (int) layers[layer][9] != STILL;
    }

    void bounds(int layer, float width, float[] out) {
        out[0] = 0f;
        out[1] = layers[layer][1] * width;
        out[2] = width;
        out[3] = (layers[layer][1] + layers[layer][3]) * width;
    }

    /** How far the ground of a layer has come up at {@code x} (down is positive, like y). */
    float lift(int layer, float x) {
        if (layer < 0 || !moves(layer)) return 0f;
        float at = Math.max(0f, Math.min(COLUMNS - 0.001f, (x + OVER) / (1f + 2f * OVER) * COLUMNS));
        int k = (int) at;
        float[] h = outline[layer].here;
        return -(h[k] + (h[k + 1] - h[k]) * (at - k)) * layers[layer][2];
    }

    /** The mesh of one layer's strip, with a colour per point that shades the slopes facing away from the light. */
    void mesh(int layer, float width, float[] out, int[] colors) {
        float[] q = layers[layer], h = outline[layer].here;
        boolean ridge = (int) q[9] == RIDGE;
        float across = (1f + 2f * OVER) / COLUMNS;
        for (int row = 0, n = 0; row <= ROWS; row++) {
            float v = row / (float) ROWS;
            for (int k = 0; k < POINTS; k++) {
                float slope = (h[Math.max(0, k - 1)] - h[Math.min(COLUMNS, k + 1)]) * q[2] / (2f * across);
                float facing = Math.max(-1f, Math.min(1f, slope * q[4] * (ridge ? 0.5f : 2.4f)));
                float bottom = q[1] + q[3], crest = Math.min(bottom, q[1] - h[k] * q[2]), y;
                if (ridge) {
                    y = crest + (bottom - crest) * v;
                } else {
                    // The lit side of a dune is long and the far side short, as they are painted.
                    float soft = v * (0.72f + 0.28f * v) * (1f + 0.3f * facing * (1f - v));
                    y = crest + (bottom - crest) * soft;
                }
                out[n * 2] = (k * across - OVER) * width;
                out[n * 2 + 1] = y * width;
                float dark = facing < 0f ? -facing * (ridge ? 0.3f : 0.42f * (1f - v) * (1f - v)) : 0f;
                int c = Math.round(255f * (1f - dark));
                colors[n++] = 0xFF000000 | c << 16 | c << 8 | c;
            }
        }
    }

    private void dunes(float[] out) {
        float p = next(), f = next(), c = next(), side = next() < 0.5f ? 0f : 1f, size = next(0.85f, 1.05f);
        for (int k = 0; k < POINTS; k++) {
            float x = k / (float) COLUMNS, h;
            switch (form) {
                case SHARP: {   // wind-blown: a long climb and a short fall
                    float u = x * (1.7f + 0.9f * f) + p;
                    u -= (float) Math.floor(u);
                    if (side > 0f) u = 1f - u;
                    h = u < 0.74f ? (float) Math.pow(u / 0.74f, 1.5) : 1f - smooth((u - 0.74f) / 0.26f);
                    h = h * 1.2f - 0.25f;
                    break;
                }
                case SHELVES: {   // flat steps going down to one side
                    float u = (side > 0f ? 1f - x : x) * 3f + 0.35f * p, floor = (float) Math.floor(u);
                    h = (floor + smooth((u - floor - 0.72f) / 0.28f)) / 3f * 1.35f - 0.3f;
                    break;
                }
                case HILL: {
                    float d = (x - 0.2f - 0.6f * c) / (0.13f + 0.07f * f);
                    h = 1.3f * (float) Math.exp(-d * d) - 0.25f;
                    break;
                }
                case VALLEY: {
                    float d = Math.abs(x - 0.4f - 0.2f * c) * 2f;
                    h = 1.45f * (float) Math.pow(Math.min(1f, d), 1.7) - 0.4f;
                    break;
                }
                case RIPPLES:
                    h = 0.18f + 0.42f * (float) Math.sin(x * Math.PI * 2 * (3.6 + 1.6 * f) + p * 6.28)
                            * (0.6f + 0.4f * (float) Math.sin(x * 5 + c * 6));
                    break;
                default:
                    h = 0.15f + 0.52f * (float) Math.sin(x * Math.PI * 2 * (0.7 + 0.4 * f) + p * 6.28);
            }
            out[k] = h * size;
        }
    }

    private void ridge(float[] out, boolean mountain) {
        java.util.Arrays.fill(out, -0.12f);
        if (mountain) {
            int peaks = form == LONG || form == HILL ? 1 : form == VALLEY || form == SHARP ? 2 : 4;
            for (int i = 0; i < peaks; i++) {
                float tall = (peaks == 1 ? 1f : peaks == 2 ? 0.86f - 0.24f * i : 0.62f) * next(0.88f, 1f);
                float at = peaks == 1 ? next(0.45f, 0.75f) : (i + 0.5f + next(-0.2f, 0.2f)) / peaks * 0.9f + 0.05f;
                float wide = (form == HILL ? 0.3f : 0.2f) * next(0.85f, 1.1f) * (0.5f + 0.5f * tall);
                for (int k = 0; k < POINTS; k++) {
                    float d = Math.abs(k / (float) COLUMNS - at) / wide;
                    float jag = 0.045f * (float) (Math.sin(k * 1.1 + i * 2) + Math.sin(k * 0.47 + i));
                    if (d < 1f) out[k] = Math.max(out[k], tall * (float) Math.pow(1f - d, 1.25) + jag * (1f - d) * d * 3f);
                }
            }
            return;
        }
        int blocks = form == HILL ? 1 : form == VALLEY ? 2 : form == RIPPLES ? 7 : form == SHARP ? 5 : 3;
        for (int i = 0; i < blocks; i++) {
            float at = (i + 0.5f + next(-0.22f, 0.22f)) / blocks, tall = next(0.5f, 1f), wide = next(0.26f, 0.42f) / blocks;
            if (form == HILL) wide = 0.3f;
            if (form == VALLEY) {   // two walls with a wide gap
                at = i;
                wide = next(0.3f, 0.38f);
                tall = next(0.8f, 1f);
            }
            if (form == RIPPLES || form == SHARP) {   // buttes: narrow and tall
                wide *= form == SHARP ? 0.6f : 0.75f;
                tall = next(0.45f, 1f);
            }
            for (int k = 0; k < POINTS; k++) {
                float x = k / (float) COLUMNS, d = Math.abs(x - at);
                float top = tall * (1f + 0.05f * (float) Math.sin(k * 0.8 + i * 3));
                float h = top * smooth((wide - d) / 0.022f);
                if (form == SHELVES || form == HILL) h = 0.55f * h + 0.45f * top * smooth((wide * 0.55f - d) / 0.022f);
                out[k] = Math.max(out[k], h * 1.1f - 0.1f);
            }
        }
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    private float next() {
        seed += 0x9E3779B97F4A7C15L;
        long z = seed;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z ^= z >>> 31;
        return (z >>> 40) / (float) (1 << 24);
    }

    private float next(float low, float high) {
        return low + (high - low) * next();
    }
}
