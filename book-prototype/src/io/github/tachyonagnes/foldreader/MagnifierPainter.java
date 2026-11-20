// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

/** Draws precisely the book rectangle sampled by the magnifier. */
final class MagnifierPainter {
    interface Pages { Bitmap page(int index); }
    private MagnifierPainter() { }

    static void draw(Canvas canvas, Paint paint, int ground, float viewWidth, float viewHeight, float scale,
                     float targetX, float targetY, float bookWidth, float bookHeight,
                     boolean single, float ratio, int leftPage, int rightPage, Pages pages) {
        canvas.drawColor(ground);
        canvas.save();
        canvas.translate(viewWidth / 2f, viewHeight / 2f);
        canvas.scale(scale, scale);
        canvas.translate(-targetX, -targetY);
        float[] size = PageLayout.leaf(bookWidth, bookHeight, single, ratio);
        float width = size[0], height = size[1], spine = bookWidth / 2f, top = (bookHeight - height) / 2f;
        if (single) drawPage(canvas, paint, pages, leftPage, new RectF(spine - width / 2, top, spine + width / 2, top + height));
        else {
            drawPage(canvas, paint, pages, leftPage, new RectF(spine - width, top, spine, top + height));
            drawPage(canvas, paint, pages, rightPage, new RectF(spine, top, spine + width, top + height));
        }
        canvas.restore();
    }
    private static void drawPage(Canvas canvas, Paint paint, Pages pages, int page, RectF destination) {
        Bitmap image = pages.page(page);
        paint.setShader(null); paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); paint.setAlpha(page < 0 && image == null ? 85 : 255);
        if (image == null) canvas.drawRect(destination, paint); else canvas.drawBitmap(image, null, destination, paint);
        paint.setAlpha(255);
    }
}
