// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Owned and used exclusively by the document worker. Never writes the original PDF. */
public final class PdfSession implements Closeable {
    private final PdfRenderer renderer;
    private final File cachedFile;
    private final Map<Integer, PageLayout.Bounds> crops = new LinkedHashMap<Integer, PageLayout.Bounds>(32, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Integer, PageLayout.Bounds> entry) { return size() > 128; }
    };
    public PdfSession(File file) throws IOException {
        cachedFile = file;
        ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        try { renderer = new PdfRenderer(descriptor); }
        catch (IOException | RuntimeException error) { descriptor.close(); throw error; }
    }
    public int pageCount() { return renderer.getPageCount(); }
    public static final class Preview {
        public final Bitmap image;
        public final PageLayout.Bounds bounds;
        Preview(Bitmap image, PageLayout.Bounds bounds) { this.image = image; this.bounds = bounds; }
    }
    static final class RenderedPage {
        final Bitmap image;
        final PageBody body;
        final float contentRatio;
        RenderedPage(Bitmap image, PageBody body, float contentRatio) {
            this.image = image; this.body = body; this.contentRatio = contentRatio;
        }
    }
    private Bitmap probe(PdfRenderer.Page page) {
        float scale = 1600f / Math.max(page.getWidth(), page.getHeight());
        int w = Math.max(1, Math.round(page.getWidth() * scale)), h = Math.max(1, Math.round(page.getHeight() * scale));
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); bitmap.eraseColor(Color.WHITE);
        try {
            Matrix matrix = new Matrix(); matrix.setScale(w / (float) page.getWidth(), h / (float) page.getHeight());
            page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); return bitmap;
        } catch (RuntimeException | OutOfMemoryError error) { bitmap.recycle(); throw error; }
    }
    private PageLayout.Bounds detect(Bitmap bitmap) {
        int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
        return PageLayout.detect(pixels, bitmap.getWidth(), bitmap.getHeight());
    }
    public Preview preview(int index) {
        try (PdfRenderer.Page page = renderer.openPage(index)) {
            Bitmap bitmap = probe(page);
            try {
                PageLayout.Bounds bounds = crops.get(index);
                if (bounds == null) { bounds = detect(bitmap); crops.put(index, bounds); }
                return new Preview(bitmap, bounds);
            } catch (RuntimeException | OutOfMemoryError error) { bitmap.recycle(); throw error; }
        }
    }
    public Bitmap render(int index, int width, int height, PageLayout.Settings settings, PdfPageSections.Settings sections, PdfImageFilter.Settings filter, BooleanSupplier active) {
        return renderPage(index, width, height, settings, sections, filter, active).image;
    }
    /** The body coordinates describe this exact raster, including crop, trim and section gaps. */
    RenderedPage renderPage(int index, int width, int height, PageLayout.Settings settings, PdfPageSections.Settings sections, PdfImageFilter.Settings filter, BooleanSupplier active) {
        Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        image.eraseColor(Color.WHITE);
        PageBody body = PageBody.FULL;
        float contentRatio;
        try (PdfRenderer.Page page = renderer.openPage(index)) {
            PageLayout.Bounds detected = PageLayout.FULL;
            if (settings.cropMode == 1) {
                detected = crops.get(index);
                if (detected == null) {
                    Bitmap bitmap = probe(page);
                    try { detected = detect(bitmap); crops.put(index, detected); } finally { bitmap.recycle(); }
                }
            }
            PageLayout.Bounds crop = settings.bounds(detected, index);
            float[] fit = PageLayout.fitScan(page.getWidth(), page.getHeight(), crop, width, height, settings.scanWidth);
            float scale = fit[1], scaleX = fit[0];
            float sourceWidth = page.getWidth() * (crop.right - crop.left), sourceHeight = page.getHeight() * (crop.bottom - crop.top);
            float retained = sections.enabled ? 1 - sections.header * sections.headerTrim - sections.footer * sections.footerTrim : 1;
            contentRatio = sourceWidth * settings.scanWidth / (sourceHeight * retained);
            if (sections.enabled) { scale = PdfPageSections.sourceScale(sourceWidth * settings.scanWidth, sourceHeight, width, height, sections); scaleX = scale * settings.scanWidth; }
            int cropW = Math.max(1, Math.round(sourceWidth * scaleX));
            int cropH = Math.max(1, Math.round(sourceHeight * scale));
            if (!sections.enabled) { cropW = Math.min(width, cropW); cropH = Math.min(height, cropH); }
            if (!sections.enabled) {
                int left = (width - cropW) / 2, top = (height - cropH) / 2;
                body = new PageBody(0, 1, left / (float)width, (left + cropW) / (float)width,
                        top / (float)height, (top + cropH) / (float)height);
            }
            Matrix transform = new Matrix(); transform.setScale(scaleX, scale);
            if (!sections.enabled && !filter.enabled()) {
                transform.postTranslate(fit[2], fit[3]);
                // Clip to the selected region so manually excluded content cannot bleed into letterboxing.
                Rect clip = new Rect((width - cropW) / 2, (height - cropH) / 2, (width - cropW) / 2 + cropW, (height - cropH) / 2 + cropH);
                page.render(image, clip, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            } else {
                // One PDF render, then reposition its three raster slices without rerendering during a turn.
                Bitmap content = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888);
                try {
                    content.eraseColor(Color.WHITE);
                    transform.postTranslate(-crop.left * page.getWidth() * scaleX, -crop.top * page.getHeight() * scale);
                    page.render(content, null, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    Rect source = new Rect(0, 0, cropW, cropH);
                    // Filter the page first, then sample its resulting paper color for any added area.
                    PdfFilterPainter.apply(content, source, filter, active);
                    int color = PdfSectionPainter.sampleBackground(content, source);
                    if (sections.enabled) {
                        PdfPageSections.Plan plan = PdfSectionPainter.draw(new Canvas(image), content, source, new Rect(0, 0, width, height), sections, color);
                        float bodyTop = plan.bodyTop / (float)height, bodyBottom = (plan.bodyTop + plan.bodyHeight) / (float)height;
                        body = new PageBody(bodyTop, bodyBottom, plan.left / (float)width, (plan.left + plan.width) / (float)width, bodyTop, bodyBottom);
                    } else {
                        image.eraseColor(color);
                        Rect destination = new Rect((width - cropW) / 2, (height - cropH) / 2, (width - cropW) / 2 + cropW, (height - cropH) / 2 + cropH);
                        new Canvas(image).drawBitmap(content, source, destination, new Paint(Paint.FILTER_BITMAP_FLAG));
                    }
                } finally { content.recycle(); }
            }
        } catch (RuntimeException | OutOfMemoryError error) { image.recycle(); throw error; }
        return new RenderedPage(image, body, contentRatio);
    }
    @Override public void close() {
        try { renderer.close(); } finally { cachedFile.delete(); }
    }
}
