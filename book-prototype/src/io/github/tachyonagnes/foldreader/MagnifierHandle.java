// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
    private final Path cornerStroke = new Path();
    private float cornerX, cornerY;
    private final LensResizeGesture gesture;
    private boolean side, docked;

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
    void setDocked() { docked = true; }
    void setSide(boolean value) {
        side = value;
        setContentDescription(corner ? Language.text("拖动右下角调整放大镜宽高") :
                side ? Language.text("放大镜模式，点按选择，左右拖动调整宽度") : Language.text("放大镜模式，点按选择，上下拖动调整高度"));
        invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) setPressed(true);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_UP) setPressed(false);
        return gesture.touch(event);
    }
    @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
    void setCornerAnchor(float x, float y) {
        if (x == cornerX && y == cornerY) return;
        cornerX = x; cornerY = y; invalidate();
    }
    @Override protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.translate(corner ? cornerX : getWidth() / 2f, corner ? cornerY : getHeight() / 2f);
        float density = getResources().getDisplayMetrics().density;
        canvas.scale(density, density);
        if (corner) {
            // A short inset contour follows the actual corner of the glass, even at a screen inset.
            cornerStroke.reset(); cornerStroke.moveTo(-21, -6); cornerStroke.lineTo(-15, -6);
            cornerStroke.quadTo(-6, -6, -6, -15); cornerStroke.lineTo(-6, -21);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(ui.surface); paint.setStrokeWidth(5); canvas.drawPath(cornerStroke, paint);
            paint.setColor(ui.primary); paint.setStrokeWidth(isPressed() || isFocused() ? 4 : 2.8f);
            canvas.drawPath(cornerStroke, paint); canvas.restore(); return;
        }

        float h = HEIGHT_DP / 2f, w = 14;
        if (docked) { w = 17; h = 11; }
        if (side) { float tmp = w; w = h; h = tmp; }
        float radius = docked ? 11 : 3;
        if (isPressed() || isFocused()) {
            paint.setColor((ui.primary & 0x00ffffff) | 0x40000000);
            canvas.drawRoundRect(-w - 3, -h - 3, w + 3, h + 3, radius + 2, radius + 2, paint);
        }
        paint.setColor(ui.primary);
        canvas.drawRoundRect(-w, -h, w, h, radius, radius, paint);
        paint.setColor(ui.onPrimary); paint.setStrokeWidth(1.5f); paint.setStrokeCap(Paint.Cap.ROUND);
        float line = docked ? 6.5f : side ? 4.5f : 7;
        if (docked && side) canvas.rotate(90);
        float gap = docked ? 4 : 3;
        for (int i = -1; i <= 1; i++) canvas.drawLine(-line, i * gap, line, i * gap, paint);
        canvas.restore();
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!corner) info.setClassName("android.widget.Button");
        if (corner || side) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_left, Language.text("缩窄放大区")));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_right, Language.text("加宽放大区")));
        }
        if (!side) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_up, Language.text("上移手柄")));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_down, Language.text("下移手柄")));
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
