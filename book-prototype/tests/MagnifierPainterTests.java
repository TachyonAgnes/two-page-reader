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
    public static void main(String[] args) {
        Bitmap left = new Bitmap(100, 140), right = new Bitmap(100, 140);
        for (int y = 0; y < 140; y++) for (int x = 0; x < 100; x++) {
            left.setPixel(x, y, pixel(1, x, y)); right.setPixel(x, y, pixel(2, x, y));
        }
        for (int sourceLeft : new int[] {0, 50, 100}) for (int sourceTop : new int[] {0, 30, 120}) {
            Bitmap display = new Bitmap(200, 40);
            MagnifierPainter.draw(new Canvas(display), new Paint(), 0xfffefefe, 2, sourceLeft, sourceTop,
                    200, 140, false, 0, 1, 2, page -> page == 1 ? left : right);
            for (int y = 0; y < 40; y++) for (int x = 0; x < 200; x++) {
                int sampleX = sourceLeft + x / 2, sampleY = sourceTop + y / 2;
                int page = sampleX < 100 ? 1 : 2, localX = sampleX % 100;
                verify(display.getPixel(x, y) == pixel(page, localX, sampleY));
            }
        }
        for (int zoom : new int[] {1, 4}) {
            int sourceLeft = 60, sourceTop = 30;
            Bitmap display = new Bitmap(80, 40);
            MagnifierPainter.draw(new Canvas(display), new Paint(), 0xfffefefe, zoom, sourceLeft, sourceTop,
                    200, 140, false, 0, 1, 2, page -> page == 1 ? left : right);
            for (int y = 0; y < 40; y++) for (int x = 0; x < 80; x++) {
                int sampleX = sourceLeft + x / zoom, sampleY = sourceTop + y / zoom;
                int page = sampleX < 100 ? 1 : 2;
                verify(display.getPixel(x, y) == pixel(page, sampleX % 100, sampleY));
            }
        }
        System.out.println("PASS " + checks + " magnifier-painter pixels across 1x, 2x and 4x");
    }
}
