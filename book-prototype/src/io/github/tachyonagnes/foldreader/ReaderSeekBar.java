// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.SeekBar;

/** Native seek and accessibility semantics, with a typeset rule and vertical cursor. */
final class ReaderSeekBar extends SeekBar {
    private final ReaderUi ui;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean pages;

    ReaderSeekBar(ReaderUi ui, boolean pages) {
        super(ui.context);
        this.ui = ui;
        this.pages = pages;
        setSplitTrack(false);
        setTickMark(null);
        setProgressDrawable(new ColorDrawable(Color.TRANSPARENT));
        setThumbTintList(null);
        GradientDrawable cursor = ui.shape(ui.primary, 1);
        cursor.setSize(ui.dp(4), ui.dp(22));
        setThumb(cursor);
        setThumbOffset(cursor.getIntrinsicWidth() / 2);
        setPadding(ui.dp(10), 0, ui.dp(10), 0);
        setMinimumHeight(ui.dp(48));
        setBackground(null);
    }

    @Override protected synchronized void onDraw(Canvas canvas) {
        int left = getPaddingLeft(), right = getWidth() - getPaddingRight();
        if (right <= left) return;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        // Use the framework's rounded thumb position, including keyboard and animated changes.
        float x = left - getThumbOffset() + getThumb().getBounds().exactCenterX();
        float y = getHeight() / 2f;
        int half = Math.max(1, ui.dp(pages ? 1.25f : 1.5f));
        int ink = isEnabled() ? ui.primary : ui.outline;
        paint.setColor(ui.rule);
        canvas.drawRect(left, y - half, right, y + half, paint);
        paint.setColor(ink);
        canvas.drawRect(rtl ? x : left, y - half, rtl ? right : x, y + half, paint);
        if (pages && getMax() > getMin()) {
            // A short document gets a mark at each reachable page. Long PDFs have at most
            // 20 equal divisions regardless of page count, without snapping or changing max.
            int steps = Math.min(getMax() - getMin(), right - left >= ui.dp(200) ? 20 : 10);
            int major = steps == 20 ? 5 : steps == 10 ? 2 : steps;
            float top = y + ui.dp(5);
            paint.setStrokeWidth(Math.max(1, ui.dp(.8f)));
            for (int i = 0; i <= steps; i++) {
                float tick = left + Math.round((right - left) * i / (float)steps);
                boolean tall = i % major == 0;
                paint.setColor((rtl ? tick >= x : tick <= x) ? ink : tall ? ui.secondary : ui.outline);
                canvas.drawLine(tick, top, tick, top + ui.dp(tall ? 9 : 4), paint);
            }
        }
        if (isPressed() || isFocused()) {
            paint.setColor((ink & 0xffffff) | 0x24000000);
            canvas.drawCircle(x, y, ui.dp(10), paint);
        }
        getThumb().setAlpha(isEnabled() ? 255 : 110);
        super.onDraw(canvas);
    }
}
