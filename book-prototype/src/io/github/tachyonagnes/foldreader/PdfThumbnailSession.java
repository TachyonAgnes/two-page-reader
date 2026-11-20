// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** Independent, non-owning PDF renderer for small original-page previews. */
final class PdfThumbnailSession implements Closeable {
    private final File source;
    private final PdfRenderer renderer;
    PdfThumbnailSession(File file) throws IOException {
        source = file;
        ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        try { renderer = new PdfRenderer(descriptor); }
        catch (IOException | RuntimeException | OutOfMemoryError error) { descriptor.close(); throw error; }
    }
    boolean matches(File file) { return source.equals(file); }
    Bitmap render(int page, int width, int height, BooleanSupplier active) {
        if (!active.getAsBoolean()) throw new CancellationException("预览已更换");
        Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        try (PdfRenderer.Page selected = renderer.openPage(page)) {
            image.eraseColor(Color.WHITE);
            float scale = Math.min(width / (float)selected.getWidth(), height / (float)selected.getHeight());
            Matrix matrix = new Matrix(); matrix.setScale(scale, scale);
            matrix.postTranslate((width - selected.getWidth() * scale) / 2, (height - selected.getHeight() * scale) / 2);
            selected.render(image, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            if (!active.getAsBoolean()) throw new CancellationException("预览已更换");
            return image;
        } catch (RuntimeException | OutOfMemoryError error) { image.recycle(); throw error; }
    }
    @Override public void close() { renderer.close(); }
}
