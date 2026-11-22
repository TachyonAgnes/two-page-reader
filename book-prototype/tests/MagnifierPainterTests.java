// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/** Exercises the actual painter, including its transformations, with synthetic page pixels. */
public final class MagnifierPainterTests {
    private static int checks;
    private static int pixel(int page, int x, int y) { return 0xff000000 | (page << 20) | (x << 8) | y; }
    private static void verify(boolean condition) { checks++; if (!condition) throw new AssertionError("Magnifier pixel check " + checks); }
    private static void draw(Bitmap display, int zoom, float x, float y, boolean single) {
        draw(display, zoom, x, y, single, 140, single ? 200 : 100, 140);
    }
    private static void draw(Bitmap display, int zoom, float x, float y, boolean single,
                             float bookHeight, float leafWidth, float leafHeight) {
        MagnifierTiles<Bitmap> cache = new MagnifierTiles<>((tile, active, done) -> {
            Bitmap image = new Bitmap(tile.width, tile.height);
            for (int row = 0; row < tile.height; row++) for (int col = 0; col < tile.width; col++) {
                int px = (tile.left + col) / zoom, py = (tile.top + row) / zoom;
                int value = single && (px < 50 || px >= 150) ? 0xffffffff : pixel(tile.page, px, py);
                image.setPixel(col, row, value);
            }
            done.accept(image);
        }, Bitmap::recycle, () -> {});
        try {
            for (int frame = 0; frame < 2; frame++)
                MagnifierPainter.draw(new Canvas(display), new Paint(), 0xfffefefe, display.getWidth(), display.getHeight(),
                        zoom, x, y, 200, bookHeight, leafWidth, leafHeight, single, single ? 3 : 1, single ? -1 : 2, -1, -1, cache);
        } finally { cache.close(); }
    }
    public static void main(String[] args) {
        for (int sourceLeft : new int[] {0, 50, 100}) for (int sourceTop : new int[] {0, 30, 120}) {
            Bitmap display = new Bitmap(200, 40);
            draw(display, 2, sourceLeft, sourceTop, false);
            for (int y = 0; y < 40; y++) for (int x = 0; x < 200; x++) {
                int sampleX = sourceLeft + x / 2, sampleY = sourceTop + y / 2;
                int page = sampleX < 100 ? 1 : 2, localX = sampleX % 100;
                verify(display.getPixel(x, y) == pixel(page, localX, sampleY));
            }
        }
        for (int zoom : new int[] {1, 3, 4}) {
            int sourceLeft = 60, sourceTop = 30;
            Bitmap display = new Bitmap(80, 40);
            draw(display, zoom, sourceLeft, sourceTop, false);
            for (int y = 0; y < 40; y++) for (int x = 0; x < 80; x++) {
                int sampleX = sourceLeft + x / zoom, sampleY = sourceTop + y / zoom;
                int page = sampleX < 100 ? 1 : 2;
                verify(display.getPixel(x, y) == pixel(page, sampleX % 100, sampleY));
            }
        }
        // A floating lens centered on either screen edge samples beyond the book.
        for (int sourceLeft : new int[] {-50, 150}) {
            Bitmap display = new Bitmap(200, 40);
            draw(display, 2, sourceLeft, 30, false);
            for (int y = 0; y < 40; y++) for (int x = 0; x < 200; x++) {
                int sampleX = sourceLeft + x / 2;
                int expected = sampleX < 0 || sampleX >= 200 ? 0xfffefefe :
                        pixel(sampleX < 100 ? 1 : 2, sampleX % 100, 30 + y / 2);
                verify(display.getPixel(x, y) == expected);
            }
        }
        for (int sourceTop : new int[] {-10, 130}) {
            Bitmap display = new Bitmap(200, 40);
            draw(display, 2, 0, sourceTop, false);
            for (int y = 0; y < 40; y++) for (int x = 0; x < 200; x++) {
                int sampleY = sourceTop + y / 2, sampleX = x / 2;
                int expected = sampleY < 0 || sampleY >= 140 ? 0xfffefefe : pixel(1, sampleX, sampleY);
                verify(display.getPixel(x, y) == expected);
            }
        }
        // A single-page raster contains 50 pixels of artificial padding on each side.
        PageBody content = new PageBody(0, 1, .25f, .75f, 0, 1);
        float[] bounds = MagnifierTarget.singleContentBounds(0, 0, 200, 140, 200, 140, content);
        float singleZoom = SplitViewport.singlePageZoom(200, bounds[2] - bounds[0]);
        for (boolean rightHalf : new boolean[] {false, true}) {
            MagnifierTarget target = MagnifierTarget.singleSide(bounds, rightHalf, true, 200 / singleZoom, 10, 0, 140);
            Bitmap display = new Bitmap(200, 40);
            draw(display, (int)singleZoom, target.left, target.top, true);
            for (int y = 0; y < 40; y++) for (int x = 0; x < 200; x++)
                verify(display.getPixel(x, y) == pixel(3, (rightHalf ? 100 : 50) + x / 4, y / 4));
        }
        // During a viewport resize, a retained leaf is taller than the clipped book container.
        Bitmap retained = new Bitmap(160, 40);
        draw(retained, 2, 50, 10, true, 90, 200, 140);
        for (int y = 0; y < 40; y++) for (int x = 0; x < 160; x++)
            verify(retained.getPixel(x, y) == pixel(3, 50 + x / 2, 35 + y / 2));
        System.out.println("PASS " + checks + " magnifier-painter pixels across 1x, 2x, 3x and 4x");
    }
}
