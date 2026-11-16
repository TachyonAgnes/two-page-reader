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

/** Owned and used exclusively by the document worker. Never writes the original PDF. */
public final class PdfSession implements Closeable {
    private final PdfRenderer renderer;
    private final File cachedFile;
    public PdfSession(File file) throws IOException {
        cachedFile = file;
        ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        try { renderer = new PdfRenderer(descriptor); }
        catch (IOException | RuntimeException error) { descriptor.close(); throw error; }
    }
    public int pageCount() { return renderer.getPageCount(); }
    public Bitmap render(int index, int width, int height) {
        Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        image.eraseColor(Color.WHITE);
        try (PdfRenderer.Page page = renderer.openPage(index)) {
            float scale = Math.min(width / (float) page.getWidth(), height / (float) page.getHeight());
            Matrix transform = new Matrix();
            transform.setScale(scale, scale);
            transform.postTranslate((width - page.getWidth() * scale) / 2, (height - page.getHeight() * scale) / 2);
            page.render(image, null, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
        } catch (RuntimeException | OutOfMemoryError error) { image.recycle(); throw error; }
        return image;
    }
    @Override public void close() {
        try { renderer.close(); } finally { cachedFile.delete(); }
    }
}
