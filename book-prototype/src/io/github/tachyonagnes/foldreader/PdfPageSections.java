// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.Arrays;

/** PDF-only section geometry. Fractions refer to the page after its selected crop. */
public final class PdfPageSections {
    private PdfPageSections() { }
    public static final class Settings {
        public final boolean enabled;
        public final float header, footer;
        public Settings(boolean enabled, float header, float footer) {
            if (!Float.isFinite(header) || !Float.isFinite(footer) || header < 0 || footer < 0 || header > .4f || footer > .4f)
                throw new IllegalArgumentException("页眉和页脚范围须在 0–40% 之间");
            this.enabled = enabled; this.header = header; this.footer = footer;
        }
    }
    public static Settings defaults() { return new Settings(false, .1f, .1f); }
    /** Full safe viewport is needed for edge alignment; stored custom ratio remains untouched. */
    public static float effectiveRatio(Settings settings, float savedRatio) { return settings.enabled ? 0 : savedRatio; }
    public static final class Plan {
        public final int width, height, left, sourceHeaderEnd, sourceFooterStart;
        public final int headerHeight, bodyTop, bodyHeight, footerTop, footerHeight;
        private Plan(int width, int height, int left, int sourceHeaderEnd, int sourceFooterStart,
                     int headerHeight, int bodyTop, int bodyHeight, int footerTop, int footerHeight) {
            this.width = width; this.height = height; this.left = left;
            this.sourceHeaderEnd = sourceHeaderEnd; this.sourceFooterStart = sourceFooterStart;
            this.headerHeight = headerHeight; this.bodyTop = bodyTop; this.bodyHeight = bodyHeight;
            this.footerTop = footerTop; this.footerHeight = footerHeight;
        }
    }
    /** All three source slices remain in order and use one uniform fit; only empty space is inserted. */
    public static Plan plan(int sourceWidth, int sourceHeight, int outputWidth, int outputHeight, Settings settings) {
        if (sourceWidth < 1 || sourceHeight < 1 || outputWidth < 1 || outputHeight < 1) throw new IllegalArgumentException("Invalid section size");
        double scale = Math.min(outputWidth / (double) sourceWidth, outputHeight / (double) sourceHeight);
        int width = Math.max(1, Math.min(outputWidth, (int)Math.round(sourceWidth * scale)));
        int height = Math.max(1, Math.min(outputHeight, (int)Math.round(sourceHeight * scale)));
        int header = settings.enabled ? Math.round(sourceHeight * settings.header) : 0;
        int footer = settings.enabled ? sourceHeight - Math.round(sourceHeight * settings.footer) : sourceHeight;
        int headerHeight = Math.round(height * (header / (float) sourceHeight));
        int footerStart = Math.round(height * (footer / (float) sourceHeight));
        int bodyHeight = footerStart - headerHeight, footerHeight = height - footerStart;
        int bodyTop = headerHeight + (outputHeight - height) / 2;
        return new Plan(width, height, (outputWidth - width) / 2, header, footer,
                headerHeight, bodyTop, bodyHeight, outputHeight - footerHeight, footerHeight);
    }
    /** Median sampled edge channels resist individual marks; transparent input is not expected. */
    public static int pageColor(int[] samples) {
        if (samples == null || samples.length == 0) throw new IllegalArgumentException("No page colors");
        int[] red = new int[samples.length], green = new int[samples.length], blue = new int[samples.length];
        for (int i = 0; i < samples.length; i++) { red[i] = (samples[i] >>> 16) & 255; green[i] = (samples[i] >>> 8) & 255; blue[i] = samples[i] & 255; }
        Arrays.sort(red); Arrays.sort(green); Arrays.sort(blue); int middle = samples.length / 2;
        return 0xff000000 | (red[middle] << 16) | (green[middle] << 8) | blue[middle];
    }
}
