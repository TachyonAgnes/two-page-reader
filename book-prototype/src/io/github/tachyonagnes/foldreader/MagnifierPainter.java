// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import java.util.LinkedHashSet;
import java.util.Map;

/** Maps the same leaves as BookView into output pixels, then draws independent document tiles. */
final class MagnifierPainter {
    private MagnifierPainter() { }

    static void draw(Canvas canvas, Paint paint, int ground, int width, int height, float zoom,
                     float sourceLeft, float sourceTop, float bookWidth, float bookHeight, boolean single,
                     float ratio, int leftPage, int rightPage, int leftPaper, int rightPaper, MagnifierTiles<Bitmap> tiles) {
        canvas.drawColor(ground);
        paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        float[] leaf = PageLayout.leaf(bookWidth, bookHeight, single, ratio);
        // All tiles share a pixel-aligned origin and are blitted 1:1, including at the spine.
        int w = Math.max(1, Math.round(leaf[0] * zoom)), h = Math.max(1, Math.round(leaf[1] * zoom));
        tiles.resolution(w, h);
        float spine = (bookWidth / 2f - sourceLeft) * zoom;
        int top = Math.round(((bookHeight - leaf[1]) / 2f - sourceTop) * zoom);
        LinkedHashSet<MagnifierTile> visible = new LinkedHashSet<>(), nearby = new LinkedHashSet<>();
        drawPage(canvas, paint, width, height, single ? Math.round(spine - w / 2f) : Math.round(spine) - w, top, w, h,
                leftPage, leftPaper, tiles, visible, nearby);
        if (!single) drawPage(canvas, paint, width, height, Math.round(spine), top, w, h, rightPage, rightPaper, tiles, visible, nearby);
        tiles.request(visible, nearby);
    }
    private static void drawPage(Canvas canvas, Paint paint, int width, int height, int x, int y, int w, int h,
                                 int page, int paper, MagnifierTiles<Bitmap> tiles,
                                 LinkedHashSet<MagnifierTile> visible, LinkedHashSet<MagnifierTile> nearby) {
        paint.setColor(paper);
        RectF dest = new RectF(x, y, x + w, y + h);
        canvas.drawRect(dest, paint);
        if (page < 0) return;
        int edge = MagnifierTile.EDGE;
        int firstX = Math.floorDiv(-x, edge), firstY = Math.floorDiv(-y, edge);
        int endX = Math.floorDiv(width - x - 1, edge) + 1, endY = Math.floorDiv(height - y - 1, edge) + 1;
        int cols = (w - 1) / edge + 1, rows = (h - 1) / edge + 1;
        paint.setColor(Color.WHITE);
        for (Map.Entry<MagnifierTile, Bitmap> entry : tiles.previousLevel()) {
            MagnifierTile old = entry.getKey();
            if (old.page != page) continue;
            float sx = w / (float)old.pageWidth, sy = h / (float)old.pageHeight;
            dest.set(x + old.left * sx, y + old.top * sy, x + (old.left + old.width) * sx, y + (old.top + old.height) * sy);
            canvas.drawBitmap(entry.getValue(), null, dest, paint);
        }
        for (int row = Math.max(0, firstY - 1); row < Math.min(rows, endY + 1); row++) {
            for (int col = Math.max(0, firstX - 1); col < Math.min(cols, endX + 1); col++) {
                MagnifierTile tile = new MagnifierTile(page, w, h, col * edge, row * edge);
                if (row < firstY || row >= endY || col < firstX || col >= endX) {
                    nearby.add(tile); continue;
                }
                visible.add(tile);
                Bitmap image = tiles.image(tile);
                if (image != null) {
                    dest.set(x + tile.left, y + tile.top, x + tile.left + tile.width, y + tile.top + tile.height);
                    canvas.drawBitmap(image, null, dest, paint);
                }
            }
        }
    }
}
