// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Places the movable lens within the safe screen area. The glass center is its optical center. */
final class LensGeometry {
    static final int FLOATING = 0, TOP = 1, BOTTOM = 2;
    private float left, top, width, height, targetX, targetY;
    LensGeometry(float left, float top, float width, float height) {
        this.left = left; this.top = top; this.width = Math.max(1, width); this.height = Math.max(1, height);
        targetX = left + this.width / 2; targetY = top + this.height / 2;
    }
    float targetX() { return targetX; }
    float targetY() { return targetY; }
    static float floatingWidth(float bookWidth, boolean followScreen, float preferredWidth) {
        return followScreen ? bookWidth : preferredWidth;
    }
    void aim(float x, float y) {
        targetX = clamp(x, left, left + width); targetY = clamp(y, top, top + height);
    }
    /** Start from the actual fitted window, including any inset or screen-edge clamping. */
    static final class ResizeAnchor {
        final float left, top, width, height;
        ResizeAnchor(float[] window) {
            left = window[0]; top = window[1]; width = window[2]; height = window[3];
        }
        void apply(LensGeometry geometry, float w, float h) {
            geometry.aim(left + w / 2, top + h / 2);
        }
        float pinchFactor(float requested, float minSize, float maxWidth, float maxHeight) {
            float low = Math.min(1, Math.max(minSize / width, minSize / height));
            float high = Math.max(1, Math.min(maxWidth / width, maxHeight / height));
            return clamp(requested, low, high);
        }
        void restore(LensGeometry geometry) {
            apply(geometry, width, height);
        }
    }
    void setBookFrame(float newLeft, float newTop, float newWidth, float newHeight) {
        if (newLeft == left && newTop == top && newWidth == width && newHeight == height) return;
        float x = clamp((targetX - left) / width, 0, 1), y = clamp((targetY - top) / height, 0, 1);
        left = newLeft; top = newTop; width = Math.max(1, newWidth); height = Math.max(1, newHeight);
        aim(left + x * width, top + y * height);
    }
    /** Hit-test the rounded glass so touches in the clipped corners reach the page. */
    static boolean contains(float x, float y, float width, float height, float radius) {
        if (width <= 0 || height <= 0 || x < 0 || y < 0 || x > width || y > height) return false;
        float r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        float dx = x - clamp(x, r, width - r), dy = y - clamp(y, r, height - r);
        return dx * dx + dy * dy <= r * r;
    }
    /** Keep a small top-edge strip of a fixed display free for the system shade gesture. */
    static boolean reserveTopSystemGesture(float x, float y, float left, float top, float width, float height,
                                           float safeTop, float density) {
        float band = Math.max(24 * density, safeTop + 8 * density);
        return y >= 0 && y < band && x >= left && x < left + width && y >= top && y < top + height;
    }
    /** Returns the independent space available to the lens after safe insets and its gap. */
    static float[] available(float rootWidth, float rootHeight, float safeLeft, float safeTop, float safeRight, float safeBottom, float inset) {
        float safeWidth = Math.max(1, rootWidth - safeLeft - safeRight), safeHeight = Math.max(1, rootHeight - safeTop - safeBottom);
        float gap = Math.max(0, Math.min(inset, Math.min(safeWidth, safeHeight) / 4));
        return new float[] {Math.max(1, safeWidth - 2 * gap), Math.max(1, safeHeight - 2 * gap), gap};
    }
    /** Returns lens left, top, width and height without changing the aim point. */
    float[] layout(float rootWidth, float rootHeight, float safeLeft, float safeTop, float safeRight, float safeBottom,
                   float preferredWidth, float preferredHeight, float inset) {
        float[] available = available(rootWidth, rootHeight, safeLeft, safeTop, safeRight, safeBottom, inset);
        float gap = available[2];
        float lensWidth = Math.max(1, Math.round(Math.min(preferredWidth, available[0])));
        float lensHeight = Math.max(1, Math.round(Math.min(preferredHeight, available[1])));
        float minX = safeLeft + gap, minY = safeTop + gap;
        float maxX = Math.max(minX, rootWidth - safeRight - gap - lensWidth), maxY = Math.max(minY, rootHeight - safeBottom - gap - lensHeight);
        return new float[] {clamp(targetX - lensWidth / 2, minX, maxX),
                clamp(targetY - lensHeight / 2, minY, maxY), lensWidth, lensHeight};
    }
    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
}
