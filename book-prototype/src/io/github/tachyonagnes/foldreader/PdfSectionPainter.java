// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

/** Shared by PDF rendering and its editor preview; never modifies the source bitmap. */
final class PdfSectionPainter {
    private PdfSectionPainter() { }
    /** Per-row ink extents make slider updates cheap after one background scan. */
    static final class InkRows {
        final int left, top, width, height, background;
        final int[] first, last;
        InkRows(Rect source, int background) {
            left = source.left; top = source.top; width = source.width(); height = source.height(); this.background = background;
            first = new int[height]; last = new int[height];
        }
        Rect bounds(int start, int end) {
            int l = width, r = -1, t = end, b = start;
            for (int y = start; y < end; y++) if (last[y] >= 0) {
                l = Math.min(l, first[y]); r = Math.max(r, last[y]); t = Math.min(t, y); b = y + 1;
            }
            if (r < 0) return new Rect(0, start, 0, start);
            // Keep a single-pixel safety fringe for faint antialiased strokes.
            return new Rect(Math.max(0, l - 1), Math.max(start, t - 1), Math.min(width, r + 2), Math.min(end, b + 1));
        }
        boolean matches(Rect source, int color) {
            return left == source.left && top == source.top && width == source.width() && height == source.height() && background == color;
        }
    }
    static InkRows scanInk(Bitmap bitmap, Rect source, int background) {
        return scanInk(bitmap, source, background, source.height(), source.height());
    }
    private static InkRows scanInk(Bitmap bitmap, Rect source, int background, int headerEnd, int footerStart) {
        checkSource(bitmap, source);
        InkRows rows = new InkRows(source, background); int[] pixels = new int[source.width()];
        java.util.Arrays.fill(rows.last, -1);
        int br = (background >> 16) & 255, bg = (background >> 8) & 255, bb = background & 255;
        for (int y = 0; y < source.height(); y++) {
            if (y >= headerEnd && y < footerStart) continue;
            bitmap.getPixels(pixels, 0, source.width(), source.left, source.top + y, source.width(), 1);
            int l = source.width(), r = -1;
            for (int x = 0; x < pixels.length; x++) {
                int color = pixels[x];
                if (Math.abs(((color >> 16) & 255) - br) > 4 || Math.abs(((color >> 8) & 255) - bg) > 4 || Math.abs((color & 255) - bb) > 4) {
                    l = Math.min(l, x); r = x;
                }
            }
            rows.first[y] = l; rows.last[y] = r;
        }
        return rows;
    }
    static int sampleBackground(Bitmap bitmap, Rect crop) {
        checkSource(bitmap, crop);
        int[] samples = new int[4 * 7 * 7]; int index = 0;
        for (int corner = 0; corner < 4; corner++) for (int y = 0; y < 7; y++) for (int x = 0; x < 7; x++) {
            int offsetX = (int)((long)(crop.width() - 1) * x / 120);
            int offsetY = (int)((long)(crop.height() - 1) * y / 120);
            int px = (corner & 1) == 0 ? crop.left + offsetX : crop.right - 1 - offsetX;
            int py = (corner & 2) == 0 ? crop.top + offsetY : crop.bottom - 1 - offsetY;
            samples[index++] = bitmap.getPixel(px, py);
        }
        return PdfPageSections.pageColor(samples);
    }
    static void draw(Canvas canvas, Bitmap bitmap, Rect source, Rect destination, PdfPageSections.Settings settings, int background) {
        draw(canvas, bitmap, source, destination, settings, background, null);
    }
    static void draw(Canvas canvas, Bitmap bitmap, Rect source, Rect destination, PdfPageSections.Settings settings, int background, InkRows cached) {
        checkSource(bitmap, source);
        if (destination.width() < 1 || destination.height() < 1) throw new IllegalArgumentException("Invalid target");
        int headerEnd = settings.enabled ? Math.round(source.height() * settings.header) : 0;
        int footerStart = settings.enabled ? source.height() - Math.round(source.height() * settings.footer) : source.height();
        Rect header = new Rect(0, 0, source.width(), headerEnd), footer = new Rect(0, footerStart, source.width(), source.height());
        if (settings.enabled && settings.strong) {
            InkRows rows = cached != null && cached.matches(source, background) ? cached : scanInk(bitmap, source, background, headerEnd, footerStart);
            header = rows.bounds(0, headerEnd); footer = rows.bounds(footerStart, source.height());
        }
        PdfPageSections.Plan plan = PdfPageSections.plan(source.width(), source.height(), destination.width(), destination.height(), settings,
                header.top, header.bottom, footer.top, footer.bottom);
        Paint fill = new Paint(); fill.setColor(background); canvas.drawRect(destination, fill);
        Paint filtered = new Paint(Paint.FILTER_BITMAP_FLAG);
        int x = destination.left + plan.left;
        copySlice(canvas, bitmap, source, header, x, destination.top, plan.width, plan.headerHeight, filtered);
        copy(canvas, bitmap, source.left, source.top + plan.sourceBodyStart, source.right, source.top + plan.sourceBodyEnd,
                x, destination.top + plan.bodyTop, plan.width, plan.bodyHeight, filtered);
        copySlice(canvas, bitmap, source, footer, x, destination.top + plan.footerTop, plan.width, plan.footerHeight, filtered);
    }
    private static void copySlice(Canvas canvas, Bitmap image, Rect source, Rect slice, int x, int y, int width, int height, Paint paint) {
        int left = Math.round(width * (slice.left / (float)source.width())), right = Math.round(width * (slice.right / (float)source.width()));
        if (right <= left) return;
        copy(canvas, image, source.left + slice.left, source.top + slice.top, source.left + slice.right, source.top + slice.bottom,
                x + left, y, right - left, height, paint);
    }
    private static void copy(Canvas canvas, Bitmap image, int l, int t, int r, int b, int x, int y, int width, int height, Paint paint) {
        if (b <= t || height <= 0) return;
        canvas.drawBitmap(image, new Rect(l, t, r, b), new Rect(x, y, x + width, y + height), paint);
    }
    private static void checkSource(Bitmap image, Rect rect) {
        if (image == null || rect == null || rect.left < 0 || rect.top < 0 || rect.right > image.getWidth() || rect.bottom > image.getHeight() || rect.width() < 1 || rect.height() < 1)
            throw new IllegalArgumentException("Invalid PDF source region");
    }
}
