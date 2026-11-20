// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.view.MotionEvent;

/** Sends an immediate swipe to the book, or a held drag to the magnifier target. */
final class AimTouch {
    interface Receiver { void book(MotionEvent event); void aim(MotionEvent event); }
    private static final long HOLD_MS = 100;
    private final Receiver receiver;
    private final float slop;
    private MotionEvent down;
    private boolean movingBook, movingAim;

    AimTouch(float slop, Receiver receiver) { this.slop = slop; this.receiver = receiver; }
    boolean touch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            clear(); down = MotionEvent.obtain(event);
            receiver.book(event); return true;
        }
        if (down == null) return true;
        if (action == MotionEvent.ACTION_POINTER_DOWN && !movingAim) movingBook = true;
        if (action == MotionEvent.ACTION_MOVE && !movingBook && !movingAim) {
            float dx = event.getRawX() - down.getRawX(), dy = event.getRawY() - down.getRawY();
            if (event.getEventTime() - down.getEventTime() >= HOLD_MS) {
                MotionEvent cancel = MotionEvent.obtain(event); cancel.setAction(MotionEvent.ACTION_CANCEL);
                receiver.book(cancel); cancel.recycle();
                movingAim = true; receiver.aim(down);
            } else if (Math.hypot(dx, dy) > slop) movingBook = true;
        }
        if (movingAim) receiver.aim(event); else receiver.book(event);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) clear();
        return true;
    }
    private void clear() {
        if (down != null) { down.recycle(); down = null; }
        movingBook = movingAim = false;
    }
}
