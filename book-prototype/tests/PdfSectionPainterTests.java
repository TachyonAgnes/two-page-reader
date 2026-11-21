// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;

/** Exercises the actual section painter with host-only pixel primitives. */
public final class PdfSectionPainterTests {
    public static void main(String[] args) {
        int paper = 0xffe8ddc9, header = 0xffaa0000, body = 0xff008800, footer = 0xff0000aa;
        Bitmap source = new Bitmap(10, 10); source.eraseColor(body);
        for (int y = 0; y < 10; y++) for (int x = 0; x < 10; x++) {
            if (y < 2) source.setPixel(x, y, header);
            if (y >= 8) source.setPixel(x, y, footer);
        }
        Bitmap result = new Bitmap(10, 20);
        PdfSectionPainter.draw(new Canvas(result), source, new Rect(0, 0, 10, 10), new Rect(0, 0, 10, 20),
                new PdfPageSections.Settings(true, .2f, .2f), paper);
        for (int y = 0; y < 20; y++) {
            int expected = y < 2 ? header : y < 7 ? paper : y < 13 ? body : y < 18 ? paper : footer;
            for (int x = 0; x < 10; x++) equal(expected, result.getPixel(x, y), "separated row " + y);
        }
        Bitmap shorter = new Bitmap(10, 14);
        PdfSectionPainter.draw(new Canvas(shorter), source, new Rect(0, 0, 10, 10), new Rect(0, 0, 10, 14),
                new PdfPageSections.Settings(true, .2f, .2f), paper);
        for (int y = 0; y < 14; y++) {
            int expected = y < 2 ? header : y < 4 ? paper : y < 10 ? body : y < 12 ? paper : footer;
            for (int x = 0; x < 10; x++) equal(expected, shorter.getPixel(x, y), "compressed gap row " + y);
        }
        Bitmap normal = new Bitmap(10, 20);
        PdfSectionPainter.draw(new Canvas(normal), source, new Rect(0, 0, 10, 10), new Rect(0, 0, 10, 20),
                PdfPageSections.defaults(), paper);
        equal(paper, normal.getPixel(0, 4), "normal top margin"); equal(header, normal.getPixel(0, 5), "normal header");
        equal(footer, normal.getPixel(0, 14), "normal footer"); equal(paper, normal.getPixel(0, 15), "normal bottom margin");
        Bitmap crop = new Bitmap(6, 12);
        PdfSectionPainter.draw(new Canvas(crop), source, new Rect(2, 1, 8, 9), new Rect(0, 0, 6, 12),
                new PdfPageSections.Settings(true, .25f, .25f), paper);
        equal(header, crop.getPixel(0, 0), "cropped header"); equal(body, crop.getPixel(0, 1), "cropped header retained");
        equal(footer, crop.getPixel(0, 11), "cropped footer"); equal(paper, crop.getPixel(0, 3), "cropped gap");
        Bitmap positioned = new Bitmap(16, 24); positioned.eraseColor(0xff112233);
        PdfSectionPainter.draw(new Canvas(positioned), source, new Rect(0, 0, 10, 10), new Rect(3, 2, 13, 21),
                new PdfPageSections.Settings(true, .2f, .2f), paper);
        equal(0xff112233, positioned.getPixel(2, 2), "outside left remains unchanged");
        equal(0xff112233, positioned.getPixel(3, 1), "outside top remains unchanged");
        equal(header, positioned.getPixel(3, 2), "offset header"); equal(footer, positioned.getPixel(12, 20), "offset footer");
        equal(0xff112233, positioned.getPixel(13, 20), "outside right remains unchanged");
        Bitmap sample = new Bitmap(20, 20); sample.eraseColor(paper);
        sample.setPixel(0, 0, 0xff000000); sample.setPixel(19, 19, 0xffffffff);
        equal(paper, PdfSectionPainter.sampleBackground(sample, new Rect(0, 0, 20, 20)), "robust page color");
        equal(paper, PdfSectionPainter.sampleBackground(sample, new Rect(4, 4, 16, 16)), "sample within crop");
        Bitmap proportion = new Bitmap(20, 10);
        PdfPageSections.Plan narrow = PdfSectionPainter.draw(new Canvas(proportion), source, new Rect(0, 0, 10, 10),
                new Rect(0, 0, 20, 10), PdfPageSections.defaults(), paper, .5f);
        equal(5, narrow.width, "corrected section preview width");
        equal(paper, proportion.getPixel(0, 5), "corrected preview margin");
        equal(body, proportion.getPixel(narrow.left + 2, 5), "corrected preview body");
        Bitmap padded = new Bitmap(10, 20); padded.eraseColor(paper);
        for (int y = 5; y < 15; y++) for (int x = 0; x < 10; x++) padded.setPixel(x, y, body);
        padded.setPixel(2, 2, header); padded.setPixel(7, 17, footer);
        PdfPageSections.Settings manual = new PdfPageSections.Settings(true, .25f, .25f, .4f, .4f);
        Bitmap trimmed = new Bitmap(10, 30);
        Rect full = new Rect(0, 0, 10, 20);
        PdfSectionPainter.draw(new Canvas(trimmed), padded, full, new Rect(0, 0, 10, 30), manual, paper);
        equal(header, trimmed.getPixel(2, 0), "manual header trim keeps horizontal position");
        equal(footer, trimmed.getPixel(7, 29), "manual footer trim keeps horizontal position");
        equal(body, trimmed.getPixel(4, 15), "manual trims preserve body");
        Bitmap untrimmed = new Bitmap(10, 30);
        PdfSectionPainter.draw(new Canvas(untrimmed), padded, full, new Rect(0, 0, 10, 30), new PdfPageSections.Settings(true, .25f, .25f), paper);
        equal(paper, untrimmed.getPixel(2, 0), "zero header trim retains original padding");
        equal(header, untrimmed.getPixel(2, 2), "zero header trim retains original content");
        equal(footer, untrimmed.getPixel(7, 27), "zero footer trim retains original content");
        Bitmap allBlank = new Bitmap(10, 20); allBlank.eraseColor(paper);
        for (int y = 5; y < 15; y++) for (int x = 0; x < 10; x++) allBlank.setPixel(x, y, body);
        Bitmap blankResult = new Bitmap(10, 30);
        PdfSectionPainter.draw(new Canvas(blankResult), allBlank, full, new Rect(0, 0, 10, 30), manual, paper);
        equal(paper, blankResult.getPixel(0, 0), "empty header"); equal(paper, blankResult.getPixel(0, 29), "empty footer");
        equal(body, blankResult.getPixel(0, 15), "empty sections do not alter body");
        Bitmap offset = new Bitmap(18, 24); offset.eraseColor(0xff123456);
        for (int y = 2; y < 22; y++) for (int x = 4; x < 14; x++) offset.setPixel(x, y, paper);
        for (int y = 7; y < 17; y++) for (int x = 4; x < 14; x++) offset.setPixel(x, y, body);
        offset.setPixel(6, 4, header); offset.setPixel(11, 19, footer);
        Bitmap offsetResult = new Bitmap(10, 30);
        PdfSectionPainter.draw(new Canvas(offsetResult), offset, new Rect(4, 2, 14, 22), new Rect(0, 0, 10, 30), manual, paper);
        equal(header, offsetResult.getPixel(2, 0), "manual trim cropped source offset header");
        equal(footer, offsetResult.getPixel(7, 29), "manual trim cropped source offset footer");
        System.out.println("PASS PDF section painter: cropped slices, edge alignment, no lost rows and paper-colored gaps");
    }
    private static void equal(int expected, int actual, String where) {
        if (expected != actual) throw new AssertionError(where + ": " + Integer.toHexString(expected) + " != " + Integer.toHexString(actual));
    }
}
