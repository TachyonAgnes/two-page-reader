// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** A synchronized, center-cropped source region for two equal-sized comparison panels. */
final class DetailViewport {
    private float zoom = 2, centerX = .5f, centerY = .5f;
    float zoom() { return zoom; }
    void reset() { zoom = 2; centerX = centerY = .5f; }
    float[] region(int imageWidth, int imageHeight, float panelWidth, float panelHeight) {
        if (imageWidth < 1 || imageHeight < 1 || panelWidth <= 0 || panelHeight <= 0) throw new IllegalArgumentException("Invalid preview size");
        float width = imageWidth, height = width * panelHeight / panelWidth;
        if (height > imageHeight) { height = imageHeight; width = height * panelWidth / panelHeight; }
        width /= zoom; height /= zoom;
        float x = clamp(centerX * imageWidth, width / 2, imageWidth - width / 2);
        float y = clamp(centerY * imageHeight, height / 2, imageHeight - height / 2);
        return new float[] {x - width / 2, y - height / 2, x + width / 2, y + height / 2};
    }
    void pan(float dx, float dy, int iw, int ih, float pw, float ph) {
        float[] r = region(iw, ih, pw, ph);
        centerX = ((r[0] + r[2]) / 2 - dx * (r[2] - r[0]) / pw) / iw;
        centerY = ((r[1] + r[3]) / 2 - dy * (r[3] - r[1]) / ph) / ih;
        clampCenter(iw, ih, pw, ph);
    }
    void zoomAt(float factor, float x, float y, int iw, int ih, float pw, float ph) {
        if (!Float.isFinite(factor) || factor <= 0) return;
        float[] old = region(iw, ih, pw, ph);
        float ux = clamp(x / pw, 0, 1), uy = clamp(y / ph, 0, 1);
        float anchorX = old[0] + ux * (old[2] - old[0]), anchorY = old[1] + uy * (old[3] - old[1]);
        zoom = clamp(zoom * factor, 1, 6);
        float[] next = region(iw, ih, pw, ph);
        centerX = (anchorX + (.5f - ux) * (next[2] - next[0])) / iw;
        centerY = (anchorY + (.5f - uy) * (next[3] - next[1])) / ih;
        clampCenter(iw, ih, pw, ph);
    }
    private void clampCenter(int iw, int ih, float pw, float ph) {
        float[] r = region(iw, ih, pw, ph); centerX = (r[0] + r[2]) / (2 * iw); centerY = (r[1] + r[3]) / (2 * ih);
    }
    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
}
