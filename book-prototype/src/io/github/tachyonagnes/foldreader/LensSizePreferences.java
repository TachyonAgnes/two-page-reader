// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** Stores display preferences and the reading control's position, never the sampled text position. */
final class LensSizePreferences {
    static final int TRACKBALL_AUTO = 0, TRACKBALL_SPREAD = 1, TRACKBALL_FREE = 2;
    private static final String TRACKBALL_MODE = "lens.trackball.mode";
    private static final String TRACKBALL_FLICK = "lens.trackball.flickSensitivity";
    private static final String TRACKBALL_SPEED = "lens.trackball.moveSpeed";
    static final int DEFAULT_TRACKBALL_FLICK = 50, DEFAULT_TRACKBALL_SPEED = 50;
    static int trackballFlick(SharedPreferences prefs) {
        return Math.max(0, Math.min(100, prefs.getInt(TRACKBALL_FLICK, DEFAULT_TRACKBALL_FLICK)));
    }
    static int trackballSpeed(SharedPreferences prefs) {
        return Math.max(0, Math.min(100, prefs.getInt(TRACKBALL_SPEED, DEFAULT_TRACKBALL_SPEED)));
    }
    static void saveTrackballFlick(SharedPreferences prefs, int value) {
        prefs.edit().putInt(TRACKBALL_FLICK, Math.max(0, Math.min(100, value))).apply();
    }
    static void saveTrackballSpeed(SharedPreferences prefs, int value) {
        prefs.edit().putInt(TRACKBALL_SPEED, Math.max(0, Math.min(100, value))).apply();
    }
    static int trackballMode(SharedPreferences prefs) {
        int mode = prefs.getInt(TRACKBALL_MODE, TRACKBALL_AUTO);
        return mode >= TRACKBALL_AUTO && mode <= TRACKBALL_FREE ? mode : TRACKBALL_AUTO;
    }
    static void saveTrackballMode(SharedPreferences prefs, int mode) {
        prefs.edit().putInt(TRACKBALL_MODE, mode).apply();
    }
    static final float DEFAULT_WIDTH_DP = 280, DEFAULT_HEIGHT_DP = 180, MIN_DP = 96, MAX_DP = 1200;
    private static final String WIDTH = "lens.width.dp", HEIGHT = "lens.height.dp", MODE = "lens.mode", PAGE_WIDTH = "lens.pageWidth", SCREEN_WIDTH_V2 = "lens.screenWidthV2";
    private LensSizePreferences() { }
    private static String gripKey(boolean wide, boolean x) {
        return "lens.grip." + (wide ? "landscape." : "portrait.") + (x ? "x" : "y");
    }
    static float gripFraction(SharedPreferences prefs, boolean wide, boolean x) {
        float initial = x ? .86f : .90f;
        float other = prefs.getFloat(gripKey(!wide, x), initial);
        float value = prefs.getFloat(gripKey(wide, x), other);
        return Float.isFinite(value) ? Math.max(0, Math.min(1, value)) : initial;
    }
    static void saveGrip(SharedPreferences prefs, boolean wide, float x, float y) {
        prefs.edit().putFloat(gripKey(wide, true), x).putFloat(gripKey(wide, false), y).apply();
    }
    static float width(SharedPreferences prefs) { return valid(prefs.getFloat(WIDTH, DEFAULT_WIDTH_DP), DEFAULT_WIDTH_DP); }
    static float height(SharedPreferences prefs) { return valid(prefs.getFloat(HEIGHT, DEFAULT_HEIGHT_DP), DEFAULT_HEIGHT_DP); }
    static int mode(SharedPreferences prefs) {
        int value = prefs.getInt(MODE, LensGeometry.FLOATING);
        return value >= LensGeometry.FLOATING && value <= LensGeometry.BOTTOM ? value : LensGeometry.FLOATING;
    }
    // The previous default followed fitted PDF content, not half of the reading viewport.
    static boolean pageWidth(SharedPreferences prefs) { return !prefs.getBoolean(SCREEN_WIDTH_V2, false) || prefs.getBoolean(PAGE_WIDTH, true); }
    static void save(SharedPreferences prefs, float width, float height) {
        save(prefs, width, height, pageWidth(prefs), mode(prefs));
    }
    static void save(SharedPreferences prefs, float width, float height, boolean pageWidth, int mode) {
        int position = mode >= LensGeometry.FLOATING && mode <= LensGeometry.BOTTOM ? mode : LensGeometry.FLOATING;
        prefs.edit().putFloat(WIDTH, valid(width, DEFAULT_WIDTH_DP)).putFloat(HEIGHT, valid(height, DEFAULT_HEIGHT_DP))
                .putBoolean(PAGE_WIDTH, pageWidth).putBoolean(SCREEN_WIDTH_V2, true).putInt(MODE, position).apply();
    }
    private static float valid(float value, float fallback) {
        return Float.isFinite(value) ? Math.max(MIN_DP, Math.min(MAX_DP, value)) : fallback;
    }
}
