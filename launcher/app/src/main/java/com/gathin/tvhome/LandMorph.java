package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rocks that become other rocks (wallpaper_land). Each one is a strip of painted stone wrapped along a path; changing
 * the path and its thickness turns an arch into a claw, a claw into a ring, and so on. Every app has its own formation,
 * kept for as long as the picture is up and unlike its neighbour's, and the land rebuilds itself on the way from one app to the next.
 *
 * What changes is the way a rock curls, not where its points are: it is kept as the direction and length of each short
 * piece from the foot up, so a ring uncurls into a horn instead of falling through itself. Every number follows its goal
 * on a soft spring that keeps its speed when the goal changes half-way.
 *
 * All lengths are fractions of the screen's width, y growing downwards. A rock is {@code x, y, height, radius, lean,
 * span}: where it stands, its size, the side it faces (-1 or 1; 0 lets the app decide) and how far its arches reach.
 */
final class LandMorph {
    static final int ALONG = 40, ACROSS = 4;
    static final int FLOATS = (ALONG + 1) * (ACROSS + 1) * 2;
    static final int CLAW = 0, HORN = 1, ARCH = 2, RING = 3, PILLAR = 4, CRAG = 5, KINDS = 6;
    /** The painted strip is this much wider than the rock's radius, to leave room for its rough outline. */
    static final float STRIP = 1.35f;

    private static final int POINTS = ALONG + 1, X = 0, Y = POINTS, LEFT = 2 * POINTS, RIGHT = 3 * POINTS;
    /** A curl: directions and lengths of the pieces, thickness on both sides, then the foot and the height. */
    private static final int TURN = 0, LONG = POINTS, FOOT_X = 4 * POINTS, FOOT_Y = FOOT_X + 1, HIGH = FOOT_X + 2, CURL = FOOT_X + 3;
    /** This many points at the far end are rounded off. */
    private static final int TIP = 7;
    /** Thickness from foot to tip for each kind, as shares of the rock's radius. */
    private static final float[][] THICKNESS = {
            {1.5f, 1.02f, 0.9f, 0.74f, 0.6f, 0.42f, 0.24f, 0.03f},
            {1.35f, 1.1f, 1f, 0.86f, 0.7f, 0.5f, 0.28f, 0.03f},
            {1.5f, 1.05f, 0.86f, 0.78f, 0.84f, 0.98f, 1.15f, 1.45f},
            {1.45f, 1f, 0.82f, 0.72f, 0.66f, 0.6f, 0.5f, 0.3f},
            {1.55f, 1.15f, 0.92f, 0.84f, 0.95f, 1.12f, 0.95f, 0.12f},
            {1.75f, 1.6f, 1.35f, 1.25f, 1.05f, 0.9f, 0.6f, 0.1f}};

    private final float[][] rocks;
    /** Per rock: the points on screen, its curl on its way to the next one, and how far the ground moved both its ends. */
    private final float[][] now, lifts;
    private final LandSpring[] curls;
    private final float[] points = new float[4 * POINTS];
    /** What every rock is for each app seen so far, and those apps' choices in the order they were first seen. */
    private final Map<String, int[]> chosen = new HashMap<>();
    private final List<int[]> order = new ArrayList<>();
    private int[] kinds;
    private long seed;

    LandMorph(float[][] rocks) {
        this.rocks = rocks;
        now = new float[rocks.length][4 * POINTS];
        lifts = new float[rocks.length][2];
        curls = new LandSpring[rocks.length];
        for (int i = 0; i < rocks.length; i++) curls[i] = new LandSpring(CURL);
        kinds = new int[rocks.length];
    }

    int count() {
        return rocks.length;
    }

    /** What this rock is for the app last aimed at. */
    int kind(int rock) {
        return kinds[rock];
    }

    /** Heads for this app's formation from whatever shape the land has now. */
    void aim(String app) {
        long own = 1125899906842597L;
        for (int i = 0; i < app.length(); i++) own = 31 * own + app.charAt(i);
        seed = own;
        kinds = chosen.get(app);
        if (kinds == null) {
            kinds = new int[rocks.length];
            for (int i = 0; i < rocks.length; i++) kinds[i] = choose(i);
            chosen.put(app, kinds);
            order.add(kinds);
        }
        seed = ~own;   // the same numbers whether or not the kinds had to be chosen first
        for (int i = 0; i < rocks.length; i++) {
            shape(rocks[i], kinds[i], points);
            curl(points, curls[i].goal);
        }
    }

