// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;

/** Immutable character geometry for one layout; stored selections use document offsets. */
final class ReflowDetail {
    static final class Glyph {
        final int start, end, line; final String text; final RectF box;
        Glyph(int start, int end, int line, String text, RectF box) {
            this.start = start; this.end = end; this.line = line; this.text = text; this.box = box;
        }
    }
    final int width, height; final List<Glyph> glyphs;
    ReflowDetail(int width, int height, List<Glyph> glyphs) { this.width = width; this.height = height; this.glyphs = glyphs; }
    List<RectF> pageRegions(RectF visible, RectF leaf) {
        ArrayList<RectF> result = new ArrayList<>(); RectF clipped = new RectF(visible);
        if (leaf.width() <= 0 || leaf.height() <= 0 || !clipped.intersect(leaf)) return result;
        result.add(new RectF((clipped.left - leaf.left) * width / leaf.width(), (clipped.top - leaf.top) * height / leaf.height(),
                (clipped.right - leaf.left) * width / leaf.width(), (clipped.bottom - leaf.top) * height / leaf.height()));
        return result;
    }
    AnnotationStore.Mark select(int page, List<RectF> touched, List<RectF> visible) {
        StringBuilder text = new StringBuilder(); ArrayList<int[]> ranges = new ArrayList<>(); int previousLine = -1;
        for (Glyph glyph : glyphs) {
            boolean inView = false, hit = false;
            for (RectF r : visible) if (r.contains(glyph.box.centerX(), glyph.box.centerY())) { inView = true; break; }
            if (!inView) continue;
            for (RectF r : touched) if (RectF.intersects(r, glyph.box)) { hit = true; break; }
            if (!hit) continue;
            if (previousLine >= 0 && previousLine != glyph.line) text.append('\n');
            previousLine = glyph.line; text.append(glyph.text);
            if (!ranges.isEmpty() && ranges.get(ranges.size() - 1)[1] == glyph.start) ranges.get(ranges.size() - 1)[1] = glyph.end;
            else ranges.add(new int[] {glyph.start, glyph.end});
        }
        if (text.toString().trim().isEmpty()) return null;
        AnnotationStore.Mark mark = new AnnotationStore.Mark(page, text.toString().trim(), "", new ArrayList<>());
        mark.reflow = true; mark.ranges = ranges; return mark;
    }
    List<RectF> markRects(List<int[]> ranges, RectF leaf) {
        ArrayList<RectF> result = new ArrayList<>(); RectF current = null; int previousLine = -1, previousEnd = -1;
        if (glyphs.isEmpty() || ranges.isEmpty() || ranges.get(0)[0] >= glyphs.get(glyphs.size() - 1).end ||
                ranges.get(ranges.size() - 1)[1] <= glyphs.get(0).start) return result;
        for (Glyph glyph : glyphs) {
            boolean selected = false;
            for (int[] range : ranges) if (glyph.start < range[1] && glyph.end > range[0]) { selected = true; break; }
            if (!selected) continue;
            RectF r = new RectF(leaf.left + glyph.box.left * leaf.width() / width, leaf.top + glyph.box.top * leaf.height() / height,
                    leaf.left + glyph.box.right * leaf.width() / width, leaf.top + glyph.box.bottom * leaf.height() / height);
            if (current == null || glyph.line != previousLine || glyph.start != previousEnd) {
                current = r; result.add(current);
            } else current.union(r);
            previousLine = glyph.line; previousEnd = glyph.end;
        }
        return result;
    }
}
