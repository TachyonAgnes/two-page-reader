// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

/** Two equal columns on a spread. Stack before measuring so resize never changes a drag target mid-frame. */
final class ReadingToolsRow extends LinearLayout {
    private final ReaderUi ui;
    private final int minimumColumnDp;
    private final boolean navigation;

    ReadingToolsRow(ReaderUi ui, boolean navigation) {
        super(ui.context);
        this.ui = ui;
        this.navigation = navigation;
        minimumColumnDp = navigation ? (Language.isEnglish() ? 291 : 265) : (Language.isEnglish() ? 213 : 151);
        setGravity(Gravity.CENTER_VERTICAL);
        if (navigation) {
            setDividerDrawable(ui.rule(ui.rule, 1));
            setShowDividers(SHOW_DIVIDER_MIDDLE);
        }
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        float scale = Math.max(1, getResources().getConfiguration().fontScale);
        boolean stack = width < ui.dp(minimumColumnDp * 2 * scale + (navigation ? 1 : 14));
        int orientation = stack ? VERTICAL : HORIZONTAL;
        if (getOrientation() != orientation) setOrientation(orientation);
        // The PDF shortcut goes away for reflowable text. Keep the first-page toggle in its own column.
        setWeightSum(stack ? 0 : 2);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams p = (LayoutParams)child.getLayoutParams();
            p.width = stack ? LayoutParams.MATCH_PARENT : 0;
            p.height = LayoutParams.WRAP_CONTENT;
            p.weight = stack ? 0 : 1;
            p.leftMargin = !navigation && !stack && i > 0 ? ui.dp(14) : 0;
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
