// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Rect;
import java.util.function.BooleanSupplier;

/** Applies the same scan filter to an already-rendered, mutable PDF bitmap region. */
final class PdfFilterPainter {
    private PdfFilterPainter() { }
    static void apply(Bitmap image, Rect region, PdfImageFilter.Settings settings) {
        apply(image, region, settings, () -> true);
    }
    static void apply(Bitmap image, Rect region, PdfImageFilter.Settings settings, BooleanSupplier active) {
        if (image == null || region == null || region.left < 0 || region.top < 0 || region.right > image.getWidth() ||
                region.bottom > image.getHeight() || region.width() < 1 || region.height() < 1)
            throw new IllegalArgumentException("Invalid PDF filter region");
        if (!settings.enabled()) return;
        int width = region.width(), height = region.height(); int[] pixels = new int[width * height];
        image.getPixels(pixels, 0, width, region.left, region.top, width, height);
        PdfImageFilter.apply(pixels, width, height, settings, active);
        image.setPixels(pixels, 0, width, region.left, region.top, width, height);
    }
}
