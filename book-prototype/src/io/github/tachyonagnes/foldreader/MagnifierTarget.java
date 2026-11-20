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
    static boolean usesLeft(int direction, boolean single, int leftPage, int rightPage) {
        return single || (direction > 0 ? leftPage >= 0 : rightPage < 0);
    }
    /** Top of a sample whose leading or trailing edge meets the rendered body. */
    static float bodyEdge(boolean start, float top, float height, float leafHeight, float sampleHeight, PageBody body) {
        float pageHeight = Math.min(height, Math.max(0, leafHeight));
        float pageTop = top + (height - pageHeight) / 2f;
        PageBody section = body == null ? PageBody.FULL : body;
        float y = start ? pageTop + pageHeight * section.top : pageTop + pageHeight * section.bottom - sampleHeight;
        return Math.max(top, Math.min(top + height - sampleHeight, y));
    }
    /** Test the actual page and rendered body edges, including separated headers and footers. */
    boolean atReadingBoundary(int direction, boolean single, int leftPage, int rightPage,
                              float bookLeft, float bookTop, float bookWidth, float bookHeight,
                              float leafWidth, float leafHeight, PageBody leftBody, PageBody rightBody, float tolerance) {
        if (direction != -1 && direction != 1 || leftPage < 0 && rightPage < 0) return false;
        boolean right = !single && (direction > 0 ? rightPage >= 0 : leftPage < 0);
        float pageLeft = single ? bookLeft + (bookWidth - leafWidth) / 2f :
                right ? bookLeft + bookWidth / 2f : bookLeft + bookWidth / 2f - leafWidth;
        PageBody body = right ? rightBody : leftBody;
        float edge = bodyEdge(direction < 0, bookTop, bookHeight, leafHeight, height, body);
        float epsilon = Math.max(0, tolerance);
        return direction > 0 ? right() >= pageLeft + leafWidth - epsilon && top >= edge - epsilon :
                left <= pageLeft + epsilon && top <= edge + epsilon;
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
