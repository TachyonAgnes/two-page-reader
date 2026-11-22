// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import io.github.tachyonagnes.foldreader.prototype.R;

/** An edge-mounted divider grip and an independently positioned reading trackball. */
final class FixedSplitControls extends FrameLayout {
    static final float DIVIDER_DP = 2.5f;
    private final ReaderUi ui;
    private final ReaderMagnifier reader;
    private final SharedPreferences preferences;
    private final MagnifierHandle divider;
    private final Grip navigator;
    private final ImageButton closeButton;
    private int safeLeft, safeTop, safeRight, safeBottom;
    private float seamTop, gripX, gripY;
    private boolean sideDivider;
    private boolean loadedGrip;
    private int screenProfile;
    private boolean atTop;
    private int leftPaper, rightPaper;
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path edge = new Path(), corners = new Path();

    FixedSplitControls(ReaderUi ui, ReaderMagnifier reader, SharedPreferences preferences, Runnable close) {
        super(ui.context); this.ui = ui; this.reader = reader; this.preferences = preferences;
        setWillNotDraw(false); setClickable(false);
        divider = new MagnifierHandle(ui, reader, false); navigator = new Grip();
        closeButton = ui.lensIcon("close", "关闭放大区", MagnifierHandle.HEIGHT_DP, 12);
        closeButton.setOnClickListener(view -> close.run());
        addView(divider); addView(closeButton); addView(navigator);
        navigator.setContentDescription("阅读圆柄，按住轻推持续移动，向外拨动并松手翻页，双页模式向内拨动并松手切换书页，双击后拖动可移位");
    }
    void setPaper(int left, int right) { leftPaper = left; rightPaper = right; invalidate(); }
    void stopReading() { navigator.trackball.stop(); }
    void resizeGrip() { navigator.trackball.stop(); requestLayout(); navigator.invalidate(); }
    void startGripPlacement() { navigator.trackball.stop(); navigator.trackball.togglePlacement(); }
    void setDivider(float y, boolean top, int left, int insetTop, int right, int bottom) {
        if (!sideDivider && seamTop == y && atTop == top && left == safeLeft && insetTop == safeTop && right == safeRight && bottom == safeBottom) return;
        sideDivider = false;
        seamTop = y; atTop = top; safeLeft = left; safeTop = insetTop; safeRight = right; safeBottom = bottom;
        divider.setSide(false);
        positionGrips(); invalidate();
    }
    void setSideDivider(float x, int left, int insetTop, int right, int bottom) {
        if (sideDivider && seamTop == x && left == safeLeft && insetTop == safeTop && right == safeRight && bottom == safeBottom) return;
        sideDivider = true; seamTop = x; safeLeft = left; safeTop = insetTop; safeRight = right; safeBottom = bottom;
        divider.setSide(true);
        positionGrips(); invalidate();
    }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        int hit = Math.max(1, Math.min(ui.dp(Math.max(48, LensSizePreferences.trackballSize(preferences) + 8)), Math.min(width, height)));
        int spec = MeasureSpec.makeMeasureSpec(hit, MeasureSpec.EXACTLY);
        navigator.measure(spec, spec);
        int closeHit = Math.max(1, Math.min(ui.dp(48), Math.min(width, height)));
        int closeSpec = MeasureSpec.makeMeasureSpec(closeHit, MeasureSpec.EXACTLY);
        divider.measure(closeSpec, closeSpec); closeButton.measure(closeSpec, closeSpec);
        setMeasuredDimension(width, height);
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int hit = divider.getMeasuredWidth();
        divider.layout(0, 0, hit, hit); navigator.layout(0, 0, navigator.getMeasuredWidth(), navigator.getMeasuredHeight());
        closeButton.layout(0, 0, closeButton.getMeasuredWidth(), closeButton.getMeasuredHeight()); positionGrips();
    }
    private void positionGrips() {
        if (getWidth() < 1 || navigator.getWidth() < 1) return;
        int profile = SplitViewport.screenProfile(getWidth(), getHeight());
        if (!loadedGrip || profile != screenProfile) {
            screenProfile = profile; loadedGrip = true;
            gripX = LensSizePreferences.profileGripFraction(preferences, profile, true);
            gripY = LensSizePreferences.profileGripFraction(preferences, profile, false);
        }
        if (navigator.trackball.isPlacing()) positionDivider();
        else moveGrip(safeLeft + gripX * rangeX(), safeTop + gripY * rangeY());
    }
    private int rangeX() { return Math.max(0, getWidth() - safeLeft - safeRight - navigator.getWidth()); }
    private int rangeY() { return Math.max(0, getHeight() - safeTop - safeBottom - navigator.getHeight()); }
    void moveGrip(float x, float y) {
        navigator.setTranslationX(Math.max(safeLeft, Math.min(safeLeft + rangeX(), x)));
        navigator.setTranslationY(Math.max(safeTop, Math.min(safeTop + rangeY(), y)));
        positionDivider();
    }
    private void positionDivider() {
        int hit = divider.getWidth(), closeHit = closeButton.getWidth(), gap = ui.dp(4);
        if (sideDivider) {
            float left = Math.max(safeLeft, Math.min(seamTop - (hit - ui.dp(DIVIDER_DP)) / 2f, getWidth() - safeRight - hit));
            float top = (getHeight() - hit) / 2f;
            float ballY = navigator.getTranslationY(), ballX = navigator.getTranslationX();
            if (left < ballX + navigator.getWidth() && left + hit > ballX &&
                    top < ballY + navigator.getHeight() && top + hit + gap + closeHit > ballY)
                top = ballY - hit - gap - closeHit >= safeTop ? ballY - hit - gap - closeHit : ballY + navigator.getHeight() + gap;
            top = Math.max(safeTop, Math.min(top, getHeight() - safeBottom - hit - gap - closeHit));
            divider.setTranslationX(left); divider.setTranslationY(top);
            closeButton.setTranslationX(left); closeButton.setTranslationY(top + hit + gap);
            return;
        }
        float left = (getWidth() - hit) / 2f, top = seamTop - (hit - ui.dp(DIVIDER_DP)) / 2f;
        float ball = navigator.getTranslationX(), pairWidth = hit + gap + closeHit;
        float maxLeft = Math.max(safeLeft, getWidth() - safeRight - pairWidth);
        left = Math.max(safeLeft, Math.min(left, maxLeft));
        if (top < navigator.getTranslationY() + navigator.getHeight() && top + hit > navigator.getTranslationY() && left < ball + navigator.getWidth() && left + pairWidth > ball) {
            float before = ball - pairWidth - gap, after = ball + navigator.getWidth() + gap;
            left = before >= safeLeft ? before : Math.min(maxLeft, after);
        }
        divider.setTranslationX(left);
        divider.setTranslationY(top);
        closeButton.setTranslationX(Math.min(getWidth() - safeRight - closeHit, left + hit + gap));
        closeButton.setTranslationY(Math.max(safeTop, Math.min(top + (hit - closeHit) / 2f, getHeight() - safeBottom - closeHit)));
    }
    void saveGrip() {
        if (rangeX() > 0) gripX = (navigator.getTranslationX() - safeLeft) / rangeX();
        if (rangeY() > 0) gripY = (navigator.getTranslationY() - safeTop) / rangeY();
        LensSizePreferences.saveProfileGrip(preferences, screenProfile, gripX, gripY);
    }
    void restoreGrip() { positionGrips(); }
    @Override protected void onDraw(Canvas canvas) {
        int width = getWidth(), thickness = ui.dp(DIVIDER_DP);
        if (sideDivider) {
            edgePaint.setColor((ui.outline & 0x00ffffff) | 0x99000000);
            edgePaint.setStyle(Paint.Style.STROKE); edgePaint.setStrokeWidth(thickness);
            canvas.drawLine(seamTop + thickness / 2f, 0, seamTop + thickness / 2f, getHeight(), edgePaint);
            return;
        }
        float half = thickness / 2f, radius = Math.min(ui.dp(14), width / 2f);
        canvas.save();
        canvas.translate(0, seamTop + half);
        if (atTop) canvas.scale(1, -1);
        edge.reset(); edge.moveTo(0, radius);
        edge.arcTo(0, 0, 2 * radius, 2 * radius, 180, 90, false);
        edge.lineTo(width - radius, 0);
        edge.arcTo(width - 2 * radius, 0, width, 2 * radius, 270, 90, false);
        corners.set(edge); corners.lineTo(width, -half); corners.lineTo(0, -half); corners.close();
        edgePaint.setStyle(Paint.Style.FILL);
        drawPaper(canvas, 0, width / 2f, half, leftPaper);
        drawPaper(canvas, width / 2f, width, half, rightPaper);
        edgePaint.setColor((ui.outline & 0x00ffffff) | 0x99000000);
        edgePaint.setStyle(Paint.Style.STROKE); edgePaint.setStrokeWidth(thickness);
        canvas.drawPath(edge, edgePaint);
        canvas.restore();
    }
    private void drawPaper(Canvas canvas, float left, float right, float half, int paper) {
        canvas.save(); canvas.clipRect(left, -half, right, getHeight() / 2f);
        edgePaint.setColor(paper); canvas.drawRect(left, -half, right, half, edgePaint);
        canvas.drawPath(corners, edgePaint); canvas.restore();
    }

    private final class Grip extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ReadingTrackball trackball;
        Grip() {
            super(ui.context); setFocusable(true);
            trackball = new ReadingTrackball(this, reader, FixedSplitControls.this);
        }
        @Override protected void onDetachedFromWindow() { trackball.stop(); super.onDetachedFromWindow(); }
        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused); if (!focused) trackball.stop();
        }
        @Override public boolean onTouchEvent(MotionEvent event) { return trackball.touch(event); }
        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            float x = getWidth() / 2f, y = getHeight() / 2f;
            float radius = Math.min(ui.dp(LensSizePreferences.trackballSize(preferences) / 2f), Math.max(1, x - ui.dp(2)));
            if (isPressed() || isFocused()) {
                paint.setColor((ui.primary & 0x00ffffff) | 0x35000000);
                canvas.drawCircle(x, y, radius + ui.dp(4), paint);
            }
            paint.setColor((ui.primary & 0x00ffffff) | 0xb0000000); canvas.drawCircle(x, y, radius, paint);
            paint.setColor((ui.surface & 0x00ffffff) | 0x99000000); canvas.drawCircle(x, y, radius - ui.dp(1.5f), paint);
            paint.setColor(ui.primary);
            if (trackball.isPlacing()) {
                float arm = ui.dp(6); paint.setStrokeWidth(ui.dp(2));
                canvas.drawLine(x - arm, y, x + arm, y, paint); canvas.drawLine(x, y - arm, x, y + arm, paint);
            } else canvas.drawCircle(x + trackball.knobX(), y + trackball.knobY(), ui.dp(3), paint);
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.reading_grip_place,
                    trackball.isPlacing() ? "固定阅读圆柄" : "移动阅读圆柄"));
            if (trackball.isPlacing()) {
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_up, "上移圆柄"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_down, "下移圆柄"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_left, "左移圆柄"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_right, "右移圆柄")); return;
            }
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_up, "向上阅读"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_down, "向下阅读"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_left, reader.freeTrackball() ? "向左移动" : "跳到左页正文末尾"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_right, reader.freeTrackball() ? "向右移动" : "跳到右页正文开头"));
        }
        private boolean step(int action) {
            if (action == R.id.reading_grip_place) { trackball.togglePlacement(); return true; }
            if (trackball.isPlacing()) {
                int dx = action == R.id.lens_target_left ? -1 : action == R.id.lens_target_right ? 1 : 0;
                int dy = action == R.id.lens_target_up ? -1 : action == R.id.lens_target_down ? 1 : 0;
                if (dx == 0 && dy == 0) return false;
                moveGrip(getTranslationX() + dx * ui.dp(24), getTranslationY() + dy * ui.dp(24)); return true;
            }
            if (action == R.id.lens_target_left || action == R.id.lens_target_right) {
                boolean right = action == R.id.lens_target_right;
                if (reader.freeTrackball()) reader.scrollSourceFree(ui.dp(right ? 32 : -32), 0);
                else reader.selectSourceSide(right);
                return true;
            }
            if (action != R.id.lens_target_up && action != R.id.lens_target_down) return false;
            int dy = ui.dp(action == R.id.lens_target_up ? -32 : 32);
            if (reader.freeTrackball()) reader.scrollSourceFree(0, dy);
            else reader.scrollSource(dy);
            return true;
        }
        @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
            return step(action) || super.performAccessibilityAction(action, arguments);
        }
        @Override public boolean onKeyDown(int key, KeyEvent event) {
            if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER) {
                if (event.getRepeatCount() == 0) trackball.togglePlacement(); return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_UP) return step(R.id.lens_target_up);
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) return step(R.id.lens_target_down);
            if (key == KeyEvent.KEYCODE_DPAD_LEFT) return step(R.id.lens_target_left);
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT) return step(R.id.lens_target_right);
            return super.onKeyDown(key, event);
        }
    }
}
