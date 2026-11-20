// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Keeps the fixed magnifier and the full-width book in separate vertical regions. */
final class SplitViewport {
    private SplitViewport() { }
    static float maxPanelHeight(float rootHeight, float safeTop, float safeBottom, float edgeGap, float separation, float minimumBookHeight) {
        float available = Math.max(1, rootHeight - safeTop - safeBottom - edgeGap - separation);
        float minimum = Math.min(Math.max(1, minimumBookHeight), Math.max(1, available / 2));
        return Math.max(1, available - minimum);
    }
    static float panelHeight(float desired, float rootHeight, float safeTop, float safeBottom, float edgeGap, float separation, float minimumBookHeight) {
        return Math.max(1, Math.min(desired, maxPanelHeight(rootHeight, safeTop, safeBottom, edgeGap, separation, minimumBookHeight)));
    }
    static int[] bookMargins(int rootHeight, int baseTop, int baseBottom, int safeTop, int safeBottom,
                             int mode, float panelHeight, int edgeGap, int separation) {
        int top = baseTop, bottom = baseBottom;
        if (mode == LensGeometry.TOP) top = Math.max(baseTop, Math.round(safeTop + edgeGap + panelHeight + separation));
        else if (mode == LensGeometry.BOTTOM) bottom = Math.max(baseBottom, Math.round(safeBottom + edgeGap + panelHeight + separation));
        if (mode == LensGeometry.TOP) top = Math.min(top, Math.max(baseTop, rootHeight - bottom - 1));
        else if (mode == LensGeometry.BOTTOM) bottom = Math.min(bottom, Math.max(baseBottom, rootHeight - top - 1));
        return new int[] {top, bottom};
    }
    static float pageWidth(float viewportWidth, boolean single) { return Math.max(1, viewportWidth) / (single ? 1f : 2f); }
    static float resizeHeightDelta(int mode, float dy) { return mode == LensGeometry.BOTTOM ? -dy : mode == LensGeometry.TOP ? dy : 2 * dy; }
    static String orientationKey(int rootWidth, int rootHeight, int cutoutLeft, int cutoutTop, int cutoutRight, int cutoutBottom) {
        return PageLayout.orientationKey(rootWidth - cutoutLeft - cutoutRight, rootHeight - cutoutTop - cutoutBottom);
    }
}
