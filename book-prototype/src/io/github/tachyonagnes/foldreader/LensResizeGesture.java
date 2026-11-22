// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.view.MotionEvent;
import android.view.View;

/** A corner handle changes width and height independently while holding the opposite corner. */
final class LensResizeGesture {
    interface Target { void begin(); void resize(float dx, float dy); void finish(boolean commit); void click(); }
    private final View view;
    private final float slop;
    private final Target target;
    private int pointer = -1;
    private float startX, startY;
    private boolean dragging;

    LensResizeGesture(View view, float slop, Target target) { this.view = view; this.slop = slop; this.target = target; }
    private float rawX(MotionEvent e, int index) { return e.getRawX() - e.getX(0) + e.getX(index); }
    private float rawY(MotionEvent e, int index) { return e.getRawY() - e.getY(0) + e.getY(index); }
    private void move(MotionEvent e, int index) {
        float dx = rawX(e, index) - startX, dy = rawY(e, index) - startY;
        if (!dragging && Math.hypot(dx, dy) > slop) dragging = true;
        if (dragging) target.resize(dx, dy);
    }
    boolean touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(true);
                pointer = e.getPointerId(0); startX = rawX(e, 0); startY = rawY(e, 0); dragging = false; target.begin(); return true;
            case MotionEvent.ACTION_MOVE:
                int active = e.findPointerIndex(pointer); if (active >= 0) move(e, active); return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (pointer != -1 && e.getPointerId(e.getActionIndex()) == pointer) {
                    move(e, e.getActionIndex()); target.finish(dragging); pointer = -1;
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (pointer != -1) {
                    int index = e.findPointerIndex(pointer); if (index >= 0) move(e, index);
                    target.finish(dragging); if (!dragging) target.click(); pointer = -1;
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (pointer != -1) target.finish(false); pointer = -1; return true;
            default: return true;
        }
    }
}
