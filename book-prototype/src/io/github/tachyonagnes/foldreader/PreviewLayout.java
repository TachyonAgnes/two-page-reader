// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Responsive geometry for a pinned before/after preview and its editor. */
final class PreviewLayout {
    private PreviewLayout() { }
    static boolean sideBySide(float width, float density, float fontScale) {
        return width >= (fontScale >= 1.3f ? 600 : 520) * density;
    }
    static int sideWidth(int width, float density) { return Math.round(Math.min(210 * density, width * .38f)); }
    /** The first and second rectangles share a gap and never overlap. */
    static float[] slots(float width, float height, float preferredGap, boolean vertical) {
        float gap = Math.max(0, Math.min(preferredGap, Math.min(width, height) / 4));
        if (vertical) {
            float middle = height / 2;
            return new float[] {gap, gap, width - gap, middle - gap / 2,
                    gap, middle + gap / 2, width - gap, height - gap};
        }
        float middle = width / 2;
        return new float[] {gap, gap, middle - gap / 2, height - gap,
                middle + gap / 2, gap, width - gap, height - gap};
    }
}
