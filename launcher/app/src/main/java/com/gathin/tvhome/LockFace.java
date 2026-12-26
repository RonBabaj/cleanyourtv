package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.List;

/** Where the lock screen's clock and date go in each style, on a screen 1920 units wide and 1080 high. */
final class LockFace {
    static final String BIG = "big", CORNER = "corner", STACKED = "stacked", LINE = "line", DRIFT = "drift";
    /** In the order the settings list them. DRIFT is the old clock that wanders over a dark screen (ClockScene). */
    static final String[] STYLES = {BIG, CORNER, STACKED, LINE, DRIFT};
    /** The clock's colours: taken from the picture (LockTint), white, or the anime's orange. */
    static final String MATCHED = "matched", WHITE_CLOCK = "white", ORANGE_CLOCK = "orange";
    static final String[] COLORS = {MATCHED, WHITE_CLOCK, ORANGE_CLOCK};
    static final int ORANGE = 0xFFFFB155;
    static final int LIGHT = 0, REGULAR = 1, MEDIUM = 2;
    static final int LEFT = -1, CENTER = 0;

    /** One piece of text: its baseline's start (or middle), size, weight and letter spacing (in ems). */
    static final class Item {
        final String text;
        final float x, y, size, alpha, spacing;
        final int weight, align;

        Item(String text, float x, float y, float size, int weight, int align, float alpha, float spacing) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.size = size;
            this.weight = weight;
            this.align = align;
            this.alpha = alpha;
            this.spacing = spacing;
        }
    }

    private LockFace() {}

    static boolean known(String style) {
        for (String s : STYLES) if (s.equals(style)) return true;
        return false;
    }

    /** The colour's fixed value for LockTint.pick, or 0 to take one from the picture. */
    static int fixed(String color) {
        return WHITE_CLOCK.equals(color) ? 0xFFFFFFFF : ORANGE_CLOCK.equals(color) ? ORANGE : 0;
    }

    /** {@code time} is "4:15" or "16:15"; {@code half} is AM or PM, empty on a 24-hour clock. */
    static List<Item> items(String style, String time, String half, String date) {
        List<Item> out = new ArrayList<>();
        switch (style) {
            case CORNER:
                out.add(new Item(time, 110, 900, 230, LIGHT, LEFT, 1f, -0.03f));
                out.add(new Item(half.isEmpty() ? date : date + "   " + half, 122, 976, 42, REGULAR, LEFT, 0.85f, 0.02f));
                break;
            case STACKED: {   // high enough that rocks on the horizon stay mostly under it
                int colon = time.indexOf(':');
                String hour = colon < 0 ? time : time.substring(0, colon), minute = colon < 0 ? "" : time.substring(colon + 1);
                out.add(new Item(hour.length() < 2 ? "0" + hour : hour, 1560, 340, 300, MEDIUM, CENTER, 1f, -0.02f));
                out.add(new Item(minute, 1560, 585, 300, MEDIUM, CENTER, 0.92f, -0.02f));
                out.add(new Item(date, 1560, 660, 36, REGULAR, CENTER, 0.9f, 0.04f));
                break;
            }
            case LINE:
                out.add(new Item(time + (half.isEmpty() ? "" : " " + half) + "    " + date, 960, 985, 54, REGULAR, CENTER, 1f, 0.05f));
                break;
            default:   // BIG
                out.add(new Item(date, 960, 152, 44, MEDIUM, CENTER, 0.92f, 0.02f));
                out.add(new Item(time, 960, 402, 280, MEDIUM, CENTER, 1f, -0.02f));
        }
        return out;
    }

    /** The part of the screen the clock covers, for choosing a colour that can be read there: left, top, right, bottom. */
    static float[] area(String style) {
        switch (style) {
            case CORNER: return new float[]{0.05f, 0.66f, 0.42f, 0.92f};
            case STACKED: return new float[]{0.70f, 0.10f, 0.93f, 0.63f};
            case LINE: return new float[]{0.28f, 0.86f, 0.72f, 0.93f};
            default: return new float[]{0.32f, 0.09f, 0.68f, 0.39f};
        }
    }

    /** A step of a few pixels to another place every minute, so that nothing stays on the same spot for hours. */
    static float[] nudge(long minute) {
        double turn = minute * 2.399963;   // the golden angle: consecutive places are far apart
        double far = 5 + 7 * ((minute * 7 % 11) / 10.0);
        return new float[]{(float) (Math.cos(turn) * far), (float) (Math.sin(turn) * far)};
    }
}
