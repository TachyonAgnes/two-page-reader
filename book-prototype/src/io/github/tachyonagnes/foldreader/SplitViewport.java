// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Calculates fixed magnifier and book placement within the reader viewport. */
final class SplitViewport {
    private SplitViewport() { }
    /** 0/1: narrow portrait/landscape; 2/3: expanded portrait/landscape. */
    static int screenProfile(int width, int height) {
        if (width <= 0 || height <= 0) return 0;
        boolean expanded = Math.max(width, height) < Math.min(width, height) * 1.6f;
        return (expanded ? 2 : 0) + (width > height ? 1 : 0);
    }
    /** The menu tap band is measured against the whole reader, not a split book view. */
    static boolean centerTap(float x, float width) {
        return width > 0 && x >= width * .35f && x <= width * .65f;
    }
    /** The default top/bottom display samples half the reader width at 2×. */
    static float sourceWidth(float screenWidth) { return Math.max(1, screenWidth) / 2f; }
    static float fixedZoom() { return LensGeometry.DEFAULT_ZOOM; }
    /** Show exactly half the real single page across the complete fixed display. */
    static float singlePageZoom(float displayWidth, float pageWidth) {
        return Math.max(1, displayWidth / Math.max(.001f, pageWidth / 2f));
    }
    /** Header/footer separation temporarily uses the actual retained content ratio. */
    static float pageRatio(float requested, boolean sectionsEnabled, float content) {
        return !sectionsEnabled && requested > 0 ? requested : content;
    }
    /** A long landscape viewport has room for a left display and a right-hand spread. */
    static boolean sideBySide(int width, int height, boolean single, int mode) {
        return mode != LensGeometry.FLOATING && !single && width > 0 && height > 0 && width >= height * 1.6f;
    }
    /** Return the left edge of a right-aligned, full-height spread. */
    static int sideBookLeft(int width, int height, int minimumDisplay, int divider, float pageRatio) {
        int space = Math.max(1, width - minimumDisplay - divider);
        float ratio = Float.isFinite(pageRatio) && pageRatio > 0 ? pageRatio : .65f;
        int spread = Math.max(2, Math.min(space, Math.round(2 * height * ratio)));
        return Math.max(0, width - spread);
    }
    static float sideFraction(float left, int fitted, int furthest) {
        return furthest <= fitted ? 0 : Math.max(0, Math.min(1, (left - fitted) / (furthest - fitted)));
    }
    static float freeZoom(float desired, float width, float height, float bookWidth, float bookHeight) {
        float minimum = Math.max(1, Math.max(width / Math.max(1, bookWidth), height / Math.max(1, bookHeight)));
        return Math.max(minimum, LensGeometry.magnification(desired));
    }
    static float maxFilledPanelHeight(float rootHeight, float safeTop, float safeBottom, float divider, float minimumBookHeight, float zoom) {
        float available = Math.max(1, rootHeight - safeTop - safeBottom - divider);
        float minBook = Math.min(Math.max(1, minimumBookHeight), Math.max(1, available / 2));
        return Math.max(1, (float)Math.floor(available - minBook));
    }
    static float minimumZoom(float panelHeight, float bookHeight, float desired) {
        return Math.max(desired, panelHeight / Math.max(1, bookHeight));
    }
    static float initialPanelHeight(float width, float height, float top, float bottom, float divider,
                                    boolean single, float ratio, float minimumBookHeight, float fallback) {
        float max = maxFilledPanelHeight(height, top, bottom, divider, minimumBookHeight, fixedZoom());
        float fit = widthPreservingPanelLimit(width, height, top, bottom, divider, single, ratio);
        return Math.max(1, Math.min(max, Float.isFinite(fit) && fit >= 48 ? fit : fallback));
    }
    /** Largest vertical panel that retains the cropped PDF page's full slot width. */
    static float widthPreservingPanelLimit(float rootWidth, float rootHeight, float top, float bottom,
                                           float divider, boolean single, float pageRatio) {
        if (!Float.isFinite(pageRatio) || pageRatio <= 0) return Float.POSITIVE_INFINITY;
        float slotWidth = Math.max(1, rootWidth) / (single ? 1f : 2f);
        return (float)Math.floor(Math.max(0, rootHeight - top - bottom - divider - slotWidth / pageRatio));
    }
    /** Returns left, top, full reader width and bounded image height. */
    static float[] filledPanel(float rootWidth, float rootHeight, float safeTop, float safeBottom,
                               float desiredHeight, float divider, float minimumBookHeight, int mode) {
        float width = Math.max(1, rootWidth);
        float zoom = fixedZoom();
        float height = Math.round(Math.max(1, Math.min(desiredHeight, maxFilledPanelHeight(rootHeight, safeTop, safeBottom, divider, minimumBookHeight, zoom))));
        float top = mode == LensGeometry.TOP ? 0 : rootHeight - height;
        return new float[] {0, top, width, height};
    }
    static float dividerTop(float[] panel, int mode, float thickness) {
        return mode == LensGeometry.TOP ? panel[1] + panel[3] : panel[1] - thickness;
    }
    static int[] bookMargins(int rootHeight, int baseTop, int baseBottom, int mode, float panelHeight, int separation) {
        int top = baseTop, bottom = baseBottom;
        if (mode == LensGeometry.TOP) top = Math.max(baseTop, Math.round(panelHeight) + separation);
        else if (mode == LensGeometry.BOTTOM) bottom = Math.max(baseBottom, Math.round(panelHeight) + separation);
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
