// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.view.MotionEvent;
import android.view.View;

/** Tracks a movable lens; extra fingers do not change magnification or move the target. */
final class LensGesture {
    interface Target { void drag(float dx, float dy); void click(); }
    private final View view;
    private final Target target;
    private int primary = -1, secondary = -1;
    private float lastX, lastY;

    LensGesture(View view, Target target) { this.view = view; this.target = target; }
    private float rawX(MotionEvent e, int i) { return e.getRawX() - e.getX(0) + e.getX(i); }
    private float rawY(MotionEvent e, int i) { return e.getRawY() - e.getY(0) + e.getY(i); }
    private void remember(MotionEvent e, int index) { lastX = rawX(e, index); lastY = rawY(e, index); }
    private int otherPointer(MotionEvent e, int excludedIndex, int excludedId) {
        for (int i = 0; i < e.getPointerCount(); i++)
            if (i != excludedIndex && e.getPointerId(i) != excludedId) return e.getPointerId(i);
        return -1;
    }
    boolean touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(true);
                primary = e.getPointerId(0); secondary = -1; remember(e, 0); return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (primary != -1 && secondary == -1) {
                    secondary = otherPointer(e, -1, primary);
                    int a = e.findPointerIndex(primary); if (a >= 0) remember(e, a);
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                int active = e.findPointerIndex(primary);
                if (active >= 0) {
                    if (secondary == -1 && e.getPointerCount() == 1) target.drag(rawX(e, active) - lastX, rawY(e, active) - lastY);
                    remember(e, active);
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                int leavingIndex = e.getActionIndex(), leaving = e.getPointerId(leavingIndex);
                if (leaving == primary) {
                    primary = secondary != -1 ? secondary : otherPointer(e, leavingIndex, -1);
                    secondary = -1;
                } else if (leaving == secondary) secondary = -1;
                if (secondary == -1 && primary != -1) secondary = otherPointer(e, leavingIndex, primary);
                int a = e.findPointerIndex(primary);
                if (a >= 0) remember(e, a);
                return true;
            case MotionEvent.ACTION_UP:
                int index = e.findPointerIndex(primary);
                if (index >= 0 && secondary == -1)
                    target.drag(rawX(e, index) - lastX, rawY(e, index) - lastY);
                primary = secondary = -1; target.click(); return true;
            case MotionEvent.ACTION_CANCEL:
                primary = secondary = -1; return true;
            default: return true;
        }
    }
}
