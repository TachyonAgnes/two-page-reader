// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Gesture thresholds are in density-independent pixels and pixels per second. */
final class TrackballMotion {
    private TrackballMotion() { }
    static int flick(float dx, float dy, float vx, float vy, int sensitivity) {
        float threshold = Math.max(.25f, 1 - Math.max(0, Math.min(100, sensitivity)) / 100f);
        if (Math.abs(dx) < 24 * threshold || Math.abs(dx) < Math.abs(dy) * 2 ||
                Math.abs(vx) < 350 * threshold || Math.abs(vx) < Math.abs(vy) * 2 ||
                Math.signum(vx) != Math.signum(dx)) return 0;
        return dx > 0 ? 1 : -1;
    }
    static float speed(float displacement, int sensitivity) {
        float travel = Math.min(26, Math.abs(displacement) - 3);
        float multiplier = .5f + Math.max(0, Math.min(100, sensitivity)) / 100f;
        return travel <= 0 ? 0 : multiplier * Math.copySign(6 + 1.25f * travel + .08f * travel * travel, displacement);
    }
}
