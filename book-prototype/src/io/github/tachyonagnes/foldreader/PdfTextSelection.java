// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.RectF;
import android.graphics.pdf.PdfRenderer;
import android.graphics.pdf.content.PdfPageTextContent;
import android.graphics.pdf.models.selection.PageSelection;
import android.graphics.pdf.models.selection.SelectionBoundary;
import android.os.Build;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Extract individual character boxes, then select spatially rather than by PDF text-stream order. */
final class PdfTextSelection {
    private static final float LATIN_WORD_GAP_RATIO = .30f;

    static final class Glyph {
        final String text; final RectF box;
        Glyph(String text, RectF box) { this.text = text; this.box = box; }
    }
    static final class Result {
        final String text; final List<RectF> lines;
        Result(String text, List<RectF> lines) { this.text = text; this.lines = lines; }
    }
    private static final class Row {
        final ArrayList<Glyph> glyphs = new ArrayList<>();
        float baseline, height;
        Row(Glyph first) { baseline = first.box.bottom; height = Math.max(1, first.box.height()); glyphs.add(first); }
        boolean accepts(Glyph g) { return Math.abs(g.box.bottom - baseline) <= Math.max(height, g.box.height()) * .55f + 1; }
        void add(Glyph g) { glyphs.add(g); height = Math.max(height, g.box.height()); baseline = Math.max(baseline, g.box.bottom); }
    }
    static List<Glyph> extract(PdfRenderer.Page page, BooleanSupplier active) {
        if (Build.VERSION.SDK_INT < 35) return Collections.emptyList();
        int length = 0;
        for (PdfPageTextContent content : page.getTextContents()) length += content.getText().length();
        ArrayList<Glyph> glyphs = new ArrayList<>();
        // Android's stream boundaries are inclusive/exclusive. A single-index selection yields
        // actual PDFium character geometry, including an embedded OCR text layer if one exists.
        for (int i = 0; i < length && active.getAsBoolean(); i++) {
            PageSelection selection = page.selectContent(new SelectionBoundary(i), new SelectionBoundary(i + 1));
            if (selection == null) continue;
            for (PdfPageTextContent content : selection.getSelectedTextContents()) {
                String text = content.getText();
                if (text == null || text.isEmpty()) continue;
                for (RectF box : content.getBounds()) {
                    if (box.width() > 0 && box.height() > 0) glyphs.add(new Glyph(text, new RectF(box)));
                }
            }
        }
        return glyphs;
    }
    static Result select(List<Glyph> glyphs, List<RectF> regions, List<RectF> visibleRegions) {
        ArrayList<Row> rows = new ArrayList<>();
        ArrayList<Glyph> spaces = new ArrayList<>();
        for (Glyph glyph : glyphs) {
            float x = glyph.box.centerX(), y = glyph.box.centerY(); boolean visible = false;
            for (RectF region : visibleRegions) if (region.contains(x, y)) { visible = true; break; }
            if (!visible) continue;
            if (glyph.text.trim().isEmpty()) { spaces.add(glyph); continue; }
            boolean touched = false;
            for (RectF region : regions) if (RectF.intersects(region, glyph.box)) { touched = true; break; }
            if (!touched) continue;
            Row match = null;
            for (Row row : rows) if (row.accepts(glyph)) { match = row; break; }
            if (match == null) rows.add(new Row(glyph)); else match.add(glyph);
        }
        // PDFium gives spaces a one-pixel-high baseline box. Recover spaces between selected
        // glyphs on the same row even when the user's stroke crosses the middle of the letters.
        for (Glyph space : spaces) for (Row row : rows) {
            if (!row.accepts(space)) continue;
            float left = Float.MAX_VALUE, right = -Float.MAX_VALUE;
            for (Glyph glyph : row.glyphs) { left = Math.min(left, glyph.box.left); right = Math.max(right, glyph.box.right); }
            if (space.box.centerX() > left && space.box.centerX() < right) { row.add(space); break; }
        }
        rows.sort(Comparator.comparingDouble(row -> row.baseline));
        StringBuilder text = new StringBuilder(); ArrayList<RectF> lines = new ArrayList<>();
        for (Row row : rows) {
            row.glyphs.sort(Comparator.comparingDouble(glyph -> glyph.box.left));
            StringBuilder line = new StringBuilder();
            RectF segment = null;
            Glyph previous = null;
            for (Glyph glyph : row.glyphs) {
                if (previous != null) {
                    float gap = glyph.box.left - previous.box.right;
                    boolean newSegment = gap > row.height * 1.5f;
                    if (newSegment) {
                        lines.add(segment);
                        segment = null;
                    }
                    int before = previous.text.codePointBefore(previous.text.length());
                    int after = glyph.text.codePointAt(0);
                    // Some PDFs position words with offsets and supply no whitespace glyph.
                    float glyphHeight = Math.max(previous.box.height(), glyph.box.height());
                    boolean wordGap = gap >= glyphHeight * LATIN_WORD_GAP_RATIO
                            && isLatinWordCharacter(before) && isLatinWordCharacter(after);
                    if ((newSegment || wordGap) && !isSpace(before) && !isSpace(after)) line.append(' ');
                }
                if (segment == null) segment = new RectF(glyph.box); else segment.union(glyph.box);
                previous = glyph;
                line.append(glyph.text);
            }
            if (segment != null) lines.add(segment);
            String value = line.toString().trim();
            if (!value.isEmpty()) { if (text.length() > 0) text.append('\n'); text.append(value); }
        }
        return new Result(text.toString(), lines);
    }

    private static boolean isLatinWordCharacter(int codePoint) {
        return codePoint >= '0' && codePoint <= '9'
                || Character.isLetter(codePoint) && Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN;
    }

    private static boolean isSpace(int codePoint) {
        return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
    }
}
