package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class WallpaperNamesTest {
    @Test public void dropsTheOrderNumberAndExtension() {
        assertEquals("Dusk peaks", WallpaperNames.label("01-dusk-peaks.jpg"));
        assertEquals("Above the clouds", WallpaperNames.label("06_above_the_clouds.webp"));
    }

    @Test public void keepsNamesThatAreOnlyNumbersOrHaveNoExtension() {
        assertEquals("001", WallpaperNames.label("001.jpg"));
        assertEquals("Beach", WallpaperNames.label("beach"));
        assertEquals("01-", WallpaperNames.label("01-.jpg"));
    }
}
