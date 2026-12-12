// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;

/** Shared by PDF rendering and its editor preview; never modifies the source bitmap. */
final class PdfSectionPainter {
    private PdfSectionPainter() { }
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
    /** Color the space outside an already rendered crop, without touching its pixels. */
    static int fillOuterMargins(Bitmap image, Rect content) {
        int width = image.getWidth(), height = image.getHeight();
        if (content.width() == width && content.height() == height) return Color.WHITE;
        int paper = sampleBackground(image, content);
        if (paper == Color.WHITE) return paper;
        Canvas canvas = new Canvas(image);
        Paint fill = new Paint(); fill.setColor(paper);
        canvas.drawRect(new Rect(0, 0, width, content.top), fill);
        canvas.drawRect(new Rect(0, content.bottom, width, height), fill);
        canvas.drawRect(new Rect(0, content.top, content.left, content.bottom), fill);
        canvas.drawRect(new Rect(content.right, content.top, width, content.bottom), fill);
        return paper;
    }
    static PdfPageSections.Plan draw(Canvas canvas, Bitmap bitmap, Rect source, Rect destination, PdfPageSections.Settings settings, int background) {
        return draw(canvas, bitmap, source, destination, settings, background, 1f);
    }
    static PdfPageSections.Plan draw(Canvas canvas, Bitmap bitmap, Rect source, Rect destination, PdfPageSections.Settings settings, int background, float scanWidth) {
        checkSource(bitmap, source);
        if (destination.width() < 1 || destination.height() < 1) throw new IllegalArgumentException("Invalid target");
        int correctedWidth = Math.max(1, Math.round(source.width() * scanWidth));
        PdfPageSections.Plan plan = PdfPageSections.plan(correctedWidth, source.height(), destination.width(), destination.height(), settings);
        Paint fill = new Paint(); fill.setColor(background); canvas.drawRect(destination, fill);
        Paint filtered = new Paint(Paint.FILTER_BITMAP_FLAG);
        slices(source, destination, plan, (src, dst) -> canvas.drawBitmap(bitmap, src, dst, filtered));
        return plan;
    }
    interface SliceConsumer { void accept(Rect source, Rect destination); }
    static void slices(Rect source, Rect destination, PdfPageSections.Plan plan, SliceConsumer consumer) {
        int x = destination.left + plan.left;
        slice(source, plan.sourceHeaderStart, plan.sourceHeaderEnd, x, destination.top, plan.width, plan.headerHeight, consumer);
        slice(source, plan.sourceBodyStart, plan.sourceBodyEnd, x, destination.top + plan.bodyTop, plan.width, plan.bodyHeight, consumer);
        slice(source, plan.sourceFooterStart, plan.sourceFooterEnd, x, destination.top + plan.footerTop, plan.width, plan.footerHeight, consumer);
    }
    private static void slice(Rect source, int start, int end, int x, int y, int width, int height, SliceConsumer consumer) {
        if (end > start && height > 0) consumer.accept(new Rect(source.left, source.top + start, source.right, source.top + end),
                new Rect(x, y, x + width, y + height));
    }
    private static void checkSource(Bitmap image, Rect rect) {
        if (image == null || rect == null || rect.left < 0 || rect.top < 0 || rect.right > image.getWidth() || rect.bottom > image.getHeight() || rect.width() < 1 || rect.height() < 1)
            throw new IllegalArgumentException("Invalid PDF source region");
    }
}
