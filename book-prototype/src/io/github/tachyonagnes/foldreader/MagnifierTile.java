// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** A region in the magnified page's pixel grid. Only the region is allocated. */
final class MagnifierTile {
    static final int EDGE = 384;
    final int page, pageWidth, pageHeight, left, top, width, height;

    MagnifierTile(int page, int pageWidth, int pageHeight, int left, int top) {
        if (page < 0 || left < 0 || top < 0 || left >= pageWidth || top >= pageHeight)
            throw new IllegalArgumentException("Invalid document tile");
        this.page = page; this.pageWidth = pageWidth; this.pageHeight = pageHeight;
        this.left = left; this.top = top;
        width = Math.min(EDGE, pageWidth - left); height = Math.min(EDGE, pageHeight - top);
    }
    @Override public int hashCode() {
        return (((page * 31 + pageWidth) * 31 + pageHeight) * 31 + left) * 31 + top;
    }
    @Override public boolean equals(Object value) {
        if (!(value instanceof MagnifierTile)) return false;
        MagnifierTile other = (MagnifierTile)value;
        return page == other.page && pageWidth == other.pageWidth && pageHeight == other.pageHeight
                && left == other.left && top == other.top;
    }
}
