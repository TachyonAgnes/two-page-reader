// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.RectF;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class PdfTextSelectionTests {
    private static final RectF PAGE = new RectF(0, 0, 150, 42);

    public static void main(String[] args) {
        expect("RIGHT RIGHT", 1, Arrays.asList(glyph("RIGHT", 5, 30), glyph("RIGHT", 36, 61)), PAGE);
        expect("wide", 1, Arrays.asList(glyph("w", 5, 11), glyph("i", 13, 15),
                glyph("d", 17, 22), glyph("e", 24, 29)), PAGE);
        expect("第十四页", 1, Arrays.asList(glyph("第", 5, 13), glyph("十", 17, 25),
                glyph("四", 29, 37), glyph("页", 41, 49)), PAGE);
        expect("Café 5", 1, Arrays.asList(glyph("Café", 5, 22), glyph("5", 26, 30)), PAGE);
        expect("one two", 1, Arrays.asList(glyph("one", 5, 18), glyph("two", 23, 35),
                new PdfTextSelection.Glyph(" ", new RectF(19, 19, 22, 20))), PAGE);
        expect("one\u00a0two", 1, Arrays.asList(glyph("one\u00a0", 5, 18), glyph("two", 23, 35)), PAGE);
        expect("LEFT RIGHT", 2, Arrays.asList(glyph("LEFT", 5, 23), glyph("RIGHT", 94, 118)), PAGE);
        expect("RIGHT RIGHT", 1, Arrays.asList(glyph("LEFT", 5, 23), glyph("RIGHT", 94, 118),
                glyph("RIGHT", 123, 147)), new RectF(90, 0, 150, 42));
        System.out.println("PASS PDF excerpt spacing, explicit spaces, CJK, and column bounds");
    }

    private static PdfTextSelection.Glyph glyph(String text, float left, float right) {
        return new PdfTextSelection.Glyph(text, new RectF(left, 10, right, 20));
    }

    private static void expect(String text, int segments, List<PdfTextSelection.Glyph> glyphs, RectF visible) {
        List<RectF> stroke = Collections.singletonList(new RectF(0, 13, 150, 16));
        PdfTextSelection.Result actual = PdfTextSelection.select(glyphs, stroke, Collections.singletonList(visible));
        if (!text.equals(actual.text) || actual.lines.size() != segments) {
            throw new AssertionError("Expected [" + text + "] with " + segments + " underline segment(s), found ["
                    + actual.text + "] with " + actual.lines.size());
        }
    }
}
