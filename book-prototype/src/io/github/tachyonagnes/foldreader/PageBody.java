// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Normalized top and bottom of the actual body in a rendered page bitmap. */
final class PageBody {
    static final PageBody FULL = new PageBody(0, 1);
    final float top, bottom;
    PageBody(float top, float bottom) {
        if (!Float.isFinite(top) || !Float.isFinite(bottom) || top < 0 || bottom > 1 || bottom < top)
            throw new IllegalArgumentException("Invalid body bounds");
        this.top = top; this.bottom = bottom;
    }
}
