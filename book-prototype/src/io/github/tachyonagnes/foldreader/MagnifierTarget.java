// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Selects the reading corner on a newly settled spread. */
final class MagnifierTarget {
    private MagnifierTarget() { }
    static float[] afterTurn(int direction, boolean single, int leftPage, int rightPage,
                             float left, float top, float width, float height, float leafWidth, float leafHeight,
                             float sampleWidth, float sampleHeight) {
        if (direction == 0 || (leftPage < 0 && rightPage < 0)) return null;
        boolean useLeft = single || (direction > 0 ? leftPage >= 0 : rightPage < 0);
        float slotWidth = single ? width : width / 2f;
        float slotLeft = left + (single || useLeft ? 0 : width / 2f);
        float pageWidth = Math.min(slotWidth, Math.max(0, leafWidth));
        float pageLeft = single ? left + (width - pageWidth) / 2f :
                useLeft ? slotLeft + slotWidth - pageWidth : slotLeft;
        float halfSampleWidth = Math.min(slotWidth, sampleWidth) / 2f;
        float wantedX = direction > 0 ? pageLeft + sampleWidth / 2f : pageLeft + pageWidth - sampleWidth / 2f;
        float x = Math.max(slotLeft + halfSampleWidth, Math.min(slotLeft + slotWidth - halfSampleWidth, wantedX));
        float pageHeight = Math.min(height, Math.max(0, leafHeight));
        float pageTop = top + (height - pageHeight) / 2f;
        float halfSampleHeight = Math.min(pageHeight, sampleHeight) / 2f;
        float y = pageTop + (direction > 0 ? halfSampleHeight : pageHeight - halfSampleHeight);
        return new float[] {x, y};
    }
}
