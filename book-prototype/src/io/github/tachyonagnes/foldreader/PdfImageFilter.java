// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** In-memory PDF scan adjustments. Source files and page geometry are never changed. */
public final class PdfImageFilter {
    private PdfImageFilter() { }
    private static final BooleanSupplier ALWAYS = () -> true;
    public static final int MAX_ADJUSTMENT = 300, MAX_BRIGHTNESS = 120;
    public static final class Settings {
        public final int mode, contrast, brightness, neutralize, sharpness;
        /** Mode: 0 original, 1 enhanced color, 2 enhanced grayscale. */
        public Settings(int mode, int contrast, int brightness, int neutralize, int sharpness) {
            if (mode < 0 || mode > 2 || contrast < 0 || contrast > MAX_ADJUSTMENT || brightness < -MAX_BRIGHTNESS || brightness > MAX_BRIGHTNESS ||
                    neutralize < 0 || neutralize > MAX_ADJUSTMENT || sharpness < 0 || sharpness > MAX_ADJUSTMENT)
                throw new IllegalArgumentException("Invalid PDF filter settings");
            this.mode = mode; this.contrast = contrast; this.brightness = brightness;
            this.neutralize = neutralize; this.sharpness = sharpness;
        }
        public boolean enabled() { return mode != 0; }
    }
    /** Original is the default; the other values are starting points when an enhancement is chosen. */
    public static Settings defaults() { return new Settings(0, 25, 5, 50, 15); }

    /** Uses one pixel array and three temporary rows, with no work for the original mode. */
    public static void apply(int[] pixels, int width, int height, Settings settings) {
        apply(pixels, width, height, settings, ALWAYS);
    }
    public static void apply(int[] pixels, int width, int height, Settings settings, BooleanSupplier active) {
        if (pixels == null || settings == null || width < 1 || height < 1 || (long) width * height != pixels.length)
            throw new IllegalArgumentException("Invalid filter image");
        if (!settings.enabled()) return;
        if (active == null || !active.getAsBoolean()) throw new CancellationException("PDF filter cancelled");
        applyWithPaper(pixels, width, height, settings, referencePaper(pixels, width, height, settings), active);
    }
    static int referencePaper(int[] pixels, int width, int height, Settings settings) {
        return settings.neutralize == 0 ? 0xffffffff : paperColor(pixels, width, height);
    }
    /** Regional renders use the same unfiltered white point as the complete cropped page. */
    static void applyWithPaper(int[] pixels, int width, int height, Settings settings, int paper, BooleanSupplier active) {
        int paperLight = luminance(paper), strength = settings.neutralize;
        int[] red = new int[256], green = new int[256], blue = new int[256];
        float factor = 1f + settings.contrast / 100f;
        float shiftR = clampShift(paperLight - ((paper >>> 16) & 255)) * strength / 100f;
        float shiftG = clampShift(paperLight - ((paper >>> 8) & 255)) * strength / 100f;
        float shiftB = clampShift(paperLight - (paper & 255)) * strength / 100f;
        for (int i = 0; i < 256; i++) {
            red[i] = clamp(Math.round((i + shiftR - 128) * factor + 128 + settings.brightness));
            green[i] = clamp(Math.round((i + shiftG - 128) * factor + 128 + settings.brightness));
            blue[i] = clamp(Math.round((i + shiftB - 128) * factor + 128 + settings.brightness));
        }
        for (int i = 0; i < pixels.length; i++) {
            if ((i & 8191) == 0 && !active.getAsBoolean()) throw new CancellationException("PDF filter cancelled");
            int color = pixels[i], r = red[(color >>> 16) & 255], g = green[(color >>> 8) & 255], b = blue[color & 255];
            if (settings.mode == 2) r = g = b = (77 * r + 150 * g + 29 * b + 128) >> 8;
            pixels[i] = (color & 0xff000000) | (r << 16) | (g << 8) | b;
        }
        if (settings.sharpness > 0) sharpen(pixels, width, height, settings.sharpness, active);
    }
    private static int clamp(int value) { return Math.max(0, Math.min(255, value)); }
    private static int clampShift(int value) { return Math.max(-48, Math.min(48, value)); }
    private static int luminance(int color) { return (77 * ((color >>> 16) & 255) + 150 * ((color >>> 8) & 255) + 29 * (color & 255) + 128) >> 8; }

    /** Median RGB among the brightest quarter of evenly sampled pixels, resistant to dark text. */
    private static int paperColor(int[] pixels, int width, int height) {
        int stepX = Math.max(1, (width + 63) / 64), stepY = Math.max(1, (height + 63) / 64);
        int[] samples = new int[((width + stepX - 1) / stepX) * ((height + stepY - 1) / stepY)];
        int[] light = new int[256]; int count = 0;
        for (int y = 0; y < height; y += stepY) for (int x = 0; x < width; x += stepX) {
            int color = pixels[y * width + x]; if ((color >>> 24) < 16) continue;
            samples[count++] = color; light[luminance(color)]++;
        }
        if (count == 0) return 0xffffffff;
        int rank = (count * 3 + 3) / 4, sum = 0, threshold = 0;
        for (; threshold < 255; threshold++) { sum += light[threshold]; if (sum >= rank) break; }
        int[] red = new int[256], green = new int[256], blue = new int[256]; int selected = 0;
        for (int i = 0; i < count; i++) if (luminance(samples[i]) >= threshold) {
            int color = samples[i]; red[(color >>> 16) & 255]++; green[(color >>> 8) & 255]++; blue[color & 255]++; selected++;
        }
        return 0xff000000 | (median(red, selected) << 16) | (median(green, selected) << 8) | median(blue, selected);
    }
    private static int median(int[] bins, int count) {
        int sum = 0, rank = (count + 1) / 2;
        for (int i = 0; i < bins.length; i++) { sum += bins[i]; if (sum >= rank) return i; }
        return 255;
    }
    private static void sharpen(int[] pixels, int width, int height, int amount, BooleanSupplier active) {
        int[] previous = new int[width], current = new int[width], next = new int[width];
        // Keep the old limit at 0–100, then grow it with the extended slider range.
        int limit = Math.round(35 * Math.max(100, amount) / 100f);
        System.arraycopy(pixels, 0, previous, 0, width); System.arraycopy(pixels, 0, current, 0, width);
        System.arraycopy(pixels, Math.min(1, height - 1) * width, next, 0, width);
        for (int y = 0; y < height; y++) {
            if (!active.getAsBoolean()) throw new CancellationException("PDF filter cancelled");
            for (int x = 0; x < width; x++) {
                int color = current[x], center = luminance(color);
                int edge = 4 * center - luminance(previous[x]) - luminance(next[x]) -
                        luminance(current[Math.max(0, x - 1)]) - luminance(current[Math.min(width - 1, x + 1)]);
                int delta = Math.abs(edge) < 12 ? 0 : Math.max(-limit, Math.min(limit, Math.round(edge * amount / 400f)));
                int r = clamp(((color >>> 16) & 255) + delta), g = clamp(((color >>> 8) & 255) + delta), b = clamp((color & 255) + delta);
                pixels[y * width + x] = (color & 0xff000000) | (r << 16) | (g << 8) | b;
            }
            if (y + 1 < height) {
                int[] reusable = previous; previous = current; current = next; next = reusable;
                System.arraycopy(pixels, Math.min(y + 2, height - 1) * width, next, 0, width);
            }
        }
    }
}
