// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Locks a turn to the first intentional horizontal movement, independent of the starting page. */
public final class TurnDrag {
    public static final int DEFAULT_SENSITIVITY = 65;
    private final int startSide;
    private final float leafWidth, slop;
    private final int sensitivity;
    private float travel;
    public int direction;
    public boolean cancelled;
    public float progress;

    public TurnDrag(float startX, float viewportWidth, float leafWidth, float slop) {
        this(startX, viewportWidth, leafWidth, slop, DEFAULT_SENSITIVITY);
    }
    public TurnDrag(float startX, float viewportWidth, float leafWidth, float slop, int sensitivity) {
        startSide = startX >= viewportWidth / 2 ? 1 : -1;
        this.leafWidth = Math.max(1, leafWidth); this.slop = slop;
        this.sensitivity = Math.max(0, Math.min(100, sensitivity));
    }
    public void update(float dx, float dy) {
        if (cancelled) return;
        if (direction == 0) {
            if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx)) { cancelled = true; return; }
            if (Math.abs(dx) <= slop) return;
            direction = dx < 0 ? 1 : -1;
            // Preserve the original full-spread travel on the turning page. On the other page,
            // use one leaf's travel so a short swipe towards the nearby screen edge can finish.
            travel = leafWidth * (startSide == direction ? 2 : 1);
        }
        progress = Math.max(0, Math.min(1, -direction * dx / travel));
    }
    public boolean shouldComplete(float velocityX, float density) {
        float ratio = sensitivity / 100f;
        float distanceThreshold = .36f - .24f * ratio;
        float flickProgress = .08f - .05f * ratio;
        float flickVelocity = 1250 - 750 * ratio;
        return direction != 0 && !cancelled && (progress > distanceThreshold ||
                (progress > flickProgress && -direction * velocityX > flickVelocity * density));
    }
}