    /** What a rock is for a new app: never like it was for the app before, nor the same as for the two before that. */
    private int choose(int rock) {
        float stout = rocks[rock][3] / rocks[rock][2];
        boolean[] free = new boolean[KINDS];
        for (int k = 0; k < KINDS; k++) {
            // A thick rock has no room to curl up: it would run into itself.
            free[k] = !(k == RING && stout > 0.17f) && !((k == ARCH || k == HORN) && stout > 0.24f);
        }
        for (int back = 1; back <= 3 && back <= order.size(); back++) {
            int used = order.get(order.size() - back)[rock];
            for (int k = 0; k < KINDS; k++) {
                boolean same = k == used || back == 1 && k <= HORN && used <= HORN;   // a claw and a horn look alike
                if (same && free[k] && count(free) > 1) free[k] = false;
            }
        }
        // Often the shape this place is known for (the tenth number), so it stays recognisable.
        int home = rocks[rock].length > 9 ? (int) rocks[rock][9] : -1;
        boolean known = next() < 0.36f;
        int pick = Math.min(count(free) - 1, (int) (next() * count(free)));
        if (known && home >= 0 && home < KINDS && free[home]) return home;
        for (int k = 0; k < KINDS; k++) {
            if (free[k] && pick-- == 0) return k;
        }
        return CLAW;
    }

