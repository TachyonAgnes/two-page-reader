// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Bound temporary high-resolution pages to eight million pixels for the whole spread. */
final class MagnifierResolution {
    private MagnifierResolution() { }
    static int[] choose(int width, int height, int pages) {
        if (width < 1 || height < 1 || pages < 1 || pages > 2) throw new IllegalArgumentException("Invalid magnifier size");
        double factor = Math.min(1.5, Math.min(1800d / width, Math.min(2700d / height,
                Math.sqrt(8_000_000d / ((double)width * height * pages)))));
        if (factor <= 1.05) return null;
        return new int[] {Math.max(1, (int)Math.floor(width * factor)), Math.max(1, (int)Math.floor(height * factor))};
    }
}
