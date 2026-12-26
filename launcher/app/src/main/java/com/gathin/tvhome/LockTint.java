package com.gathin.tvhome;

/** A clock colour taken from the picture behind it: a pale or a dark shade of its own hue that can be read there. */
final class LockTint {
    /** The least contrast with the picture under the clock, the usual limit for large text. */
    static final float CONTRAST = 3.2f;

    private LockTint() {}

    /** The most the picture is darkened behind a pale clock; brighter than that, the clock is dark instead. */
    private static final float MOST_SHADE = 0.34f;
    /** The same for a colour that was asked for by name, which is worth a darker patch. */
    private static final float MOST_SHADE_FIXED = 0.5f;

    /** The clock's colour, and how much black (0 to 1) goes under it. */
    static final class Pick {
        final int color;
        final float shade;

        Pick(int color, float shade) {
            this.color = color;
            this.shade = shade;
        }
    }

    /**
     * @param pixels the picture, reduced to {@code w} x {@code h}, as ARGB
     * @param area   the part under the clock, as shares of the width and height (LockFace.area)
     * @param fixed  a pale colour to use whatever the picture's own, or 0 to take one from the picture
     */
    static Pick pick(int[] pixels, int w, int h, float[] area, int fixed) {
        double x = 0, y = 0, weight = 0, sum = 0;
        int n = 0;
        float[] hsv = new float[3];
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) {
                int c = pixels[row * w + col];
                hsv(c, hsv);
                double strong = hsv[1] * hsv[2];   // the picture's own colour, not its greys and blacks
                x += Math.cos(Math.toRadians(hsv[0])) * strong;
                y += Math.sin(Math.toRadians(hsv[0])) * strong;
                weight += strong;
                float u = (col + 0.5f) / w, v = (row + 0.5f) / h;
                if (u >= area[0] && u <= area[2] && v >= area[1] && v <= area[3]) {
                    sum += luminance(c);
                    n++;
                }
            }
        }
        double back = n == 0 ? 0 : sum / n;
        float hue = (float) ((Math.toDegrees(Math.atan2(y, x)) + 360) % 360);
        float colourful = weight == 0 ? 0f : (float) Math.min(1, Math.hypot(x, y) / weight);
        // As much of the hue as can be read: first pale over a darkened picture, then dark on a bright one.
        for (int step = 10; step >= 0; step--) {
            int c = fixed != 0 && step > 0 ? fixed : rgb(hue, 0.34f * step / 10f * colourful, 1f);
            float shade = shadeFor(luminance(c), back);
            if (shade <= (c == fixed ? MOST_SHADE_FIXED : MOST_SHADE)) return new Pick(c, shade);
        }
        for (int step = 10; step >= 0; step--) {
            float s = step / 10f * colourful;
            int c = rgb(hue, 0.75f * s, 0.10f + 0.22f * s);
            if (contrast(luminance(c), back) >= CONTRAST) return new Pick(c, 0f);
        }
        return new Pick(0xFF101014, 0f);
    }

    /** How much black over a background of luminance {@code back} makes {@code text} readable on it; 0 if it is already. */
    private static float shadeFor(double text, double back) {
        double most = (text + 0.05) / CONTRAST - 0.05;
        if (back <= most) return 0f;
        return most <= 0 ? 1f : (float) (1 - Math.pow(most / back, 1 / 2.2) + 0.01);
    }

    /** The luminance left of {@code back} under that much black. */
    static double shaded(double back, float shade) {
        return back * Math.pow(1 - shade, 2.2);
    }

    static double contrast(double a, double b) {
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    static double luminance(int c) {
        return 0.2126 * linear(c >> 16 & 255) + 0.7152 * linear(c >> 8 & 255) + 0.0722 * linear(c & 255);
    }

    private static double linear(int v) {
        double s = v / 255.0;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    private static void hsv(int c, float[] out) {
        float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float hue = d == 0 ? 0 : max == r ? (g - b) / d : max == g ? 2 + (b - r) / d : 4 + (r - g) / d;
        out[0] = (hue * 60 + 360) % 360;
        out[1] = max == 0 ? 0 : d / max;
        out[2] = max;
    }

    static int rgb(float hue, float s, float v) {
        float[] out = new float[3];
        for (int i = 0; i < 3; i++) {
            float k = (new float[]{5, 3, 1}[i] + hue / 60f) % 6;
            out[i] = v - v * s * Math.max(0, Math.min(1, Math.min(k, 4 - k)));
        }
        return 0xFF000000 | Math.round(out[0] * 255) << 16 | Math.round(out[1] * 255) << 8 | Math.round(out[2] * 255);
    }
}
