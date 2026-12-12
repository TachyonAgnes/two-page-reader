// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** The rectangle of book pixels copied to the display, in reader coordinates. */
final class MagnifierTarget {
    final float left, top, width, height;
    MagnifierTarget(float left, float top, float width, float height) {
        this.left = left; this.top = top; this.width = width; this.height = height;
    }
    float right() { return left + width; }
    float bottom() { return top + height; }
    float centerX() { return left + width / 2f; }
    float centerY() { return top + height / 2f; }
    boolean atSide(boolean right, float bookLeft, float bookWidth) {
        return right ? right() >= bookLeft + bookWidth - 1 : left <= bookLeft + 1;
    }
    static MagnifierTarget atCenter(float x, float y, float width, float height) {
        return new MagnifierTarget(x - width / 2f, y - height / 2f, width, height);
    }
    MagnifierTarget inside(float x, float y, float w, float h) {
        return new MagnifierTarget(Math.max(x, Math.min(left, x + w - width)),
                Math.max(y, Math.min(top, y + h - height)), width, height);
    }
    MagnifierTarget inside(MagnifierTarget bounds) {
        return inside(bounds.left, bounds.top, bounds.width, bounds.height);
    }
    float minimumZoom(float desired, float displayWidth, float displayHeight) {
        return Math.max(desired, Math.max(displayWidth / width, displayHeight / height));
    }
    MagnifierTarget insideReadingArea(float x, float y, float w, float h, int spreadSide) {
        if (spreadSide == 0) return inside(x, y, w, h);
        float slot = w / 2f;
        return inside(x + (spreadSide > 0 ? slot : 0), y, slot, h);
    }
    static int spreadSide(int leftPage, int rightPage, int preferred, float targetX, float spine) {
        if (rightPage < 0) return -1;
        if (leftPage < 0) return 1;
        if (preferred != 0) return preferred;
        return targetX < spine ? -1 : 1;
    }
    /** A finger can cross the spine and reach either end of the paper, including separated headers and footers. */
    MagnifierTarget insidePages(float x, float y, float w, float h, float leafW, float leafH, boolean single,
                                int leftPage, int rightPage, PageBody leftBody, PageBody rightBody) {
        if (leftPage < 0 && rightPage < 0) return inside(x, y, w, h);
        float spine = x + w / 2f, leafTop = y + (h - leafH) / 2f;
        float leftOrigin = single ? spine - leafW / 2 : spine - leafW;
        boolean hasRight = !single && rightPage >= 0;
        PageBody first = leftPage >= 0 ? leftBody : rightBody, last = hasRight ? rightBody : leftBody;
        float paperLeft = (leftPage >= 0 ? leftOrigin : spine) + first.contentLeft * leafW;
        float paperRight = (hasRight ? spine : leftOrigin) + last.contentRight * leafW;
        float sampleLeft = fitSample(left, width, paperLeft, paperRight);
        if (hasRight && sampleLeft >= spine) first = last;
        if (hasRight && sampleLeft + width <= spine) last = first;
        float paperTop = leafTop + leafH * Math.min(first.paperTop(), last.paperTop());
        float paperBottom = leafTop + leafH * Math.max(first.paperBottom(), last.paperBottom());
        return new MagnifierTarget(sampleLeft, fitSample(top, height, paperTop, paperBottom), width, height).inside(x, y, w, h);
    }
    private static float fitSample(float position, float size, float start, float end) {
        // When the window exceeds the paper, keep all of that dimension visible.
        return Math.max(Math.min(start, end - size), Math.min(position, Math.max(start, end - size)));
    }
    /** Actual retained PDF page, excluding the generated padding around its raster. */
    static float[] singleContentBounds(float left, float top, float width, float height,
                                       float leafWidth, float leafHeight, PageBody body) {
        PageBody content = body == null ? PageBody.FULL : body;
        float pageWidth = Math.max(1, leafWidth), pageHeight = Math.max(1, leafHeight);
        float pageLeft = left + (width - pageWidth) / 2f, pageTop = top + (height - pageHeight) / 2f;
        return new float[] {pageLeft + pageWidth * content.contentLeft, pageTop + pageHeight * content.readingTop,
                pageLeft + pageWidth * content.contentRight, pageTop + pageHeight * content.readingBottom};
    }
    /** The visible paper, including any separately rendered header and footer. */
    static MagnifierTarget visibleSinglePaper(float x, float y, float w, float h,
                                              float leafW, float leafH, PageBody body) {
        PageBody content = body == null ? PageBody.FULL : body;
        float[] bounds = singleContentBounds(x, y, w, h, leafW, leafH, content);
        float pageHeight = Math.max(1, leafH), pageTop = y + (h - pageHeight) / 2f;
        float l = Math.max(x, bounds[0]), r = Math.min(x + w, bounds[2]);
        float t = Math.max(y, pageTop + pageHeight * content.paperTop());
        float b = Math.min(y + h, pageTop + pageHeight * content.paperBottom());
        return l < r && t < b ? new MagnifierTarget(l, t, r - l, b - t) : null;
    }
    /** Left/top when advancing; right/bottom when returning. */
    static MagnifierTarget singleSide(float[] content, boolean right, boolean start, float sampleWidth, float sampleHeight,
                                      float bookTop, float bookHeight) {
        float x = right ? content[2] - sampleWidth : content[0];
        float y = start ? content[1] : content[3] - sampleHeight;
        y = Math.max(bookTop, Math.min(y, bookTop + bookHeight - sampleHeight));
        return new MagnifierTarget(x, y, sampleWidth, sampleHeight);
    }
    static boolean usesLeft(int direction, boolean single, int leftPage, int rightPage) {
        return single || (direction > 0 ? leftPage >= 0 : rightPage < 0);
    }
    /** Top of a sample whose leading or trailing edge meets the rendered body. */
    static float bodyEdge(boolean start, float top, float height, float leafHeight, float sampleHeight, PageBody body) {
        float pageHeight = Math.max(0, leafHeight);
        float pageTop = top + (height - pageHeight) / 2f;
        PageBody section = body == null ? PageBody.FULL : body;
        float y = start ? pageTop + pageHeight * section.top : pageTop + pageHeight * section.bottom - sampleHeight;
        return Math.max(top, Math.min(top + height - sampleHeight, y));
    }
    /** Outward flicks turn pages from either leaf, independently of vertical position. */
    boolean atTurnSide(int direction, boolean single, int leftPage, int rightPage, float bookLeft, float bookWidth) {
        if (direction != -1 && direction != 1 || bookWidth <= 0) return false;
        float mid = bookLeft + bookWidth / 2f;
        if (direction < 0) return leftPage >= 0 && centerX() <= mid;
        return (single ? leftPage >= 0 : rightPage >= 0) && centerX() >= mid;
    }
    static MagnifierTarget afterTurn(int direction, boolean single, int leftPage, int rightPage,
                             float left, float top, float width, float height, float leafWidth, float leafHeight,
                             float sampleWidth, float sampleHeight, PageBody body) {
        if (direction == 0 || (leftPage < 0 && rightPage < 0)) return null;
        boolean useLeft = usesLeft(direction, single, leftPage, rightPage);
        float slotWidth = single ? width : width / 2f;
        float slotLeft = left + (single || useLeft ? 0 : width / 2f);
        float pageWidth = Math.min(slotWidth, Math.max(0, leafWidth));
        float pageLeft = single ? left + (width - pageWidth) / 2f :
                useLeft ? slotLeft + slotWidth - pageWidth : slotLeft;
        float x = direction > 0 ? pageLeft : pageLeft + pageWidth - sampleWidth;
        float y = bodyEdge(direction > 0, top, height, leafHeight, sampleHeight, body);
        MagnifierTarget target = new MagnifierTarget(x, y, sampleWidth, sampleHeight);
        // A fixed viewport is one slot wide. A wider floating lens may span the spine.
        return sampleWidth <= slotWidth ? target.inside(slotLeft, top, slotWidth, height)
                : target.inside(left, top, width, height);
    }
}
