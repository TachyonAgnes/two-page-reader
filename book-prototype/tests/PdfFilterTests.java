// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import java.util.Arrays;

/** Host-only pixel tests for the real filter and section painter, using platform stubs. */
public final class PdfFilterTests {
    private static int checks;
    private static void yes(boolean value) { checks++; if (!value) throw new AssertionError("Filter check " + checks); }
    private static int r(int c) { return (c >>> 16) & 255; }
    private static int g(int c) { return (c >>> 8) & 255; }
    private static int b(int c) { return c & 255; }
    public static void main(String[] args) {
        int[] original = {0xffc0ac90, 0xff253341, 0x7f123456, 0xffffffff}; int[] off = original.clone();
        PdfImageFilter.apply(off, 2, 2, PdfImageFilter.defaults()); yes(Arrays.equals(original, off));
        PdfImageFilter.Settings contrast = new PdfImageFilter.Settings(1, 25, 5, 0, 0);
        int[] tones = {0xff505050, 0xffcccccc}; PdfImageFilter.apply(tones, 2, 1, contrast);
        yes(r(tones[0]) < 80 && r(tones[1]) > 204);
        int[] tinted = new int[100]; Arrays.fill(tinted, 0xffe0c8b0); tinted[0] = 0xff382010;
        PdfImageFilter.apply(tinted, 10, 10, new PdfImageFilter.Settings(1, 0, 0, 100, 0));
        yes(r(tinted[99]) - b(tinted[99]) < 8); yes(r(tinted[99]) > r(tinted[0]));
        int[] gray = {0x7fdc320a, 0xff1040b0};
        PdfImageFilter.apply(gray, 2, 1, new PdfImageFilter.Settings(2, 0, 0, 0, 0));
        yes((gray[0] >>> 24) == 0x7f && r(gray[0]) == g(gray[0]) && g(gray[0]) == b(gray[0]));
        yes(r(gray[1]) == g(gray[1]) && g(gray[1]) == b(gray[1]));
        int[] colored = {0xffe04020, 0xff20a0c0};
        PdfImageFilter.apply(colored, 2, 1, new PdfImageFilter.Settings(1, 0, 0, 0, 0));
        yes(colored[0] == 0xffe04020 && colored[1] == 0xff20a0c0);
        int[] edge = new int[15]; for (int y = 0; y < 3; y++) for (int x = 0; x < 5; x++) edge[y * 5 + x] = x < 2 ? 0xff787878 : 0xff969696;
        PdfImageFilter.apply(edge, 5, 3, new PdfImageFilter.Settings(1, 0, 0, 0, 100));
        yes(r(edge[5]) == 120 && r(edge[6]) < 120 && r(edge[7]) > 150 && r(edge[9]) == 150);
        int[] strongerContrast = {0xff6e6e6e};
        PdfImageFilter.apply(strongerContrast, 1, 1, new PdfImageFilter.Settings(1, 300, 0, 0, 0));
        yes(r(strongerContrast[0]) == 56);
        int[] strongerBrightness = {0xff6e6e6e, 0xff6e6e6e};
        PdfImageFilter.apply(strongerBrightness, 2, 1, new PdfImageFilter.Settings(1, 0, 120, 0, 0));
        yes(r(strongerBrightness[0]) == 230);
        int[] darkBrightness = {0xff6e6e6e};
        PdfImageFilter.apply(darkBrightness, 1, 1, new PdfImageFilter.Settings(1, 0, -120, 0, 0));
        yes(r(darkBrightness[0]) == 0);
        int[] overcorrected = new int[100]; Arrays.fill(overcorrected, 0xffe0c8b0);
        PdfImageFilter.apply(overcorrected, 10, 10, new PdfImageFilter.Settings(1, 0, 0, 300, 0));
        yes(r(overcorrected[99]) < b(overcorrected[99])); // Above 100 can reverse the cast.
        int[] mildEdge = new int[15]; for (int y = 0; y < 3; y++) for (int x = 0; x < 5; x++) mildEdge[y * 5 + x] = x < 2 ? 0xff787878 : 0xff909090;
        int[] strongEdge = mildEdge.clone();
        PdfImageFilter.apply(mildEdge, 5, 3, new PdfImageFilter.Settings(1, 0, 0, 0, 100));
        PdfImageFilter.apply(strongEdge, 5, 3, new PdfImageFilter.Settings(1, 0, 0, 0, 300));
        yes(120 - r(strongEdge[6]) == 3 * (120 - r(mildEdge[6])));
        int[] hardEdge = new int[15]; for (int y = 0; y < 3; y++) for (int x = 0; x < 5; x++) hardEdge[y * 5 + x] = x < 2 ? 0xff505050 : 0xffe0e0e0;
        PdfImageFilter.apply(hardEdge, 5, 3, new PdfImageFilter.Settings(1, 0, 0, 0, 300));
        yes(r(hardEdge[6]) == 0); // The old 35-level sharpening cap no longer limits high settings.
        for (int[] size : new int[][] {{1,1}, {1,5}, {5,1}, {2,2}}) {
            int[] solid = new int[size[0] * size[1]]; Arrays.fill(solid, 0xff808080);
            PdfImageFilter.apply(solid, size[0], size[1], new PdfImageFilter.Settings(1, 0, 0, 0, 100));
            for (int p : solid) yes(p == 0xff808080);
        }
        Bitmap scan = new Bitmap(10, 10); scan.eraseColor(0xff112233);
        int beforePaper = 0xffdfcbb6;
        for (int y = 1; y < 9; y++) for (int x = 1; x < 9; x++) scan.setPixel(x, y, beforePaper);
        scan.setPixel(4, 4, 0xff302820); scan.setPixel(5, 4, 0xff302820);
        Rect crop = new Rect(1, 1, 9, 9);
        PdfFilterPainter.apply(scan, crop, new PdfImageFilter.Settings(1, 25, 5, 80, 20));
        yes(scan.getPixel(0, 0) == 0xff112233); // Filter only the selected content region.
        int filteredPaper = PdfSectionPainter.sampleBackground(scan, crop); yes(filteredPaper != beforePaper);
        Bitmap composed = new Bitmap(8, 16);
        PdfSectionPainter.draw(new Canvas(composed), scan, crop, new Rect(0, 0, 8, 16), new PdfPageSections.Settings(true, .25f, .25f), filteredPaper);
        yes(composed.getPixel(0, 4) == filteredPaper); // Inserted gap matches the filtered sheet.
        yes(composed.getPixel(0, 0) == filteredPaper && composed.getPixel(0, 15) == filteredPaper);
        yes(r(composed.getPixel(3, 7)) < r(filteredPaper)); // Body remains readable.
        Bitmap strongScan = new Bitmap(8, 8); strongScan.eraseColor(0xffbba88f);
        Rect strongCrop = new Rect(0, 0, 8, 8);
        PdfFilterPainter.apply(strongScan, strongCrop, new PdfImageFilter.Settings(1, 200, 25, 250, 300));
        int strongPaper = PdfSectionPainter.sampleBackground(strongScan, strongCrop);
        Bitmap strongComposed = new Bitmap(8, 16);
        PdfSectionPainter.draw(new Canvas(strongComposed), strongScan, strongCrop, new Rect(0, 0, 8, 16), new PdfPageSections.Settings(true, .25f, .25f), strongPaper);
        yes(strongComposed.getPixel(0, 4) == strongPaper && strongComposed.getPixel(0, 0) == strongPaper);
        Bitmap interrupted = new Bitmap(100, 100); interrupted.eraseColor(beforePaper);
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        boolean cancelled = false;
        try { PdfFilterPainter.apply(interrupted, new Rect(0, 0, 100, 100), contrast, () -> calls.getAndIncrement() < 2); }
        catch (java.util.concurrent.CancellationException expected) { cancelled = true; }
        yes(cancelled && interrupted.getPixel(0, 0) == beforePaper && interrupted.getPixel(99, 99) == beforePaper);
        for (int bad : new int[] {-1, 301}) {
            boolean rejected = false; try { new PdfImageFilter.Settings(1, bad, 0, 0, 0); } catch (IllegalArgumentException expected) { rejected = true; } yes(rejected);
        }
        for (int bad : new int[] {-121, 121}) {
            boolean rejected = false; try { new PdfImageFilter.Settings(1, 0, bad, 0, 0); } catch (IllegalArgumentException expected) { rejected = true; } yes(rejected);
        }
        System.out.println("PASS " + checks + " PDF filter, scan correction, edge sharpening and filtered paper composition checks");
    }
}
