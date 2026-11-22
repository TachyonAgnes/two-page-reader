// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Normalized body and actual content bounds within a rendered page bitmap. */
final class PageBody {
    static final PageBody FULL = new PageBody(0, 1);
    final float top, bottom;
    final float contentLeft, contentRight, readingTop, readingBottom;
    float paperTop() { return top > 0 || bottom < 1 ? 0 : readingTop; }
    float paperBottom() { return top > 0 || bottom < 1 ? 1 : readingBottom; }
    PageBody(float top, float bottom) {
        this(top, bottom, 0, 1, top, bottom);
    }
    PageBody(float top, float bottom, float contentLeft, float contentRight, float readingTop, float readingBottom) {
        if (!Float.isFinite(top) || !Float.isFinite(bottom) || top < 0 || bottom > 1 || bottom < top)
            throw new IllegalArgumentException("Invalid body bounds");
        if (!Float.isFinite(contentLeft) || !Float.isFinite(contentRight) || contentLeft < 0 || contentRight > 1 || contentRight <= contentLeft ||
                !Float.isFinite(readingTop) || !Float.isFinite(readingBottom) || readingTop < 0 || readingBottom > 1 || readingBottom < readingTop)
            throw new IllegalArgumentException("Invalid content bounds");
        this.top = top; this.bottom = bottom;
        this.contentLeft = contentLeft; this.contentRight = contentRight; this.readingTop = readingTop; this.readingBottom = readingBottom;
    }
}
