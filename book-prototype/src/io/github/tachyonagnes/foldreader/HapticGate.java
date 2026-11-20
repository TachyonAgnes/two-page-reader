// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Converts travelled display distance into sparse, speed-sensitive tactile ticks. */
final class HapticGate {
    private static final long MIN_INTERVAL_MS = 400, IDLE_MS = 1200;
    private float distance;
    private long windowStart = -1, lastMotion = -1, lastTick = -1;
    /** Returns zero when no feedback is due, otherwise a gentle primitive scale. */
    float move(long now, float distanceDp, int frequency) {
        if (!Float.isFinite(distanceDp) || distanceDp <= 0) return 0;
        if (lastMotion < 0 || now < lastMotion || now - lastMotion > IDLE_MS) {
            distance = 0; windowStart = now;
        }
        lastMotion = now; distance += Math.min(distanceDp, 1000);
        float threshold = 160 - Math.max(0, Math.min(100, frequency)) * 1.2f;
        if (distance < threshold || lastTick >= 0 && now - lastTick < MIN_INTERVAL_MS) return 0;
        float seconds = Math.max(.2f, (now - windowStart) / 1000f);
        float speed = distance / seconds;
        float scale = .14f + .26f * Math.min(1, speed / 400f);
        distance = 0; windowStart = now; lastTick = now;
        return scale;
    }
    void reset() { distance = 0; windowStart = lastMotion = lastTick = -1; }
}
