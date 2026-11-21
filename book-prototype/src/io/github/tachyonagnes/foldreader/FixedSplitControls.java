// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.InsetDrawable;
import android.os.Bundle;
import android.view.GestureDetector;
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
    private static final float HANDLE_HEIGHT_DP = 16f, HANDLE_WIDTH_DP = 28f;
    private final ReaderUi ui;
    private final ReaderMagnifier reader;
    private final SharedPreferences preferences;
    private final Grip divider, navigator;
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
        divider = new Grip(false); navigator = new Grip(true);
        closeButton = ui.icon("close", "关闭放大区");
        // Keep the 48 dp touch target while matching the handle's visible height.
        closeButton.setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(18));
        closeButton.setBackground(new InsetDrawable(ui.toggleBackground(true), ui.dp((48 - HANDLE_HEIGHT_DP) / 2f)));
        closeButton.setOnClickListener(view -> close.run());
        addView(divider); addView(closeButton); addView(navigator);
        divider.setContentDescription("分隔拖拽柄，点按切换上下位置，拖动调整高度");
        divider.setOnClickListener(view -> reader.switchSplitEdge());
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
        divider.setVisibility(VISIBLE);
        divider.setContentDescription("分隔拖拽柄，点按切换上下位置，拖动调整高度");
        positionGrips(); invalidate();
    }
    void setSideDivider(float x, int left, int insetTop, int right, int bottom) {
        if (sideDivider && seamTop == x && left == safeLeft && insetTop == safeTop && right == safeRight && bottom == safeBottom) return;
        sideDivider = true; seamTop = x; safeLeft = left; safeTop = insetTop; safeRight = right; safeBottom = bottom;
        divider.setVisibility(INVISIBLE);
        positionGrips(); invalidate();
    }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        int hit = Math.max(1, Math.min(ui.dp(Math.max(48, LensSizePreferences.trackballSize(preferences) + 8)), Math.min(width, height)));
        int spec = MeasureSpec.makeMeasureSpec(hit, MeasureSpec.EXACTLY);
        divider.measure(spec, spec); navigator.measure(spec, spec);
        int closeHit = Math.max(1, Math.min(ui.dp(48), Math.min(width, height)));
        int closeSpec = MeasureSpec.makeMeasureSpec(closeHit, MeasureSpec.EXACTLY);
        closeButton.measure(closeSpec, closeSpec);
        setMeasuredDimension(width, height);
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int hit = divider.getMeasuredWidth();
        divider.layout(0, 0, hit, hit); navigator.layout(0, 0, hit, hit);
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
            float left = seamTop - (hit - ui.dp(DIVIDER_DP)) / 2f, top = (getHeight() - hit) / 2f;
            float closeLeft = Math.max(safeLeft, Math.min(seamTop + gap, getWidth() - safeRight - closeHit));
            if (Math.abs(closeLeft - navigator.getTranslationX()) < hit && Math.abs(top - navigator.getTranslationY()) < hit)
                top = navigator.getTranslationY() > top ? navigator.getTranslationY() - hit : navigator.getTranslationY() + hit;
            divider.setTranslationX(left);
            top = Math.max(safeTop, Math.min(top, getHeight() - safeBottom - hit));
            divider.setTranslationY(top);
            closeButton.setTranslationX(closeLeft); closeButton.setTranslationY(top + (hit - closeHit) / 2f);
            return;
        }
        float left = (getWidth() - hit) / 2f, top = seamTop - (hit - ui.dp(DIVIDER_DP)) / 2f;
        float ball = navigator.getTranslationX(), pairWidth = hit + gap + closeHit;
        float maxLeft = Math.max(safeLeft, getWidth() - safeRight - pairWidth);
        left = Math.max(safeLeft, Math.min(left, maxLeft));
        if (Math.abs(top - navigator.getTranslationY()) < hit && left < ball + hit && left + pairWidth > ball) {
            float before = ball - pairWidth - gap, after = ball + hit + gap;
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
        private final boolean round;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final GestureDetector detector;
        private final ReadingTrackball trackball;
        private boolean dragging, horizontal, ignore;
        private float downX, downY;

        Grip(boolean round) {
            super(ui.context); this.round = round; setFocusable(true);
            trackball = round ? new ReadingTrackball(this, reader, FixedSplitControls.this) : null;
            detector = round ? null : new GestureDetector(ui.context, new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onDown(MotionEvent event) { return true; }
                @Override public boolean onSingleTapUp(MotionEvent event) { if (!sideDivider) performClick(); return true; }
                @Override public boolean onScroll(MotionEvent first, MotionEvent current, float distanceX, float distanceY) {
                    if (sideDivider) return true;
                    if (!dragging) {
                        dragging = true;
                        horizontal = Math.abs(current.getX() - downX) > Math.abs(current.getY() - downY);
                        if (!horizontal) reader.beginSplitResize();
                    }
                    if (!horizontal) reader.resizeSplit(current.getY() - downY); return true;
                }
            });
        }
        @Override protected void onDetachedFromWindow() {
            if (round) trackball.stop();
            super.onDetachedFromWindow();
        }
        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            if (!focused && trackball != null) trackball.stop();
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (round) return trackball.touch(event);
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                ignore = dragging = false;
                downX = event.getRawX(); downY = event.getRawY();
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
                if (dragging && !horizontal) {
                    if (delivered == MotionEvent.ACTION_UP) reader.resizeSplit(raw.getY() - downY);
                    reader.endSplitResize(delivered == MotionEvent.ACTION_UP);
                }
                ignore = true; dragging = false; setPressed(false);
            }
            raw.recycle(); return true;
        }
        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            float x = getWidth() / 2f, y = getHeight() / 2f;
            float radius = round ? Math.min(ui.dp(LensSizePreferences.trackballSize(preferences) / 2f),
                    Math.max(1, getWidth() / 2f - ui.dp(2))) : ui.dp(HANDLE_HEIGHT_DP / 2f);
            if (isPressed() || isFocused()) {
                paint.setColor((ui.primary & 0x00ffffff) | 0x35000000);
                if (round) canvas.drawCircle(x, y, radius + ui.dp(4), paint);
                else canvas.drawRoundRect(x - ui.dp(HANDLE_WIDTH_DP / 2f + 4), y - radius - ui.dp(4),
                        x + ui.dp(HANDLE_WIDTH_DP / 2f + 4), y + radius + ui.dp(4), ui.dp(5), ui.dp(5), paint);
            }
            if (round) {
                paint.setColor((ui.primary & 0x00ffffff) | 0xb0000000); canvas.drawCircle(x, y, radius, paint);
                paint.setColor((ui.surface & 0x00ffffff) | 0x99000000); canvas.drawCircle(x, y, radius - ui.dp(1.5f), paint);
                paint.setColor(ui.primary);
                if (trackball.isPlacing()) {
                    float arm = ui.dp(6); paint.setStrokeWidth(ui.dp(2));
                    canvas.drawLine(x - arm, y, x + arm, y, paint); canvas.drawLine(x, y - arm, x, y + arm, paint);
                } else canvas.drawCircle(x + trackball.knobX(), y + trackball.knobY(), ui.dp(3), paint);
            } else {
                paint.setColor(ui.primary); float corner = ui.dp(3), halfWidth = ui.dp(HANDLE_WIDTH_DP / 2f);
                canvas.drawRoundRect(x - halfWidth, y - radius, x + halfWidth, y + radius, corner, corner, paint);
            }
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (round) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.reading_grip_place,
                    trackball.isPlacing() ? "固定阅读圆柄" : "移动阅读圆柄"));
            if (round && trackball.isPlacing()) {
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_up, "上移圆柄"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_down, "下移圆柄"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_left, "左移圆柄"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_right, "右移圆柄")); return;
            }
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_up, round ? "向上阅读" : "上移分隔线"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_down, round ? "向下阅读" : "下移分隔线"));
            if (round) {
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_left, reader.freeTrackball() ? "向左移动" : "跳到左页正文末尾"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_right, reader.freeTrackball() ? "向右移动" : "跳到右页正文开头"));
            }
        }
        private boolean step(int action) {
            if (round && action == R.id.reading_grip_place) { trackball.togglePlacement(); return true; }
            if (round && trackball.isPlacing()) {
                int dx = action == R.id.lens_target_left ? -1 : action == R.id.lens_target_right ? 1 : 0;
                int dy = action == R.id.lens_target_up ? -1 : action == R.id.lens_target_down ? 1 : 0;
                if (dx == 0 && dy == 0) return false;
                moveGrip(getTranslationX() + dx * ui.dp(24), getTranslationY() + dy * ui.dp(24)); return true;
            }
            if (round && (action == R.id.lens_target_left || action == R.id.lens_target_right)) {
                boolean right = action == R.id.lens_target_right;
                if (reader.freeTrackball()) reader.scrollSourceFree(ui.dp(right ? 32 : -32), 0);
                else reader.selectSourceSide(right);
                return true;
            }
            if (action != R.id.lens_target_up && action != R.id.lens_target_down) return false;
            int dy = ui.dp(action == R.id.lens_target_up ? -32 : 32);
            if (round && reader.freeTrackball()) reader.scrollSourceFree(0, dy);
            else if (round) reader.scrollSource(dy);
            else { reader.beginSplitResize(); reader.resizeSplit(dy); reader.endSplitResize(true); }
            return true;
        }
        @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
            return step(action) || super.performAccessibilityAction(action, arguments);
        }
        @Override public boolean onKeyDown(int key, KeyEvent event) {
            if (round && (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER)) {
                if (event.getRepeatCount() == 0) trackball.togglePlacement(); return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_UP) return step(R.id.lens_target_up);
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) return step(R.id.lens_target_down);
            if (round && key == KeyEvent.KEYCODE_DPAD_LEFT) return step(R.id.lens_target_left);
            if (round && key == KeyEvent.KEYCODE_DPAD_RIGHT) return step(R.id.lens_target_right);
            return super.onKeyDown(key, event);
        }
    }
}
