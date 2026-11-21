// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.VelocityTracker;
import android.widget.Toast;

/** A spring-centered reading grip. A held displacement controls speed independently of touch events. */
final class ReadingTrackball implements Runnable {
    private static final int ENGAGE_MS = 160;
    private final View grip;
    private final ReaderMagnifier reader;
    private final FixedSplitControls controls;
    private final float density;
    private final int slop, doubleTapSlop;
    private boolean pressed, moved, posted, placing, secondTap;
    private boolean startAtFirst, startAtLast;
    private float touchX, touchY, dx, dy, speed, speedX;
    private float lastMotionX, lastMotionY, recentVx, recentVy;
    private float lastTapX, lastTapY, originalLeft, originalTop;
    private long pressedAt, lastFrame, lastTap;
    private long recentMotionAt = -1;
    private VelocityTracker velocity;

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
                velocity = VelocityTracker.obtain(); velocity.addMovement(event);
                touchX = event.getRawX(); touchY = event.getRawY();
                lastMotionX = touchX; lastMotionY = touchY; recentMotionAt = -1;
                startAtFirst = reader.canTurnFromSide(-1); startAtLast = reader.canTurnFromSide(1);
                pressedAt = SystemClock.uptimeMillis(); grip.setPressed(true);
                secondTap = lastTap != 0 && pressedAt - lastTap <= ViewConfiguration.getDoubleTapTimeout()
                        && Math.hypot(touchX - lastTapX, touchY - lastTapY) <= doubleTapSlop;
                if (secondTap) { clearTap(); beginPlacement(); }
                else if (lastTap != 0) finishTap();
                originalLeft = grip.getTranslationX(); originalTop = grip.getTranslationY();
                grip.getParent().requestDisallowInterceptTouchEvent(true); break;
            case MotionEvent.ACTION_MOVE:
                if (pressed) {
                    velocity.addMovement(event);
                    if (placing) place(event);
                    else {
                        if (Math.hypot(event.getRawX() - lastMotionX, event.getRawY() - lastMotionY) >= density * .5f) {
                            velocity.computeCurrentVelocity(1000);
                            recentVx = velocity.getXVelocity() / density; recentVy = velocity.getYVelocity() / density;
                            recentMotionAt = event.getEventTime(); lastMotionX = event.getRawX(); lastMotionY = event.getRawY();
                        }
                        deflect(event);
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
                if (pressed && placing) {
                    place(event);
                    if (moved || !secondTap) { controls.saveGrip(); placing = false; }
                } else if (pressed) {
                    deflect(event);
                    velocity.addMovement(event); velocity.computeCurrentVelocity(1000);
                    float vx = velocity.getXVelocity() / density, vy = velocity.getYVelocity() / density;
                    long age = recentMotionAt < 0 ? -1 : event.getEventTime() - recentMotionAt;
                    int side = TrackballMotion.flickAfterRelease(dx, dy, vx, vy, reader.trackballFlickSensitivity(), recentVx, recentVy, age, reader.trackballDeadZone());
                    if (side != 0 && (side < 0 ? startAtFirst : startAtLast) && reader.canTurnFromSide(side))
                        reader.turnFromTrackball(side);
                    else if (!reader.freeTrackball() && side != 0) reader.selectSourceSide(side > 0);
                    if (!moved && SystemClock.uptimeMillis() - pressedAt < ViewConfiguration.getLongPressTimeout()) {
                        lastTap = SystemClock.uptimeMillis(); lastTapX = touchX; lastTapY = touchY;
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
        placing = true;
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
    private void clearTap() { lastTap = 0; }
    private void finishTap() { clearTap(); }
    private void deflect(MotionEvent event) {
        float x = (event.getRawX() - touchX) / density, y = (event.getRawY() - touchY) / density;
        if (dx == x && dy == y) return;
        dx = x; dy = y;
        float ax = Math.abs(x), ay = Math.abs(y);
        float scale = TrackballMotion.deadZoneScale(x, y, reader.trackballDeadZone());
        if (scale > 0) moved = true;
        int sensitivity = reader.trackballMoveSpeed();
        speedX = reader.freeTrackball() ? TrackballMotion.smoothSpeed(x * scale, sensitivity) : 0;
        setSpeed(reader.freeTrackball() || ay > ax ? TrackballMotion.smoothSpeed(y * scale, sensitivity) : 0);
        grip.invalidate();
    }
    private void setSpeed(float value) {
        if (value == 0 && speedX == 0) {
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
        if (!pressed || speed == 0 && speedX == 0 || !grip.isShown() || !grip.hasWindowFocus()) { stop(); return; }
        long now = SystemClock.uptimeMillis();
        float seconds = Math.min(50, Math.max(0, now - lastFrame)) / 1000f;
        lastFrame = now;
        boolean moving = reader.freeTrackball() ?
                reader.scrollSourceFree(speedX * density * seconds, speed * density * seconds) :
                reader.scrollSource(speed * density * seconds);
        if (seconds == 0 || moving) {
            posted = true; grip.postOnAnimation(this);
        }
    }
    float knobX() { return knobOffset(dx); }
    float knobY() { return knobOffset(dy); }
    private float knobOffset(float value) {
        return (float)(value / Math.max(18, Math.hypot(dx, dy))) * 6 * density;
    }
    private void releaseTouch() {
        speedX = 0; setSpeed(0); pressed = moved = false;
        if (velocity != null) { velocity.recycle(); velocity = null; }
        dx = dy = 0; grip.setPressed(false); grip.invalidate();
    }
    void stop() {
        releaseTouch(); clearTap();
        if (placing) { placing = false; controls.restoreGrip(); }
    }
}
