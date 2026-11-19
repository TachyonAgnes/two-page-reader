// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Bounds a magnified viewport and keeps the point under a pinch stationary where possible. */
final class ZoomTransform {
    private float width = 1, height = 1, scale = 2, x, y;
    float scale() { return scale; }
    float x() { return x; }
    float y() { return y; }
    void reset() { scale = 2; x = y = 0; clamp(); }
    void resize(float width, float height) { this.width = Math.max(1, width); this.height = Math.max(1, height); clamp(); }
    void pan(float dx, float dy) { x += dx; y += dy; clamp(); }
    void zoomAt(float factor, float focusX, float focusY) {
        if (!Float.isFinite(factor) || factor <= 0) return;
        float next = Math.max(1, Math.min(6, scale * factor)), ratio = next / scale;
        x = focusX - width / 2 - (focusX - width / 2 - x) * ratio;
        y = focusY - height / 2 - (focusY - height / 2 - y) * ratio;
        scale = next; clamp();
    }
    private void clamp() {
        float maxX = width * (scale - 1) / 2, maxY = height * (scale - 1) / 2;
        x = Math.max(-maxX, Math.min(maxX, x)); y = Math.max(-maxY, Math.min(maxY, y));
    }
}
