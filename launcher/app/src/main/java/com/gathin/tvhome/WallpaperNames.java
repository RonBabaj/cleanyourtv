package com.gathin.tvhome;

/** A wallpaper's file name as something to read on the TV: "01-dusk-peaks.jpg" is "Dusk peaks". */
final class WallpaperNames {
    private WallpaperNames() { }

    static String label(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String name = base.replaceFirst("^[0-9]+[-_ .]+", "").replaceAll("[-_]+", " ").trim();
        if (name.isEmpty()) return base;
        int first = name.offsetByCodePoints(0, 1);
        return name.substring(0, first).toUpperCase(java.util.Locale.ROOT) + name.substring(first);
    }
}
