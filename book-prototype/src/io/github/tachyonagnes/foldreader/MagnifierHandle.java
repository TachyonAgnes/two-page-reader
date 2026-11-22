// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import io.github.tachyonagnes.foldreader.prototype.R;

/** The same edge grip selects placement on tap and resizes on drag. The floating corner resizes both axes. */
final class MagnifierHandle extends View {
    static final int HEIGHT_DP = 16;
    private final ReaderUi ui;
    private final ReaderMagnifier reader;
    private final boolean corner;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LensResizeGesture gesture;
    private boolean side;

    MagnifierHandle(ReaderUi ui, ReaderMagnifier reader, boolean corner) {
        super(ui.context);
        this.ui = ui; this.reader = reader; this.corner = corner;
        setFocusable(true); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        if (!corner) setOnClickListener(reader::showModeMenu);
        setSide(false);
        gesture = new LensResizeGesture(this, ViewConfiguration.get(ui.context).getScaledTouchSlop(), new LensResizeGesture.Target() {
            public void begin() { reader.beginResize(); }
            public void resize(float dx, float dy) { reader.resize(corner || side ? dx : 0, side ? 0 : dy, corner); }
            public void finish(boolean commit) { reader.endResize(commit); }
            public void click() { if (!corner) performClick(); }
        });
    }
    void setSide(boolean value) {
        side = value;
        setContentDescription(corner ? "拖动右下角调整放大镜宽高" :
                side ? "放大镜模式，点按选择，左右拖动调整宽度" : "放大镜模式，点按选择，上下拖动调整高度");
        invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) setPressed(true);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_UP) setPressed(false);
        return gesture.touch(event);
    }
    @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
    @Override protected void onDraw(Canvas canvas) {
        canvas.save(); canvas.translate(getWidth() / 2f, getHeight() / 2f);
        float density = getResources().getDisplayMetrics().density;
        canvas.scale(density, density);
        if (side) canvas.rotate(90);
        float h = HEIGHT_DP / 2f, w = corner ? h : 14;
        if (isPressed() || isFocused()) {
            paint.setColor((ui.primary & 0x00ffffff) | 0x40000000);
            canvas.drawRoundRect(-w - 3, -h - 3, w + 3, h + 3, 5, 5, paint);
        }
        paint.setColor(corner ? ui.tonal : ui.primary);
        canvas.drawRoundRect(-w, -h, w, h, corner ? 5 : 3, corner ? 5 : 3, paint);
        if (corner) {
            paint.setColor(ui.primary); paint.setStrokeWidth(1.8f); paint.setStrokeCap(Paint.Cap.ROUND);
            for (int start = -5; start <= 1; start += 3) canvas.drawLine(start, 5, 5, start, paint);
        }
        canvas.restore();
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!corner) info.setClassName("android.widget.Button");
        if (corner || side) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_left, "缩窄放大区"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_right, "加宽放大区"));
        }
        if (!side) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_up, "上移手柄"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_down, "下移手柄"));
        }
    }
    private boolean step(int x, int y) {
        if ((x != 0 && !corner && !side) || (y != 0 && side)) return false;
        reader.beginResize(); reader.resize(ui.dp(16) * x, ui.dp(16) * y, corner); reader.endResize(true); return true;
    }
    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == R.id.lens_target_left) return step(-1, 0);
        if (action == R.id.lens_target_right) return step(1, 0);
        if (action == R.id.lens_target_up) return step(0, -1);
        if (action == R.id.lens_target_down) return step(0, 1);
        return super.performAccessibilityAction(action, args);
    }
    @Override public boolean onKeyDown(int key, KeyEvent event) {
        if (key == KeyEvent.KEYCODE_DPAD_LEFT && (corner || side)) return step(-1, 0);
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT && (corner || side)) return step(1, 0);
        if (key == KeyEvent.KEYCODE_DPAD_UP && !side) return step(0, -1);
        if (key == KeyEvent.KEYCODE_DPAD_DOWN && !side) return step(0, 1);
        return super.onKeyDown(key, event);
    }
}
