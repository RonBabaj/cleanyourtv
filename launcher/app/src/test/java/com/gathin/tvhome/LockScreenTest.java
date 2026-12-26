package com.gathin.tvhome;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class LockScreenTest {
    private static final float[] ALL = {0f, 0f, 1f, 1f};

    private static int[] plain(int color) {
        int[] pixels = new int[48 * 27];
        Arrays.fill(pixels, color);
        return pixels;
    }

    @Test public void everyStyleShowsTheWholeTimeAndDateOnScreen() {
        for (String style : LockFace.STYLES) {
            StringBuilder text = new StringBuilder();
            for (LockFace.Item item : LockFace.items(style, "16:15", "", "Saturday 26 December")) {
                text.append(item.text).append(' ');
                assertTrue(item.x >= 0 && item.x <= 1920 && item.y - item.size * 0.75f >= 40 && item.y <= 1040);
            }
            assertTrue(style, text.indexOf("16") >= 0 && text.indexOf("15") > text.indexOf("16") && text.indexOf("Saturday") >= 0);
            float[] area = LockFace.area(style);
            assertTrue(area[0] < area[2] && area[1] < area[3]);
        }
    }

    @Test public void theStackedHourHasTwoDigits() {
        List<LockFace.Item> items = LockFace.items(LockFace.STACKED, "4:05", "PM", "Sunday");
        assertEquals("04", items.get(0).text);
        assertEquals("05", items.get(1).text);
    }

    @Test public void theStackedMinutesStandOutAboveTheRocks() {
        LockFace.Item minutes = LockFace.items(LockFace.STACKED, "4:05", "PM", "Sunday").get(1);
        assertTrue(minutes.alpha >= 0.9f && minutes.y <= 600);
    }

    @Test public void onlyKnownStylesAreAccepted() {
        assertTrue(LockFace.known("corner"));
        assertFalse(LockFace.known("round"));
        assertFalse(LockFace.known(null));
    }

    @Test public void theClockCanBeReadOnAnyPlainColour() {
        for (int r = 0; r < 256; r += 51) {
            for (int g = 0; g < 256; g += 51) {
                for (int b = 0; b < 256; b += 51) {
                    int back = 0xFF000000 | r << 16 | g << 8 | b;
                    for (int fixed : new int[]{0, 0xFFFFFFFF, LockFace.ORANGE}) {
                        LockTint.Pick pick = LockTint.pick(plain(back), 48, 27, ALL, fixed);
                        assertEquals(0xFF, pick.color >>> 24);
                        double behind = LockTint.shaded(LockTint.luminance(back), pick.shade);
                        assertTrue(Integer.toHexString(back) + " " + Integer.toHexString(pick.color),
                                LockTint.contrast(LockTint.luminance(pick.color), behind) >= LockTint.CONTRAST);
                    }
                }
            }
        }
    }

    @Test public void theColourComesFromThePicture() {
        int warm = LockTint.pick(plain(0xFF5A2408), 48, 27, ALL, 0).color;
        int cold = LockTint.pick(plain(0xFF082A5A), 48, 27, ALL, 0).color;
        assertTrue((warm >> 16 & 255) > (warm & 255));
        assertTrue((cold & 255) > (cold >> 16 & 255));
    }

    @Test public void everyPresetIsAStyleOverAPicture() {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (LockPreset preset : LockPreset.ALL) {
            assertTrue(preset.wallpaper, LockFace.known(preset.style) && !LockFace.DRIFT.equals(preset.style));
            assertTrue(preset.wallpaper, preset.wallpaper.endsWith(".jpg") && seen.add(preset.wallpaper));
            assertTrue(Arrays.asList(LockFace.COLORS).contains(preset.color));
        }
    }

    @Test public void itMovesALittleEveryMinute() {
        for (int minute = 1; minute < 2000; minute++) {
            float[] a = LockFace.nudge(minute - 1), b = LockFace.nudge(minute);
            assertTrue(Math.hypot(b[0], b[1]) <= 12.1);
            assertTrue(Math.hypot(a[0] - b[0], a[1] - b[1]) > 3);
        }
    }
}
