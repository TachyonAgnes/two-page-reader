// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Gesture thresholds are in density-independent pixels and pixels per second. */
final class TrackballMotion {
    private TrackballMotion() { }
    private static float threshold(int sensitivity) {
        int value = Math.max(0, Math.min(100, sensitivity));
        return value <= 50 ? 1 - value * .0185f : .075f - (value - 50) * .0008f;
    }
    static int flick(float dx, float dy, float vx, float vy, int sensitivity) {
        float threshold = threshold(sensitivity);
        // Even at high sensitivity a tap or incidental finger movement is not a flick.
        if (Math.abs(dx) <= 3 || Math.abs(dx) < 24 * threshold || Math.abs(dx) < Math.abs(dy) * 2 ||
                Math.abs(vx) < 175 * threshold || Math.abs(vx) < Math.abs(vy) * 2 ||
                Math.signum(vx) != Math.signum(dx)) return 0;
        return dx > 0 ? 1 : -1;
    }
    /** Only reuse a recent motion sample when the release itself has nearly stopped. */
    static int flickAfterRelease(float dx, float dy, float vx, float vy, int sensitivity,
                                 float recentVx, float recentVy, long ageMs) {
        int result = flick(dx, dy, vx, vy, sensitivity);
        if (result != 0) return result;
        float minimumVelocity = 175 * threshold(sensitivity);
        if (ageMs < 0 || ageMs > 80 || Math.abs(vx) >= minimumVelocity || Math.abs(vy) >= minimumVelocity / 2) return 0;
        return flick(dx, dy, recentVx, recentVy, sensitivity);
    }
    static float speed(float displacement, int sensitivity) {
        float travel = Math.min(26, Math.abs(displacement) - 3);
        float multiplier = .5f + Math.max(0, Math.min(100, sensitivity)) / 50f;
        return travel <= 0 ? 0 : multiplier * Math.copySign(6 + 1.25f * travel + .08f * travel * travel, displacement);
    }
}
