// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** Stores only lens dimensions, never its position or target. */
final class LensSizePreferences {
    static final float DEFAULT_WIDTH_DP = 280, DEFAULT_HEIGHT_DP = 180, MIN_DP = 96, MAX_DP = 1200;
    private static final String WIDTH = "lens.width.dp", HEIGHT = "lens.height.dp";
    private LensSizePreferences() { }
    static float width(SharedPreferences prefs) { return valid(prefs.getFloat(WIDTH, DEFAULT_WIDTH_DP), DEFAULT_WIDTH_DP); }
    static float height(SharedPreferences prefs) { return valid(prefs.getFloat(HEIGHT, DEFAULT_HEIGHT_DP), DEFAULT_HEIGHT_DP); }
    static void save(SharedPreferences prefs, float width, float height) {
        prefs.edit().putFloat(WIDTH, valid(width, DEFAULT_WIDTH_DP)).putFloat(HEIGHT, valid(height, DEFAULT_HEIGHT_DP)).apply();
    }
    private static float valid(float value, float fallback) {
        return Float.isFinite(value) ? Math.max(MIN_DP, Math.min(MAX_DP, value)) : fallback;
    }
}
