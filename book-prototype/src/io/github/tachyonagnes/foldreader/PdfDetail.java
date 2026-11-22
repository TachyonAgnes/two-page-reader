// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.pdf.PdfRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** Document-to-leaf transforms and filter calibration captured when the main page is rendered. */
final class PdfDetail {
    private final int width, height, background, referencePaper;
    private final PdfImageFilter.Settings filter;
    private final ArrayList<Slice> slices = new ArrayList<>(3);
    private static final class Slice {
        final Rect bounds;
        final float sx, sy, dx, dy;
        final boolean rowAbove, rowBelow;
        Slice(Rect bounds, float sx, float sy, float dx, float dy, boolean rowAbove, boolean rowBelow) {
            this.bounds = bounds; this.sx = sx; this.sy = sy; this.dx = dx; this.dy = dy;
            this.rowAbove = rowAbove; this.rowBelow = rowBelow;
        }
    }
    PdfDetail(int width, int height, int background, PdfImageFilter.Settings filter, int referencePaper) {
        this.width = width; this.height = height; this.background = background;
        this.filter = filter; this.referencePaper = referencePaper;
    }
    void addPage(Rect clip, float sx, float sy, float dx, float dy) {
        slices.add(new Slice(clip, sx, sy, dx, dy, false, false));
    }
    void addSlice(Rect src, Rect dst, float sx, float sy, float dx, float dy, int cropHeight) {
        float fitX = dst.width() / (float)src.width(), fitY = dst.height() / (float)src.height();
        slices.add(new Slice(dst, sx * fitX, sy * fitY, (dx - src.left) * fitX + dst.left,
                (dy - src.top) * fitY + dst.top, src.top > 0, src.bottom < cropHeight));
    }
    /** Map a visible rectangle back through the actual crop and header/footer slices. */
    List<RectF> pageRegions(RectF visible, RectF leaf) {
        ArrayList<RectF> regions = new ArrayList<>();
        if (leaf.width() <= 0 || leaf.height() <= 0) return regions;
        RectF r = new RectF((visible.left - leaf.left) * width / leaf.width(),
                (visible.top - leaf.top) * height / leaf.height(),
                (visible.right - leaf.left) * width / leaf.width(),
                (visible.bottom - leaf.top) * height / leaf.height());
        for (Slice s : slices) {
            RectF clipped = new RectF(r);
            if (s.sx <= 0 || s.sy <= 0 || !clipped.intersect(new RectF(s.bounds))) continue;
            regions.add(new RectF((clipped.left - s.dx) / s.sx, (clipped.top - s.dy) / s.sy,
                    (clipped.right - s.dx) / s.sx, (clipped.bottom - s.dy) / s.sy));
        }
        return regions;
    }
    /** Map a stored document-space underline to every currently visible page slice. */
    List<RectF> leafRects(RectF page, RectF leaf) {
        ArrayList<RectF> result = new ArrayList<>();
        for (Slice s : slices) {
            RectF r = new RectF(page.left * s.sx + s.dx, page.top * s.sy + s.dy,
                    page.right * s.sx + s.dx, page.bottom * s.sy + s.dy);
            if (!r.intersect(new RectF(s.bounds))) continue;
            result.add(new RectF(leaf.left + r.left * leaf.width() / width, leaf.top + r.top * leaf.height() / height,
                    leaf.left + r.right * leaf.width() / width, leaf.top + r.bottom * leaf.height() / height));
        }
        return result;
    }
    Bitmap render(PdfRenderer.Page page, MagnifierTile tile, BooleanSupplier active) {
        if (!active.getAsBoolean()) throw new CancellationException();
        float kx = tile.pageWidth / (float)width, ky = tile.pageHeight / (float)height;
        Bitmap image = Bitmap.createBitmap(tile.width, tile.height, Bitmap.Config.ARGB_8888);
        try {
            image.eraseColor(background);
            for (Slice s : slices) {
                if (!active.getAsBoolean()) throw new CancellationException();
                int sl = Math.round(s.bounds.left * kx), st = Math.round(s.bounds.top * ky);
                int sr = Math.round(s.bounds.right * kx), sb = Math.round(s.bounds.bottom * ky);
                int l = Math.max(sl, tile.left), t = Math.max(st, tile.top);
                int r = Math.min(sr, tile.left + tile.width), b = Math.min(sb, tile.top + tile.height);
                if (l >= r || t >= b) continue;
                Rect dest = new Rect(l - tile.left, t - tile.top, r - tile.left, b - tile.top);
                Matrix transform = new Matrix(); transform.setScale(s.sx * kx, s.sy * ky);
                if (!filter.enabled()) {
                    if (background != Color.WHITE) {
                        Paint white = new Paint(); white.setColor(Color.WHITE);
                        new Canvas(image).drawRect(dest, white);
                    }
                    transform.postTranslate(s.dx * kx - tile.left, s.dy * ky - tile.top);
                    page.render(image, dest, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    continue;
                }
                // The sharpening kernel needs one original neighbour across tile and section boundaries.
                int halo = filter.sharpness > 0 ? 1 : 0;
                int px = Math.max(sl, l - halo), py = s.rowAbove ? t - halo : Math.max(st, t - halo);
                int pr = Math.min(sr, r + halo), pb = s.rowBelow ? b + halo : Math.min(sb, b + halo);
                Bitmap patch = Bitmap.createBitmap(pr - px, pb - py, Bitmap.Config.ARGB_8888);
                try {
                    patch.eraseColor(Color.WHITE);
                    transform.postTranslate(s.dx * kx - px, s.dy * ky - py);
                    page.render(patch, null, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    PdfFilterPainter.apply(patch, new Rect(0, 0, pr - px, pb - py), filter, referencePaper, active);
                    new Canvas(image).drawBitmap(patch, new Rect(l - px, t - py, r - px, b - py), dest, new Paint());
                } finally { patch.recycle(); }
            }
            if (!active.getAsBoolean()) throw new CancellationException();
            return image;
        } catch (RuntimeException | OutOfMemoryError error) { image.recycle(); throw error; }
    }
}
