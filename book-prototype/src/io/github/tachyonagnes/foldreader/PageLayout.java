// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Android-independent crop detection and page fitting. Bounds are normalized, right/bottom exclusive. */
public final class PageLayout {
    private PageLayout() { }
    public static final Bounds FULL = new Bounds(0, 0, 1, 1);
    public static final class Bounds {
        public final float left, top, right, bottom;
        public Bounds(float l, float t, float r, float b) {
            if (!Float.isFinite(l + t + r + b) || l < 0 || t < 0 || r > 1 || b > 1 || r <= l || b <= t)
                throw new IllegalArgumentException("Invalid crop bounds");
            left = l; top = t; right = r; bottom = b;
        }
    }
    public static final class Settings {
        public final int cropMode; // 0 original, 1 automatic, 2 manual.
        public final float ratio, left, top, right, bottom; // ratio = width / height, zero = viewport.
        public final boolean mirrorEven;
        public final float scanWidth;
        public Settings(int mode, float ratio, float l, float t, float r, float b) {
            this(mode, ratio, l, t, r, b, false);
        }
        public Settings(int mode, float ratio, float l, float t, float r, float b, boolean mirrorEven) {
            this(mode, ratio, l, t, r, b, mirrorEven, 1f);
        }
        private Settings(int mode, float ratio, float l, float t, float r, float b, boolean mirrorEven, float scanWidth) {
            if (mode < 0 || mode > 2 || !Float.isFinite(ratio) || (ratio != 0 && (ratio < .15f || ratio > 4)))
                throw new IllegalArgumentException("单页宽高比须在 0.15–4 之间");
            if (!Float.isFinite(scanWidth) || scanWidth < .5f || scanWidth > 1.5f) throw new IllegalArgumentException("扫描宽度须在 50–150% 之间");
            for (float v : new float[] {l, t, r, b})
                if (!Float.isFinite(v) || v < 0 || v > .4f) throw new IllegalArgumentException("每边裁去比例须在 0–40% 之间");
            cropMode = mode; this.ratio = ratio; left = l; top = t; right = r; bottom = b; this.mirrorEven = mirrorEven; this.scanWidth = scanWidth;
        }
        public Settings withScanWidth(float width) { return new Settings(cropMode, ratio, left, top, right, bottom, mirrorEven, width); }
        public Bounds bounds(Bounds detected) {
            return bounds(detected, 0);
        }
        /** Page index is zero-based: the second, fourth, ... PDF pages mirror the first page's margins. */
        public Bounds bounds(Bounds detected, int pageIndex) {
            if (cropMode == 0) return FULL;
            if (cropMode == 1) return detected;
            boolean swap = mirrored(cropMode, mirrorEven, pageIndex);
            return new Bounds(swap ? right : left, top, 1 - (swap ? left : right), 1 - bottom);
        }
    }
    /** Mirroring is applied only to manual crops on even-numbered PDF pages. */
    public static boolean mirrored(int cropMode, boolean mirrorEven, int pageIndex) {
        return cropMode == 2 && mirrorEven && (pageIndex & 1) == 1;
    }
    public static Settings defaults() { return new Settings(1, 0, 0, 0, 0, 0, true); }
    public static String orientationKey(int width, int height) { return width > height ? "landscape" : "portrait"; }
    public static Bounds detect(int[] pixels, int width, int height) {
        if (width < 1 || height < 1 || pixels.length != width * height) throw new IllegalArgumentException("Invalid image");
        PaperRange paper = uniformPaper(pixels, width, height);
        int l = width, t = height, r = -1, b = -1;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int color = pixels[y * width + x];
            int red = (color >>> 16) & 255, green = (color >>> 8) & 255, blue = color & 255;
            // Do not discard isolated marks: they may be punctuation, annotations or a page number.
            boolean background = paper == null ? red >= 252 && green >= 252 && blue >= 252 : paper.contains(red, green, blue);
            if (!background) {
                l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y);
            }
        }
        if (r < 0) return FULL; // Blank pages remain blank, with a stable full-page geometry.
        float px = Math.max(3f / width, .01f), py = Math.max(3f / height, .01f);
        // Leave a small safety margin, cap each automatic edge at 30% for sparse title/blank-like pages.
        return new Bounds(Math.min(.3f, Math.max(0, l / (float) width - px)),
                Math.min(.3f, Math.max(0, t / (float) height - py)),
                Math.max(.7f, Math.min(1, (r + 1f) / width + px)),
                Math.max(.7f, Math.min(1, (b + 1f) / height + py)));
    }
    /** Use a colored paper range only when light samples from all four corners agree. */
    private static PaperRange uniformPaper(int[] pixels, int width, int height) {
        PaperRange paper = new PaperRange();
        for (int corner = 0; corner < 4; corner++) for (int y = 0; y < 5; y++) for (int x = 0; x < 5; x++) {
            int offsetX = (int)((long)(width - 1) * x / 100), offsetY = (int)((long)(height - 1) * y / 100);
            int px = (corner & 1) == 0 ? offsetX : width - 1 - offsetX;
            int py = (corner & 2) == 0 ? offsetY : height - 1 - offsetY;
            paper.sample(pixels[py * width + px]);
        }
        return paper.isLightAndUniformTint() ? paper : null;
    }
    private static final class PaperRange {
        private final int[] low = {255, 255, 255}, high = {0, 0, 0};
        void sample(int color) {
            for (int channel = 0; channel < 3; channel++) {
                int value = (color >>> (16 - 8 * channel)) & 255;
                low[channel] = Math.min(low[channel], value);
                high[channel] = Math.max(high[channel], value);
            }
        }
        boolean isLightAndUniformTint() {
            boolean tinted = false;
            for (int channel = 0; channel < 3; channel++) {
                if (low[channel] < 144 || high[channel] - low[channel] > 6) return false;
                tinted |= high[channel] < 252;
            }
            return tinted;
        }
        boolean contains(int red, int green, int blue) {
            // Allow one level of raster rounding in either direction. Lighter marks also count as content.
            return red >= low[0] - 1 && red <= high[0] + 1 && green >= low[1] - 1 && green <= high[1] + 1 &&
                    blue >= low[2] - 1 && blue <= high[2] + 1;
        }
    }
    public static float[] leaf(float viewportWidth, float viewportHeight, boolean single, float customRatio) {
        float maxWidth = Math.max(1, viewportWidth) / (single ? 1 : 2), maxHeight = Math.max(1, viewportHeight);
        float ratio = customRatio == 0 ? maxWidth / maxHeight : customRatio;
        if (!Float.isFinite(ratio) || ratio <= 0) throw new IllegalArgumentException("Invalid ratio");
        float width = Math.min(maxWidth, maxHeight * ratio);
        return new float[] {width, width / ratio};
    }
    /** Keep an existing bitmap's width and proportions while a resized page is rendering. */
    static float[] retainedLeaf(float viewportWidth, boolean single, float previousWidth, float bitmapRatio) {
        float width = Math.min(previousWidth, Math.max(1, viewportWidth) / (single ? 1f : 2f));
        return new float[] {width, width / bitmapRatio};
    }
    public static int[] raster(float width, float height) {
        float scale = Math.min(1, Math.min(1200 / width, 1800 / height));
        return new int[] {Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale))};
    }
    /** Scale and translation for fitting the selected PDF region without stretching or dropping content. */
    public static float[] fit(float sourceWidth, float sourceHeight, Bounds bounds, int width, int height) {
        float[] scaled = fitScan(sourceWidth, sourceHeight, bounds, width, height, 1f);
        return new float[] {scaled[1], scaled[2], scaled[3]};
    }
    /** X and Y scales intentionally differ to undo an incorrectly proportioned scan. */
    static float[] fitScan(float sourceWidth, float sourceHeight, Bounds bounds, int width, int height, float scanWidth) {
        float cropWidth = sourceWidth * (bounds.right - bounds.left), cropHeight = sourceHeight * (bounds.bottom - bounds.top);
        float scale = Math.min(width / (cropWidth * scanWidth), height / cropHeight), scaleX = scale * scanWidth;
        return new float[] {scaleX, scale, (width - cropWidth * scaleX) / 2 - bounds.left * sourceWidth * scaleX,
                (height - cropHeight * scale) / 2 - bounds.top * sourceHeight * scale};
    }
}
