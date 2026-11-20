// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.HapticFeedbackConstants;
import android.widget.Toast;

/** A spring-centered reading grip. A held displacement controls speed independently of touch events. */
final class ReadingTrackball implements Runnable {
    private static final float DEAD_DP = 3f, SIDE_DP = 12f;
    private static final int ENGAGE_MS = 160;
    private final View grip;
    private final ReaderMagnifier reader;
    private final FixedSplitControls controls;
    private final float density;
    private final int slop, doubleTapSlop;
    private boolean pressed, moved, posted, placing, secondTap;
    private int latchedSide, pendingSide;
    private float touchX, touchY, tapX, tapY, dx, dy, speed;
    private float lastTapX, lastTapY, originalLeft, originalTop;
    private long pressedAt, lastFrame, lastTap;
    private final Runnable applyTap = this::finishTap;

    ReadingTrackball(View grip, ReaderMagnifier reader, FixedSplitControls controls) {
        this.grip = grip; this.reader = reader; this.controls = controls;
        density = grip.getResources().getDisplayMetrics().density;
        ViewConfiguration config = ViewConfiguration.get(grip.getContext());
        slop = config.getScaledTouchSlop(); doubleTapSlop = config.getScaledDoubleTapSlop();
    }
    boolean touch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                releaseTouch(); pressed = true;
                touchX = event.getRawX(); touchY = event.getRawY();
                tapX = (event.getX() - grip.getWidth() / 2f) / density;
                tapY = (event.getY() - grip.getHeight() / 2f) / density;
                pressedAt = SystemClock.uptimeMillis(); grip.setPressed(true);
                secondTap = lastTap != 0 && pressedAt - lastTap <= ViewConfiguration.getDoubleTapTimeout()
                        && Math.hypot(touchX - lastTapX, touchY - lastTapY) <= doubleTapSlop;
                if (secondTap) { clearTap(); beginPlacement(); }
                else if (lastTap != 0) finishTap();
                originalLeft = grip.getTranslationX(); originalTop = grip.getTranslationY();
                grip.getParent().requestDisallowInterceptTouchEvent(true); break;
            case MotionEvent.ACTION_MOVE:
                if (pressed) { if (placing) place(event); else deflect(event); }
                break;
            case MotionEvent.ACTION_UP:
                if (pressed && placing) {
                    place(event);
                    if (moved || !secondTap) { controls.saveGrip(); placing = false; }
                } else if (pressed) {
                    deflect(event);
                    if (!moved && SystemClock.uptimeMillis() - pressedAt < ViewConfiguration.getLongPressTimeout()) {
                        boolean rim = Math.abs(tapX) >= 5 && Math.abs(tapX) > Math.abs(tapY)
                                && Math.hypot(tapX, tapY) <= FixedSplitControls.BALL_RADIUS_DP;
                        pendingSide = rim ? (tapX > 0 ? 1 : -1) : 0;
                        lastTap = SystemClock.uptimeMillis(); lastTapX = touchX; lastTapY = touchY;
                        grip.postDelayed(applyTap, ViewConfiguration.getDoubleTapTimeout());
                    }
                }
                releaseTouch(); break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                stop(); break;
        }
        return true;
    }
    boolean isPlacing() { return placing; }
    private void beginPlacement() {
        placing = true; grip.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        Toast.makeText(grip.getContext(), "拖动圆柄到顺手的位置，松手固定", Toast.LENGTH_SHORT).show();
        grip.invalidate();
    }
    void togglePlacement() {
        clearTap(); releaseTouch();
        if (placing) { controls.saveGrip(); placing = false; grip.invalidate(); }
        else beginPlacement();
    }
    private void place(MotionEvent event) {
        float x = event.getRawX() - touchX, y = event.getRawY() - touchY;
        if (Math.hypot(x, y) > slop) moved = true;
        if (moved) controls.moveGrip(originalLeft + x, originalTop + y);
    }
    private void clearTap() { grip.removeCallbacks(applyTap); lastTap = 0; pendingSide = 0; }
    private void finishTap() {
        int side = pendingSide; clearTap();
        if (side != 0 && grip.isShown() && grip.hasWindowFocus()) reader.selectSourceSide(side > 0);
    }
    private void deflect(MotionEvent event) {
        float x = (event.getRawX() - touchX) / density, y = (event.getRawY() - touchY) / density;
        if (dx == x && dy == y) return;
        dx = x; dy = y;
        float ax = Math.abs(x), ay = Math.abs(y);
        if (Math.max(ax, ay) > DEAD_DP) moved = true;
        if (ax >= SIDE_DP && ax >= ay * 1.4f) {
            setSpeed(0);
            int side = x < 0 ? -1 : 1;
            if (side != latchedSide) { latchedSide = side; reader.selectSourceSide(side > 0); }
        } else if (ay > DEAD_DP && ay > ax) {
            latchedSide = 0;
            float travel = Math.min(26, ay - DEAD_DP);
            setSpeed(Math.copySign(6 + 1.25f * travel + .08f * travel * travel, y));
        } else {
            setSpeed(0);
            if (Math.max(ax, ay) <= DEAD_DP) latchedSide = 0;
        }
        grip.invalidate();
    }
    private void setSpeed(float value) {
        if (value == 0) {
            if (posted) grip.removeCallbacks(this);
            posted = false;
        } else {
            long now = SystemClock.uptimeMillis();
            if (speed == 0 || Math.signum(value) != Math.signum(speed) || !posted)
                lastFrame = Math.max(now, pressedAt + ENGAGE_MS);
            if (!posted) {
                posted = true;
                if (lastFrame > now) grip.postDelayed(this, lastFrame - now);
                else grip.postOnAnimation(this);
            }
        }
        speed = value;
    }
    @Override public void run() {
        posted = false;
        if (!pressed || speed == 0 || !grip.isShown() || !grip.hasWindowFocus()) { stop(); return; }
        long now = SystemClock.uptimeMillis();
        float seconds = Math.min(50, Math.max(0, now - lastFrame)) / 1000f;
        lastFrame = now;
        if (seconds == 0 || reader.scrollSource(speed * density * seconds)) {
            posted = true; grip.postOnAnimation(this);
        }
    }
    float knobX() { return knobOffset(dx); }
    float knobY() { return knobOffset(dy); }
    private float knobOffset(float value) {
        return (float)(value / Math.max(18, Math.hypot(dx, dy))) * 6 * density;
    }
    private void releaseTouch() {
        setSpeed(0); pressed = moved = false; latchedSide = 0;
        dx = dy = 0; grip.setPressed(false); grip.invalidate();
    }
    void stop() {
        releaseTouch(); clearTap();
        if (placing) { placing = false; controls.restoreGrip(); }
    }
}
