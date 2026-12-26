package com.gathin.tvhome;

/** The ready-made lock screens: a clock style and colour chosen for one of the bundled wallpapers. */
final class LockPreset {
    final String wallpaper, style, color;

    private LockPreset(String wallpaper, String style, String color) {
        this.wallpaper = wallpaper;
        this.style = style;
        this.color = color;
    }

    /** One whose picture is not on the TV is left out of the settings. */
    static final LockPreset[] ALL = {
            new LockPreset("16-through-the-arch.jpg", LockFace.BIG, LockFace.MATCHED),
            new LockPreset("17-crooked-spires.jpg", LockFace.CORNER, LockFace.MATCHED),
            new LockPreset("18-valley-of-ribs.jpg", LockFace.BIG, LockFace.WHITE_CLOCK),
            new LockPreset("19-frozen-horns.jpg", LockFace.LINE, LockFace.WHITE_CLOCK),
            new LockPreset("20-white-noon.jpg", LockFace.CORNER, LockFace.MATCHED),
            new LockPreset("21-inked-gate.jpg", LockFace.STACKED, LockFace.WHITE_CLOCK),
            new LockPreset("01-dusk-peaks.jpg", LockFace.BIG, LockFace.MATCHED),
            new LockPreset("04-aurora.jpg", LockFace.LINE, LockFace.MATCHED),
            new LockPreset("03-moon-lake.jpg", LockFace.CORNER, LockFace.MATCHED),
            new LockPreset("05-dunes.jpg", LockFace.STACKED, LockFace.ORANGE_CLOCK),
    };
}
