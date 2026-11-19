// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** Shared pointer tracking for a draggable, pinch-zoomable inspection surface. */
final class PanZoomGesture {
    interface Target { void pan(float dx, float dy); void zoom(float factor, float x, float y); }
    private final View view;
    private final Target target;
    private final ScaleGestureDetector scale;
    private int pointer = -1;
    private float lastX, lastY;
    PanZoomGesture(View view, Context context, Target target) {
        this.view = view; this.target = target;
        scale = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector detector) {
                target.zoom(detector.getScaleFactor(), detector.getFocusX(), detector.getFocusY()); return true;
            }
        });
    }
    boolean touch(MotionEvent event) {
        scale.onTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(true);
                pointer = event.getPointerId(0); lastX = event.getX(0); lastY = event.getY(0); return true;
            case MotionEvent.ACTION_MOVE:
                int index = event.findPointerIndex(pointer);
                if (index >= 0) {
                    float x = event.getX(index), y = event.getY(index);
                    if (event.getPointerCount() == 1 && !scale.isInProgress()) target.pan(x - lastX, y - lastY);
                    lastX = x; lastY = y;
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                int leaving = event.getActionIndex();
                if (event.getPointerId(leaving) == pointer) {
                    int next = leaving == 0 ? 1 : 0;
                    if (next < event.getPointerCount()) { pointer = event.getPointerId(next); lastX = event.getX(next); lastY = event.getY(next); }
                    else pointer = -1;
                } else {
                    int active = event.findPointerIndex(pointer);
                    if (active >= 0) { lastX = event.getX(active); lastY = event.getY(active); }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pointer = -1; return true;
            default: return true;
        }
    }
}
