// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.Arrays;

/** PDF-only section geometry. Fractions refer to the page after its selected crop. */
public final class PdfPageSections {
    private PdfPageSections() { }
    public static final class Settings {
        public final boolean enabled;
        public final float header, footer, headerTrim, footerTrim;
        public Settings(boolean enabled, float header, float footer) {
            this(enabled, header, footer, 0, 0);
        }
        public Settings(boolean enabled, float header, float footer, float headerTrim, float footerTrim) {
            if (!Float.isFinite(header) || !Float.isFinite(footer) || header < 0 || footer < 0 || header > .4f || footer > .4f)
                throw new IllegalArgumentException("页眉和页脚范围须在 0–40% 之间");
            if (!Float.isFinite(headerTrim) || !Float.isFinite(footerTrim) || headerTrim < 0 || footerTrim < 0 || headerTrim > 1 || footerTrim > 1)
                throw new IllegalArgumentException("页眉和页脚裁去比例须在 0–100% 之间");
            this.enabled = enabled; this.header = header; this.footer = footer; this.headerTrim = headerTrim; this.footerTrim = footerTrim;
        }
    }
    public static Settings defaults() { return new Settings(false, .1f, .1f); }
    /** Full safe viewport is needed for edge alignment; stored custom ratio remains untouched. */
    public static float effectiveRatio(Settings settings, float savedRatio) { return settings.enabled ? 0 : savedRatio; }
    /** Fit the retained slices before scaling the text; never infer or remove additional content. */
    static float sourceScale(float sourceWidth, float sourceHeight, int outputWidth, int outputHeight, Settings settings) {
        double retained = settings.enabled ? 1d - settings.header * settings.headerTrim - settings.footer * settings.footerTrim : 1d;
        double scale = Math.min(outputWidth / (double)sourceWidth, outputHeight / (sourceHeight * retained));
        // Rendering the untrimmed source can be taller than the destination; keep the temporary bitmap bounded.
        scale = Math.min(scale, Math.min(8192d / sourceWidth, 8192d / sourceHeight));
        scale = Math.min(scale, Math.sqrt(4_000_000d / ((double)sourceWidth * sourceHeight)));
        return (float)scale;
    }
    public static final class Plan {
        public final int width, height, left, sourceHeaderStart, sourceHeaderEnd, sourceBodyStart, sourceBodyEnd, sourceFooterStart, sourceFooterEnd;
        public final int headerHeight, bodyTop, bodyHeight, footerTop, footerHeight;
        private Plan(int width, int height, int left, int sourceHeaderStart, int sourceHeaderEnd, int sourceBodyStart, int sourceBodyEnd, int sourceFooterStart, int sourceFooterEnd,
                     int headerHeight, int bodyTop, int bodyHeight, int footerTop, int footerHeight) {
            this.width = width; this.height = height; this.left = left;
            this.sourceHeaderStart = sourceHeaderStart; this.sourceHeaderEnd = sourceHeaderEnd;
            this.sourceBodyStart = sourceBodyStart; this.sourceBodyEnd = sourceBodyEnd;
            this.sourceFooterStart = sourceFooterStart; this.sourceFooterEnd = sourceFooterEnd;
            this.headerHeight = headerHeight; this.bodyTop = bodyTop; this.bodyHeight = bodyHeight;
            this.footerTop = footerTop; this.footerHeight = footerHeight;
        }
    }
    /** All three source slices remain in order and use one uniform fit; only empty space is inserted. */
    public static Plan plan(int sourceWidth, int sourceHeight, int outputWidth, int outputHeight, Settings settings) {
        int headerEnd = settings.enabled ? Math.round(sourceHeight * settings.header) : 0;
        int footerStart = settings.enabled ? sourceHeight - Math.round(sourceHeight * settings.footer) : sourceHeight;
        int headerStart = settings.enabled ? Math.round(headerEnd * settings.headerTrim) : 0;
        int footerEnd = settings.enabled ? sourceHeight - Math.round((sourceHeight - footerStart) * settings.footerTrim) : sourceHeight;
        return plan(sourceWidth, sourceHeight, outputWidth, outputHeight, settings, headerStart, headerEnd, footerStart, footerEnd);
    }
    /** Body stays intact; trimmed header/footer bounds are independent of their original split lines. */
    public static Plan plan(int sourceWidth, int sourceHeight, int outputWidth, int outputHeight, Settings settings,
                            int headerStart, int headerEnd, int footerStart, int footerEnd) {
        if (sourceWidth < 1 || sourceHeight < 1 || outputWidth < 1 || outputHeight < 1) throw new IllegalArgumentException("Invalid section size");
        int bodyStart = settings.enabled ? Math.round(sourceHeight * settings.header) : 0;
        int bodyEnd = settings.enabled ? sourceHeight - Math.round(sourceHeight * settings.footer) : sourceHeight;
        if (headerStart < 0 || headerStart > headerEnd || headerEnd > bodyStart || footerStart < bodyEnd || footerStart > footerEnd || footerEnd > sourceHeight)
            throw new IllegalArgumentException("Invalid section bounds");
        int headerRows = headerEnd - headerStart, bodyRows = bodyEnd - bodyStart, footerRows = footerEnd - footerStart;
        int retainedRows = headerRows + bodyRows + footerRows;
        double scale = Math.min(outputWidth / (double) sourceWidth, outputHeight / (double) Math.max(1, retainedRows));
        int width = Math.max(1, Math.min(outputWidth, (int)Math.round(sourceWidth * scale)));
        int height = Math.max(1, (int)Math.round(sourceHeight * scale));
        int retainedHeight = Math.max(1, Math.min(outputHeight, (int)Math.round(retainedRows * scale)));
        int headerHeight = Math.max(0, Math.min(retainedHeight, (int)Math.round(headerRows * scale)));
        int bodyEndPixel = Math.max(headerHeight, Math.min(retainedHeight, (int)Math.round((headerRows + bodyRows) * scale)));
        int bodyHeight = bodyEndPixel - headerHeight, footerHeight = retainedHeight - bodyEndPixel;
        int bodyTop = headerHeight + (outputHeight - headerHeight - bodyHeight - footerHeight) / 2;
        return new Plan(width, height, (outputWidth - width) / 2, headerStart, headerEnd, bodyStart, bodyEnd, footerStart, footerEnd,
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
