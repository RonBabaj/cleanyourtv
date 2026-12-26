package com.gathin.tvhome;

import java.util.Arrays;

/**
 * Seven stars that swirl out into a word of light, TURBŌ, and back again: one or the other each time the land under them
 * changes. The stars go to the marks inside the letters, a code of rings and strokes, and the letters light up around them.
 *
 * A row of wallpaper_land whose last number is {@link #STARS} puts them in the sky: {@code x, y, width, -, left, top,
 * stripTop, stripW, stripH, 13}. The first three place the word, {@code left} and {@code top} its painted strip next to
 * that middle, as fractions of the screen's width; the strip is in the ground's sheet, in pixels of a 1920 wide screen, with the letters
 * in its upper half and the same letters out of focus in its lower half.
 *
 * A row with {@link #BEAM} is the light the word is projected with: {@code x, y} is where it shines from, and the rest
 * places its strip next to that point in the same way.
 */
final class LandStars {
    static final int STARS = 13, BEAM = 14;

    /** The seven stars, from left to right, around the middle and in shares of the width of the word. */
    private static final float[][] SEVEN = {
            {-0.365f, -0.098f}, {-0.236f, -0.141f}, {-0.115f, -0.085f}, {0.005f, -0.016f},
            {0.048f, 0.1f}, {0.212f, 0.108f}, {0.246f, -0.012f}};
    /** The marks in the letters, 36 6 24, 94 40 6 in binary, placed like the seven. */
    private static final float[][] MARKS = {
            {-0.4821f, -0.0774f}, {-0.4567f, -0.0774f}, {-0.4313f, -0.0774f}, {-0.4059f, -0.0774f},
            {-0.3805f, -0.0774f}, {-0.355f, -0.0774f}, {-0.2655f, -0.0847f}, {-0.2655f, -0.0642f},
            {-0.2655f, -0.0436f}, {-0.2655f, -0.0231f}, {-0.2655f, -0.0026f}, {-0.2655f, 0.0179f},
            {-0.0562f, -0.0847f}, {-0.0562f, -0.0508f}, {-0.0562f, -0.0169f}, {-0.0562f, 0.0169f},
            {-0.0562f, 0.0508f}, {-0.0562f, 0.0847f}, {0.1531f, -0.0847f}, {0.1531f, -0.0565f}, {0.1531f, -0.0282f},
            {0.1531f, 0.0f}, {0.1531f, 0.0282f}, {0.1531f, 0.0565f}, {0.1531f, 0.0847f}, {0.4467f, -0.067f},
            {0.4748f, 0.0f}, {0.4467f, 0.067f}, {0.3905f, 0.067f}, {0.3624f, 0.0f}, {0.3905f, -0.067f},
            {0.3567f, -0.1498f}, {0.3814f, -0.1498f}, {0.4062f, -0.1498f}, {0.4309f, -0.1498f}, {0.4557f, -0.1498f},
            {0.4805f, -0.1498f}};

    private final float[] row;
    /** The star of the seven each mark's star comes out of, and whether it is the one seen there. */
    private final int[] from = new int[MARKS.length];
    private final boolean[] first = new boolean[MARKS.length];
    /** Per star: 0 among the seven, 1 in the word. */
    private final LandSpring way = new LandSpring(MARKS.length);
    private boolean spelled;

    LandStars(float[] row) {
        this.row = row;
        int n = MARKS.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Float.compare(MARKS[a][0], MARKS[b][0]));
        for (int i = 0; i < n; i++) {
            from[order[i]] = i * SEVEN.length / n;
            first[order[i]] = i == 0 || from[order[i]] != from[order[i - 1]];
        }
    }

    static boolean isStars(float[] row) {
        return row.length > 9 && (int) row[9] == STARS;
    }

    static boolean isBeam(float[] row) {
        return row.length > 9 && (int) row[9] == BEAM;
    }

    int count() {
        return MARKS.length;
    }

    boolean spelled() {
        return spelled;
    }

    /** The land is about to change: the stars go the other way. */
    void turn() {
        spelled = !spelled;
        Arrays.fill(way.goal, spelled ? 1f : 0f);
    }

    void snap() {
        way.snap();
    }

    boolean advance(float seconds) {
        boolean moving = false;
        for (int i = 0; i < MARKS.length; i++) {
            moving |= way.advance(i, i + 1, 0.8f + 0.05f * (i * 5 % 7), seconds, 0.002f);
        }
        return moving;
    }

    /** How bright the letters are, 0 to 1: they light up once the stars are nearly in their places. */
    float light() {
        return smooth((arrived() - 0.7f) / 0.26f);
    }

    /** How far the projector's light has opened, 0 to 1: just ahead of the letters. */
    float beam() {
        return smooth((arrived() - 0.4f) / 0.45f);
    }

    private float arrived() {
        float sum = 0f;
        for (float p : way.here) sum += p;
        return sum / MARKS.length;
    }

    /** One star: x, y and size in pixels (0 while it is hidden behind another); it goes out as the letters light up. */
    void star(int i, float screen, float light, float[] out) {
        float p = Math.max(0f, Math.min(1f, way.here[i]));
        float[] a = SEVEN[from[i]], b = MARKS[i];
        float dx = a[0] + (b[0] - a[0]) * p, dy = a[1] + (b[1] - a[1]) * p;
        // A turn around the middle on the way, flat like a disc seen from the side.
        float s = smooth(p);
        double turn = 4.4 * s * (1 - s);
        float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn), flat = 0.4f;
        out[0] = (row[0] + (dx * cos - dy / flat * sin) * row[2]) * screen;
        out[1] = (row[1] + (dx * sin * flat + dy * cos) * row[2]) * screen;
        out[2] = (first[i] ? 1.3f - 0.3f * p : Math.min(1f, p * 1.6f)) * (1f - light) * 0.016f * screen;
    }

    /** Where the light's strip goes: it opens sideways from the point it shines from. */
    static void beam(float[] row, float open, float screen, float[] out) {
        float wide = (0.12f + 0.88f * open) * screen;
        out[0] = row[0] * screen + row[4] * wide;
        out[1] = (row[1] + row[5]) * screen;
        out[2] = out[0] + row[7] / 1920f * wide;
        out[3] = out[1] + row[8] / 1920f * screen;
    }

    /** Where the letters go on screen, in pixels: left, top, right, bottom. They grow out of the light's point with it. */
    void bounds(float[] beam, float open, float screen, float[] out) {
        float x = beam == null ? row[0] : beam[0], y = beam == null ? row[1] : beam[1];
        float size = 0.35f + 0.65f * open, left = row[0] + row[4] - x, top = row[1] + row[5] - y;
        out[0] = (x + left * size) * screen;
        out[1] = (y + top * size) * screen;
        out[2] = (x + (left + row[7] / 1920f) * size) * screen;
        out[3] = (y + (top + row[8] / 3840f) * size) * screen;
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }
}
