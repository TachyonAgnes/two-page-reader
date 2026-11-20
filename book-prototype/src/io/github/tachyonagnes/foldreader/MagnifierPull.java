// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Transfers a drag from the corner button to a persistent floating lens. */
final class MagnifierPull {
    interface Target { boolean begin(float screenX, float screenY); void move(float screenX, float screenY); void finish(); }
    private final View button;
    private final Target target;
    private final float slop;
    private float downX, downY;
    private boolean tracking, dragged, started;
    private final Runnable openModes = this::hold;
    MagnifierPull(View button, float slop, Target target) { this.button = button; this.slop = slop; this.target = target; }
    private void hold() {
        if (!tracking || dragged || !button.isShown() || !button.isAttachedToWindow()) return;
        tracking = false; button.setPressed(false); button.performLongClick();
    }
    boolean touch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX(); downY = event.getRawY(); tracking = true; dragged = started = false; button.setPressed(true);
                if (button.isLongClickable()) button.postDelayed(openModes, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!tracking) return true;
                float x = event.getRawX(), y = event.getRawY();
                if (!dragged && Math.hypot(x - downX, y - downY) > slop) {
                    button.removeCallbacks(openModes);
                    dragged = true; button.setPressed(false); started = target.begin(x, y);
                }
                if (started) target.move(x, y);
                return true;
            case MotionEvent.ACTION_UP:
                button.removeCallbacks(openModes);
                if (!tracking) return true;
                button.setPressed(false);
                if (!dragged && Math.hypot(event.getRawX() - downX, event.getRawY() - downY) > slop) {
                    dragged = true; started = target.begin(event.getRawX(), event.getRawY());
                }
                if (started) { target.move(event.getRawX(), event.getRawY()); target.finish(); }
                else if (!dragged) button.performClick();
                tracking = started = false; return true;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                button.removeCallbacks(openModes);
                button.setPressed(false); if (started) target.finish(); tracking = started = false; return true;
            default: return true;
        }
    }
}
