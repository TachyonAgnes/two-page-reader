// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Keeps the aim point exact while placing the movable lens within the safe screen area. */
final class LensGeometry {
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
    /** Returns lens left, top and side length. Target is not changed by lens clamping. */
    float[] layout(float rootWidth, float rootHeight, float safeLeft, float safeTop, float safeRight, float safeBottom, float preferred, float inset) {
        float safeWidth = Math.max(1, rootWidth - safeLeft - safeRight), safeHeight = Math.max(1, rootHeight - safeTop - safeBottom);
        float gap = Math.max(0, Math.min(inset, Math.min(safeWidth, safeHeight) / 4));
        float diameter = Math.max(1, Math.min(preferred, Math.min(safeWidth, safeHeight) - 2 * gap));
        float minX = safeLeft + gap, minY = safeTop + gap;
        float maxX = Math.max(minX, rootWidth - safeRight - gap - diameter), maxY = Math.max(minY, rootHeight - safeBottom - gap - diameter);
        return new float[] {clamp(targetX - diameter / 2, minX, maxX), clamp(targetY - diameter / 2, minY, maxY), diameter};
    }
    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
}
