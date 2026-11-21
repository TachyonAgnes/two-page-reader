// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Gesture thresholds are in density-independent pixels and pixels per second. */
final class TrackballMotion {
    private TrackballMotion() { }
    private static float threshold(int sensitivity) {
        int value = Math.max(0, Math.min(100, sensitivity));
        // The old maximum (.035) is now the midpoint, with more sensitive settings above it.
        return value <= 50 ? 1 - value * .0193f : .035f - (value - 50) * .0005f;
    }
    static int flick(float dx, float dy, float vx, float vy, int sensitivity) {
        return flick(dx, dy, vx, vy, sensitivity, 3);
    }
    static int flick(float dx, float dy, float vx, float vy, int sensitivity, float deadZone) {
        float threshold = threshold(sensitivity);
        // Even at high sensitivity a tap or incidental finger movement is not a flick.
        if (Math.abs(dx) <= Math.max(3, deadZone) || Math.abs(dx) < 24 * threshold || Math.abs(dx) < Math.abs(dy) * 1.25f ||
                Math.abs(vx) < 175 * threshold || Math.abs(vx) < Math.abs(vy) ||
                Math.signum(vx) != Math.signum(dx)) return 0;
        return dx > 0 ? 1 : -1;
    }
    /** Only reuse a recent motion sample when the release itself has nearly stopped. */
    static int flickAfterRelease(float dx, float dy, float vx, float vy, int sensitivity,
                                 float recentVx, float recentVy, long ageMs) {
        return flickAfterRelease(dx, dy, vx, vy, sensitivity, recentVx, recentVy, ageMs, 3);
    }
    static int flickAfterRelease(float dx, float dy, float vx, float vy, int sensitivity,
                                 float recentVx, float recentVy, long ageMs, float deadZone) {
        int result = flick(dx, dy, vx, vy, sensitivity, deadZone);
        if (result != 0) return result;
        float minimumVelocity = 175 * threshold(sensitivity);
        if (ageMs < 0 || ageMs > 80 || Math.abs(vx) >= minimumVelocity || Math.abs(vy) >= minimumVelocity / 2) return 0;
        return flick(dx, dy, recentVx, recentVy, sensitivity, deadZone);
    }
    /** Scale both axes together so the dead zone is circular and preserves direction. */
    static float deadZoneScale(float x, float y, float deadZone) {
        float distance = (float)Math.hypot(x, y), radius = Math.max(0, deadZone);
        return distance <= radius || distance == 0 ? 0 : (distance - radius) / distance;
    }
    /** Start continuously at zero, then converge on the previous acceleration curve. */
    static float smoothSpeed(float displacement, int sensitivity) {
        float travel = Math.min(26, Math.abs(displacement));
        if (travel <= 0) return 0;
        float multiplier = .5f + Math.max(0, Math.min(100, sensitivity)) / 50f;
        float ramp = (float)(6 * (1 - Math.exp(-travel / 2f)));
        return multiplier * Math.copySign(ramp + 1.25f * travel + .08f * travel * travel, displacement);
    }
}
