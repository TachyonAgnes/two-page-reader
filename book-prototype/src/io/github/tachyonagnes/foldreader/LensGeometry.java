// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Keeps the aim point exact while placing the movable lens within the safe screen area. */
final class LensGeometry {
    static final int FLOATING = 0, TOP = 1, BOTTOM = 2;
    private float left, top, width, height, targetX, targetY;
    LensGeometry(float left, float top, float width, float height) {
        this.left = left; this.top = top; this.width = Math.max(1, width); this.height = Math.max(1, height);
        targetX = left + this.width / 2; targetY = top + this.height / 2;
    }
    float targetX() { return targetX; }
    float targetY() { return targetY; }
    void aim(float x, float y) {
        targetX = clamp(x, left, left + width); targetY = clamp(y, top, top + height);
    }
    void setBookFrame(float newLeft, float newTop, float newWidth, float newHeight) {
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
        float lensWidth = Math.max(1, Math.min(preferredWidth, available[0]));
        float lensHeight = Math.max(1, Math.min(preferredHeight, available[1]));
        float minX = safeLeft + gap, minY = safeTop + gap;
        float maxX = Math.max(minX, rootWidth - safeRight - gap - lensWidth), maxY = Math.max(minY, rootHeight - safeBottom - gap - lensHeight);
        return new float[] {clamp(targetX - lensWidth / 2, minX, maxX), clamp(targetY - lensHeight / 2, minY, maxY), lensWidth, lensHeight};
    }
    /** Fixed windows stay in place as the target moves. */
    float[] fixedLayout(float rootWidth, float rootHeight, float safeLeft, float safeTop, float safeRight, float safeBottom,
                        float preferredWidth, float preferredHeight, float inset, boolean atTop) {
        float[] area = layout(rootWidth, rootHeight, safeLeft, safeTop, safeRight, safeBottom, preferredWidth, preferredHeight, inset);
        float gap = available(rootWidth, rootHeight, safeLeft, safeTop, safeRight, safeBottom, inset)[2];
        float minX = safeLeft + gap, minY = safeTop + gap;
        float maxX = Math.max(minX, rootWidth - safeRight - gap - area[2]);
        float maxY = Math.max(minY, rootHeight - safeBottom - gap - area[3]);
        area[0] = clamp(left + (width - area[2]) / 2, minX, maxX); area[1] = atTop ? minY : maxY;
        return area;
    }
    /** Position of the draggable hit area plus the actual source rectangle dimensions. */
    static float[] targetArea(float targetX, float targetY, float lensWidth, float lensHeight, float zoom, float minTouch) {
        float factor = Math.max(1, zoom), sampleWidth = Math.max(1, lensWidth / factor), sampleHeight = Math.max(1, lensHeight / factor);
        float hitWidth = Math.max(minTouch, sampleWidth), hitHeight = Math.max(minTouch, sampleHeight);
        return new float[] {targetX - hitWidth / 2, targetY - hitHeight / 2, hitWidth, hitHeight, sampleWidth, sampleHeight};
    }
    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
}
