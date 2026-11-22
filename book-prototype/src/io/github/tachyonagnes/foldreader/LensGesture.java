// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.view.MotionEvent;
import android.view.View;

/** A single pointer moves the target. A resizable glass also receives two-pointer spans in screen space. */
final class LensGesture {
    interface Target { void drag(float dx, float dy); void click(); }
    interface Pinch {
        void start(float focusX, float focusY);
        void change(float factor, float focusX, float focusY);
        void finish(boolean commit);
    }
    private final View view;
    private final Target target;
    private final Pinch pinch;
    private int primary = -1, secondary = -1;
    private float lastX, lastY, startSpan;
    private boolean pinched;

    LensGesture(View view, Target target) { this(view, target, null); }
    LensGesture(View view, Target target, Pinch pinch) { this.view = view; this.target = target; this.pinch = pinch; }
    private float rawX(MotionEvent e, int i) { return e.getRawX() - e.getX(0) + e.getX(i); }
    private float rawY(MotionEvent e, int i) { return e.getRawY() - e.getY(0) + e.getY(i); }
    private void remember(MotionEvent e, int index) { lastX = rawX(e, index); lastY = rawY(e, index); }
    private int otherPointer(MotionEvent e, int excludedIndex, int excludedId) {
        for (int i = 0; i < e.getPointerCount(); i++)
            if (i != excludedIndex && e.getPointerId(i) != excludedId) return e.getPointerId(i);
        return -1;
    }
    private void span(MotionEvent e, boolean begin) {
        if (pinch == null) return;
        int a = e.findPointerIndex(primary), b = e.findPointerIndex(secondary);
        if (a < 0 || b < 0) return;
        float ax = rawX(e, a), ay = rawY(e, a), bx = rawX(e, b), by = rawY(e, b);
        float distance = (float)Math.hypot(ax - bx, ay - by);
        if (begin || startSpan < 1) {
            startSpan = distance;
            if (startSpan >= 1) { pinched = true; pinch.start((ax + bx) / 2, (ay + by) / 2); }
        } else pinch.change(distance / startSpan, (ax + bx) / 2, (ay + by) / 2);
    }
    private void finishSpan(boolean commit) {
        if (pinch != null && startSpan >= 1) pinch.finish(commit);
        startSpan = 0;
    }
    boolean touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(true);
                finishSpan(false); pinched = false;
                primary = e.getPointerId(0); secondary = -1; remember(e, 0); return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (primary != -1 && secondary == -1) {
                    secondary = otherPointer(e, -1, primary);
                    int a = e.findPointerIndex(primary); if (a >= 0) remember(e, a);
                    span(e, true);
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                int active = e.findPointerIndex(primary);
                if (active >= 0) {
                    if (secondary == -1 && e.getPointerCount() == 1) target.drag(rawX(e, active) - lastX, rawY(e, active) - lastY);
                    else if (secondary != -1) span(e, false);
                    remember(e, active);
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                int leavingIndex = e.getActionIndex(), leaving = e.getPointerId(leavingIndex);
                boolean changedPair = leaving == primary || leaving == secondary;
                if (changedPair && secondary != -1) { span(e, false); finishSpan(true); }
                if (leaving == primary) {
                    primary = secondary != -1 ? secondary : otherPointer(e, leavingIndex, -1);
                    secondary = -1;
                } else if (leaving == secondary) secondary = -1;
                if (secondary == -1 && primary != -1) secondary = otherPointer(e, leavingIndex, primary);
                if (changedPair && secondary != -1) span(e, true);
                int a = e.findPointerIndex(primary);
                if (a >= 0) remember(e, a);
                return true;
            case MotionEvent.ACTION_UP:
                int index = e.findPointerIndex(primary);
                if (index >= 0 && secondary == -1)
                    target.drag(rawX(e, index) - lastX, rawY(e, index) - lastY);
                finishSpan(true); primary = secondary = -1;
                if (!pinched) target.click();
                return true;
            case MotionEvent.ACTION_CANCEL:
                finishSpan(false); primary = secondary = -1; return true;
            default: return true;
        }
    }
}
