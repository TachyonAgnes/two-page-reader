// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Trackball distances are in density-independent pixels. */
final class TrackballMotion {
    private TrackballMotion() { }
    /** Decide on release from direction and the same radial dead zone used for movement. */
    static int horizontalDirection(float dx, float dy, float deadZone) {
        if (!Float.isFinite(dx) || !Float.isFinite(dy) || !Float.isFinite(deadZone) ||
                Math.hypot(dx, dy) <= Math.max(0, deadZone) || Math.abs(dx) < Math.abs(dy) * 1.25f) return 0;
        return dx > 0 ? 1 : -1;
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