    private static int count(boolean[] free) {
        int n = 0;
        for (boolean f : free) if (f) n++;
        return n;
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

    private void shape(float[] rock, int kind, float[] out) {
        float radius = rock[3], foot = radius * 1.3f;
        float side = rock[4] != 0f ? Math.signum(rock[4]) : rock[0] < 0.3f ? 1f : rock[0] > 0.8f ? -1f : next() < 0.5f ? -1f : 1f;
        float tall = rock[2] * (kind == CRAG ? next(0.42f, 0.62f) : kind == ARCH ? next(0.72f, 1f)
                : kind == RING ? next(0.78f, 0.98f) : kind == PILLAR ? next(0.7f, 1f) : next(0.82f, 1.12f));
        float bend = next(0.22f, 0.5f), sway = next(-0.1f, 0.1f), reach = next(0.5f, 0.72f);
        float span = rock[5] * next(0.8f, 1.05f);
        float girth = kind == RING ? 0.86f : next(0.9f, 1.12f);
        for (int p = 0; p < POINTS; p++) {
            float t = p / (float) ALONG, x, y;
            double pi = Math.PI;
            switch (kind) {
                case HORN:
                    x = (float) (-0.30 * Math.sin(t * pi * 0.95) + reach * Math.pow(t, 2.6)) * tall;
                    y = (float) Math.pow(Math.sin(t * pi / 2), 0.92) * tall;
                    break;
                case ARCH:
                    x = (float) (0.5 - 0.5 * Math.cos(t * pi) * (1 + 0.12 * Math.sin(t * pi))) * span;
                    y = (float) Math.pow(Math.sin(t * pi), 0.8) * tall;
                    break;
                case RING:
                    double turn = 0.75 + t * pi * 1.5;   // leaves the ground at a slant and closes above it
                    x = (float) (Math.sin(0.75) - Math.sin(turn)) * 0.5f * tall;
                    y = (float) (Math.cos(0.75) - Math.cos(turn)) * 0.57f * tall;
                    break;
                case PILLAR:
                    x = (float) (sway * Math.sin(t * pi * 2) + sway * 0.8 * t) * tall;
                    y = t * tall;
                    break;
                case CRAG:
                    x = (float) (sway * t + 0.05 * Math.sin(t * 9)) * tall;
                    y = t * tall;
                    break;
                default:
                    x = (float) (bend * Math.pow(t, 2.1) - bend * 0.16 * Math.sin(t * pi)) * tall;
                    y = (t - 0.1f * bend * t * t * t) * tall;
            }
            // Feet go into the ground; an arch has two.
            float sunk = (float) Math.pow(1 - t, 7) + (kind == ARCH ? (float) Math.pow(t, 7) : 0f);
            out[X + p] = rock[0] + side * x;
            out[Y + p] = rock[1] - y + foot * sunk;
            float at = t * (THICKNESS[kind].length - 1);
            int low = Math.min((int) at, THICKNESS[kind].length - 2);
            float thick = THICKNESS[kind][low] + (THICKNESS[kind][low + 1] - THICKNESS[kind][low]) * (at - low);
            out[LEFT + p] = out[RIGHT + p] = radius * girth * thick;
        }
        for (int edge = LEFT; edge <= RIGHT; edge += POINTS) {   // knuckles, different on each side
            for (int k = 0; k < 4; k++) {
                float at = next(0.08f, 0.95f) * ALONG, wide = next(1.6f, 4.5f), size = next(-0.12f, 0.3f);
                for (int p = 0; p < POINTS; p++) {
                    float d = (p - at) / wide;
                    out[edge + p] *= 1f + size * (float) Math.exp(-d * d);
                }
            }
        }
    }

    /** A shape's points as a curl. */
    private static void curl(float[] p, float[] out) {
        float before = 0f;
        for (int k = 0; k < ALONG; k++) {
            float dx = p[X + k + 1] - p[X + k], dy = p[Y + k + 1] - p[Y + k];
            float turn = (float) Math.atan2(dx, -dy);   // 0 is straight up
            while (turn - before > Math.PI) turn -= 2 * (float) Math.PI;
            while (turn - before < -Math.PI) turn += 2 * (float) Math.PI;
            out[TURN + k] = before = turn;
            out[LONG + k] = (float) Math.sqrt(dx * dx + dy * dy);
        }
        System.arraycopy(p, LEFT, out, LEFT, 2 * POINTS);
        out[FOOT_X] = p[X];
        out[FOOT_Y] = p[Y];
        out[HIGH] = height(p, p[Y]);
    }

    /**
     * How tall a path stands above its foot. A soft maximum: with a plain one, the size of the whole rock would jerk
     * whenever another point of it became the highest.
     */
    private static float height(float[] p, float foot) {
        float sum = 0f;
        for (int k = 1; k <= ALONG; k++) {
            float up = Math.max(0f, foot - p[Y + k]), two = up * up;
            sum += two * two;
        }
        return (float) Math.sqrt(Math.sqrt(sum));
    }

    /** Lays a rock's curl out from its foot. */
    private void unroll(int rock) {
        float[] c = curls[rock].here, p = now[rock];
        float x = 0f, y = 0f;
        for (int k = 0; k <= ALONG; k++) {
            p[X + k] = x;
            p[Y + k] = y;
            x += c[LONG + k] * (float) Math.sin(c[TURN + k]);
            y -= c[LONG + k] * (float) Math.cos(c[TURN + k]);
        }
        // Opened out, a ring is a very tall tower: hold it to the height it is heading for.
        float tall = height(p, 0f), scale = tall <= 0f ? 1f : c[HIGH] / tall;
        for (int k = 0; k <= ALONG; k++) {
            p[X + k] = c[FOOT_X] + p[X + k] * scale;
            p[Y + k] = c[FOOT_Y] + p[Y + k] * scale;
        }
        System.arraycopy(c, LEFT, p, LEFT, 2 * POINTS);
        // The far leg of an arch is cut flat: round it off while it leaves the sand, done by the time the sand lets go (landed).
        float up = rocks[rock][1] - p[Y + ALONG], radius = rocks[rock][3];
        float free = Math.max(0f, Math.min(1f, (up + radius) / (3f * radius)));
        free *= free * (3f - 2f * free);
        for (int k = 1; k <= TIP; k++) {
            float t = k / (float) TIP, round = 1f - free * (1f - (float) Math.sqrt(1f - 0.98f * t * t));
            p[LEFT + ALONG - TIP + k] *= round;
            p[RIGHT + ALONG - TIP + k] *= round;
        }
    }

    /** Puts every rock straight into the formation last aimed at. */
    void snap() {
        for (int i = 0; i < rocks.length; i++) {
            curls[i].snap();
            unroll(i);
        }
    }

    /** Moves the land on by {@code seconds}. False once it has come to rest. */
    boolean advance(float seconds) {
        boolean moving = false;
        for (int i = 0; i < rocks.length; i++) {
            // Each rock at a pace of its own, the big ones slowest.
            float pace = 0.9f + 0.05f * ((i * 3) % 5) - 0.35f * Math.min(1f, rocks[i][2] / 0.4f) + 0.2f;
            // Closer than this is too little to see. Directions are radians, the rest shares of the width.
            moving |= curls[i].advance(0, ALONG, pace, seconds, 0.006f);
            moving |= curls[i].advance(ALONG, CURL, pace, seconds, 0.001f);
            unroll(i);
        }
        return moving;
    }

    /** Where a rock meets the ground: x, y and radius of its foot (end 0) or of its far end (end 1). */
    void foot(int rock, int end, float width, float[] out) {
        float[] s = now[rock];
        int p = end == 0 ? 0 : ALONG;
        out[0] = s[X + p] * width;
        float radius = Math.max(s[LEFT + p], s[RIGHT + p]);
        if (end == 1) radius *= landed(rock);   // the sand closes over a far end as it comes down
        out[1] = (rocks[rock][1] + lifts[rock][0] + (end == 0 ? 0f : lifts[rock][1])) * width;
        out[2] = radius * width;
    }

    /** 1 with the far end in the ground, 0 with it in the air. */
    private float landed(int rock) {
        float[] s = now[rock];
        float radius = Math.max(s[LEFT + ALONG], s[RIGHT + ALONG]);
        float near = Math.max(0f, Math.min(1f, 1f + (s[Y + ALONG] - rocks[rock][1]) / (radius * 1.4f)));
        return near * near * (3f - 2f * near);
    }

    /** Where an end of a rock is, as a share of the width; for the ground to say how high it is there. */
    float x(int rock, int end) {
        return now[rock][X + (end == 0 ? 0 : ALONG)];
    }

    /** Stands a rock on ground that has moved this much under its foot and under its far end. */
    void stand(int rock, float foot, float far) {
        lifts[rock][0] = foot;
        lifts[rock][1] = (far - foot) * landed(rock);
    }

    /** The mesh of one rock's strip, tip first as the strip is painted, for a screen {@code width} px wide. */
    void mesh(int rock, float width, float[] out) {
        float[] s = now[rock];
        int n = 0;
        for (int row = 0; row <= ALONG; row++) {
            int p = ALONG - row, a = Math.max(0, p - 1), b = Math.min(ALONG, p + 1);
            float tx = s[X + b] - s[X + a], ty = s[Y + b] - s[Y + a];
            float length = (float) Math.sqrt(tx * tx + ty * ty);
            if (length < 1e-6f) {
                tx = 0f;
                ty = -1f;
            } else {
                tx /= length;
                ty /= length;
            }
            float left = s[LEFT + p] * STRIP, right = s[RIGHT + p] * STRIP;
            // On the inside of a bend the strip may not reach past the bend's centre, or it would fold over.
            if (p > 0 && p < ALONG) {
                float ux = s[X + p] - s[X + a], uy = s[Y + p] - s[Y + a], vx = s[X + b] - s[X + p], vy = s[Y + b] - s[Y + p];
                float turn = (float) Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy);
                float room = Math.abs(turn) < 1e-4f ? Float.MAX_VALUE : 0.9f * length / 2f / Math.abs(turn);
                if (turn > 0f) right = Math.min(right, room);
                else left = Math.min(left, room);
            }
            float lift = lifts[rock][0] + lifts[rock][1] * p / ALONG;
            int end = p <= ALONG / 2 ? 0 : ALONG;
            float girth = Math.max(s[LEFT + end], s[RIGHT + end]);
            float sand = rocks[rock][1] + lifts[rock][0] + (end == 0 ? 0f : lifts[rock][1]);
            for (int col = 0; col <= ACROSS; col++) {
                float u = 2f * col / ACROSS - 1f, off = u < 0f ? u * left : u * right;
                float px = s[X + p] - ty * off, py = s[Y + p] + tx * off + lift;
                // What is under the sand is cut off along a low heap, instead of painting the ground over it again.
                float away = Math.min(1f, Math.abs(px - s[X + end]) / (2.2f * girth));
                float heap = sand + girth * (0.36f * away * away * (3f - 2f * away) - 0.12f);
                out[n++] = px * width;
                out[n++] = Math.min(py, heap) * width;
            }
        }
    }
}
