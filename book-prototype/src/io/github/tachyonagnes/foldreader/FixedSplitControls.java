// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import io.github.tachyonagnes.foldreader.prototype.R;

/** Only the hairline takes up layout space. The grips have independent touch targets across it. */
final class FixedSplitControls extends FrameLayout {
    private final ReaderUi ui;
    private final ReaderMagnifier reader;
    private final Grip divider, navigator;
    private int safeLeft, safeRight;

    FixedSplitControls(ReaderUi ui, ReaderMagnifier reader, Runnable close) {
        super(ui.context); this.ui = ui; this.reader = reader;
        setWillNotDraw(false); setClickable(false);
        divider = new Grip(false); navigator = new Grip(true);
        addView(divider); addView(navigator);
        divider.setContentDescription("分隔方块，点按切换上下位置，拖动调整高度，长按关闭");
        divider.setOnClickListener(view -> reader.switchSplitEdge());
        divider.setOnLongClickListener(view -> { close.run(); return true; });
        navigator.setContentDescription("阅读圆柄，左右拖动切换取样书页，上下拖动移动阅读位置");
    }
    void setSafeSides(int left, int right) {
        if (left != safeLeft || right != safeRight) { safeLeft = left; safeRight = right; requestLayout(); }
    }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        int hit = Math.max(1, Math.min(height, (width - safeLeft - safeRight) / 2));
        int spec = MeasureSpec.makeMeasureSpec(hit, MeasureSpec.EXACTLY);
        divider.measure(spec, heightSpec); navigator.measure(spec, heightSpec);
        setMeasuredDimension(width, height);
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = getWidth(), height = getHeight(), hit = divider.getMeasuredWidth();
        int end = Math.max(safeLeft + 2 * hit, width - safeRight);
        int squareX = Math.max(safeLeft, Math.min((width - hit) / 2, end - 2 * hit));
        int circleX = Math.min(end - hit, Math.max(squareX + hit, Math.round(width * .75f - hit / 2f)));
        divider.layout(squareX, 0, squareX + hit, height); navigator.layout(circleX, 0, circleX + hit, height);
    }
    @Override protected void onDraw(Canvas canvas) {
        int top = (getHeight() - ui.dp(1)) / 2;
        canvas.save(); canvas.clipRect(0, top, getWidth(), top + ui.dp(1));
        canvas.drawColor((ui.outline & 0x00ffffff) | 0x69000000); canvas.restore();
    }

    private final class Grip extends View {
        private final boolean round;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final GestureDetector detector;
        private boolean dragging, horizontal, selectedSide, ignore;
        private float downX, downY, lastY;

        Grip(boolean round) {
            super(ui.context); this.round = round; setFocusable(true);
            detector = new GestureDetector(ui.context, new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onDown(MotionEvent event) { return true; }
                @Override public boolean onSingleTapUp(MotionEvent event) { if (!round) performClick(); return true; }
                @Override public void onLongPress(MotionEvent event) { if (!round && isPressed() && isShown() && isAttachedToWindow()) performLongClick(); }
                @Override public boolean onScroll(MotionEvent first, MotionEvent current, float distanceX, float distanceY) {
                    if (!dragging) {
                        dragging = true;
                        horizontal = Math.abs(current.getX() - downX) > Math.abs(current.getY() - downY);
                        if (!round && !horizontal) reader.beginSplitResize();
                    }
                    move(current.getX(), current.getY()); return true;
                }
            });
            detector.setIsLongpressEnabled(!round);
        }
        private void move(float x, float y) {
            if (!round) { if (!horizontal) reader.resizeSplit(y - downY); }
            else if (!horizontal) reader.scrollSource(y - lastY);
            else if (!selectedSide && Math.abs(x - downX) >= ui.dp(16)) {
                selectedSide = true; reader.selectSourceSide(x > downX);
            }
            lastY = y;
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                ignore = dragging = selectedSide = false;
                downX = event.getRawX(); lastY = downY = event.getRawY();
                setPressed(true); getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (ignore) return true;
            // The divider moves under the finger. Feed stable screen coordinates to the detector.
            MotionEvent raw = MotionEvent.obtain(event);
            raw.offsetLocation(event.getRawX() - event.getX(), event.getRawY() - event.getY());
            if (action == MotionEvent.ACTION_POINTER_DOWN) raw.setAction(MotionEvent.ACTION_CANCEL);
            int delivered = raw.getActionMasked();
            detector.onTouchEvent(raw);
            if (delivered == MotionEvent.ACTION_UP || delivered == MotionEvent.ACTION_CANCEL) {
                if (dragging) {
                    if (delivered == MotionEvent.ACTION_UP) move(raw.getX(), raw.getY());
                    if (!round && !horizontal) reader.endSplitResize(delivered == MotionEvent.ACTION_UP);
                }
                ignore = true; dragging = false; setPressed(false);
            }
            raw.recycle(); return true;
        }
        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            float x = getWidth() / 2f, y = getHeight() / 2f;
            float radius = ui.dp(round ? 10 : 6);
            if (isPressed() || isFocused()) {
                paint.setColor((ui.primary & 0x00ffffff) | 0x35000000);
                canvas.drawCircle(x, y, radius + ui.dp(4), paint);
            }
            if (round) {
                paint.setColor(ui.primary); canvas.drawCircle(x, y, radius, paint);
                paint.setColor(ui.surface); canvas.drawCircle(x, y, radius - ui.dp(1.5f), paint);
                paint.setColor(ui.primary); canvas.drawCircle(x, y, ui.dp(2), paint);
            } else {
                paint.setColor(ui.primary); float corner = ui.dp(2);
                canvas.drawRoundRect(x - radius, y - radius, x + radius, y + radius, corner, corner, paint);
            }
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_up, round ? "向上阅读" : "上移分隔线"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_down, round ? "向下阅读" : "下移分隔线"));
            if (round) {
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_left, "选取左页"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_right, "选取右页"));
            }
        }
        private boolean step(int action) {
            if (round && (action == R.id.lens_target_left || action == R.id.lens_target_right)) {
                reader.selectSourceSide(action == R.id.lens_target_right); return true;
            }
            if (action != R.id.lens_target_up && action != R.id.lens_target_down) return false;
            int dy = ui.dp(action == R.id.lens_target_up ? -32 : 32);
            if (round) reader.scrollSource(dy);
            else { reader.beginSplitResize(); reader.resizeSplit(dy); reader.endSplitResize(true); }
            return true;
        }
        @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
            return step(action) || super.performAccessibilityAction(action, arguments);
        }
        @Override public boolean onKeyDown(int key, KeyEvent event) {
            if (key == KeyEvent.KEYCODE_DPAD_UP) return step(R.id.lens_target_up);
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) return step(R.id.lens_target_down);
            if (round && key == KeyEvent.KEYCODE_DPAD_LEFT) return step(R.id.lens_target_left);
            if (round && key == KeyEvent.KEYCODE_DPAD_RIGHT) return step(R.id.lens_target_right);
            return super.onKeyDown(key, event);
        }
    }
}
