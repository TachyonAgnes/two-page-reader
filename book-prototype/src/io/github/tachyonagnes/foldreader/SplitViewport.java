// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Keeps the fixed magnifier and the full-width book in separate vertical regions. */
final class SplitViewport {
    private SplitViewport() { }
    /** Full-width fixed output displays an undistorted half-screen source at roughly 2×. */
    static float sourceWidth(float bookWidth) { return Math.max(1, bookWidth) / 2f; }
    static float fixedZoom(float panelWidth, float bookWidth) { return Math.max(.01f, panelWidth / sourceWidth(bookWidth)); }
    static float maxFilledPanelHeight(float rootHeight, float safeTop, float safeBottom, float toolbar, float minimumBookHeight, float zoom) {
        float available = Math.max(1, rootHeight - safeTop - safeBottom - toolbar);
        float minBook = Math.min(Math.max(1, minimumBookHeight), Math.max(1, available / 2));
        // The source rectangle must fit inside the remaining book area after the split.
        float sourceLimit = available * zoom / (1 + zoom);
        return Math.max(1, Math.min(available - minBook, sourceLimit));
    }
    /** Returns left, top, full safe width and bounded image height. The toolbar is separate. */
    static float[] filledPanel(float rootWidth, float rootHeight, float safeLeft, float safeTop, float safeRight, float safeBottom,
                               float desiredHeight, float toolbar, float minimumBookHeight, float bookWidth, int mode) {
        float width = Math.max(1, rootWidth - safeLeft - safeRight);
        float zoom = fixedZoom(width, bookWidth);
        float height = Math.max(1, Math.min(desiredHeight, maxFilledPanelHeight(rootHeight, safeTop, safeBottom, toolbar, minimumBookHeight, zoom)));
        float top = mode == LensGeometry.TOP ? safeTop : Math.max(safeTop, rootHeight - safeBottom - height);
        return new float[] {safeLeft, top, width, height};
    }
    static float toolbarTop(float[] panel, int mode, float toolbarHeight) {
        return mode == LensGeometry.TOP ? panel[1] + panel[3] : panel[1] - toolbarHeight;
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
