// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** Stores display preferences and the reading control's position, never the sampled text position. */
final class LensSizePreferences {
    static final int TRACKBALL_AUTO = 0, TRACKBALL_SPREAD = 1, TRACKBALL_FREE = 2;
    private static final String TRACKBALL_MODE = "lens.trackball.mode";
    private static final String TRACKBALL_FLICK = "lens.trackball.flickSensitivity";
    private static final String TRACKBALL_SPEED = "lens.trackball.moveSpeed";
    private static final String TRACKBALL_FLICK_V2 = "lens.trackball.flickSensitivity.v2";
    private static final String TRACKBALL_SPEED_V2 = "lens.trackball.moveSpeed.v2";
    private static final String TRACKBALL_SIZE = "lens.trackball.size.dp";
    static final int DEFAULT_TRACKBALL_FLICK = 50, DEFAULT_TRACKBALL_SPEED = 50;
    static final int MIN_TRACKBALL_SIZE = 28, DEFAULT_TRACKBALL_SIZE = 42, MAX_TRACKBALL_SIZE = 70;
    static int trackballFlick(SharedPreferences prefs) {
        if (prefs.contains(TRACKBALL_FLICK_V2)) return Math.max(0, Math.min(100, prefs.getInt(TRACKBALL_FLICK_V2, 50)));
        if (prefs.contains(TRACKBALL_FLICK)) {
            int previous = Math.max(0, Math.min(75, prefs.getInt(TRACKBALL_FLICK, 75)));
            return Math.round(previous * 50f / 75);
        }
        return DEFAULT_TRACKBALL_FLICK;
    }
    static int trackballSpeed(SharedPreferences prefs) {
        if (prefs.contains(TRACKBALL_SPEED_V2)) return Math.max(0, Math.min(100, prefs.getInt(TRACKBALL_SPEED_V2, 50)));
        if (prefs.contains(TRACKBALL_SPEED)) return Math.round(Math.max(0, Math.min(100, prefs.getInt(TRACKBALL_SPEED, 100))) / 2f);
        return DEFAULT_TRACKBALL_SPEED;
    }
    static void saveTrackballFlick(SharedPreferences prefs, int value) {
        prefs.edit().putInt(TRACKBALL_FLICK_V2, Math.max(0, Math.min(100, value))).apply();
    }
    static void saveTrackballSpeed(SharedPreferences prefs, int value) {
        prefs.edit().putInt(TRACKBALL_SPEED_V2, Math.max(0, Math.min(100, value))).apply();
    }
    static int trackballSize(SharedPreferences prefs) {
        return Math.max(MIN_TRACKBALL_SIZE, Math.min(MAX_TRACKBALL_SIZE, prefs.getInt(TRACKBALL_SIZE, DEFAULT_TRACKBALL_SIZE)));
    }
    static void saveTrackballSize(SharedPreferences prefs, int size) {
        prefs.edit().putInt(TRACKBALL_SIZE, Math.max(MIN_TRACKBALL_SIZE, Math.min(MAX_TRACKBALL_SIZE, size))).apply();
    }
    static int trackballMode(SharedPreferences prefs) {
        int mode = prefs.getInt(TRACKBALL_MODE, TRACKBALL_AUTO);
        return mode >= TRACKBALL_AUTO && mode <= TRACKBALL_FREE ? mode : TRACKBALL_AUTO;
    }
    static void saveTrackballMode(SharedPreferences prefs, int mode) {
        prefs.edit().putInt(TRACKBALL_MODE, mode).apply();
    }
    static final float DEFAULT_WIDTH_DP = 280, DEFAULT_HEIGHT_DP = 180, MIN_DP = 96, MAX_DP = 1200, MAX_WIDTH_DP = 4096;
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
    static float width(SharedPreferences prefs) { return valid(prefs.getFloat(WIDTH, DEFAULT_WIDTH_DP), DEFAULT_WIDTH_DP, MAX_WIDTH_DP); }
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
        prefs.edit().putFloat(WIDTH, valid(width, DEFAULT_WIDTH_DP, MAX_WIDTH_DP)).putFloat(HEIGHT, valid(height, DEFAULT_HEIGHT_DP))
                .putBoolean(PAGE_WIDTH, pageWidth).putBoolean(SCREEN_WIDTH_V2, true).putInt(MODE, position).apply();
    }
    private static float valid(float value, float fallback) {
        return valid(value, fallback, MAX_DP);
    }
    private static float valid(float value, float fallback, float maximum) {
        return Float.isFinite(value) ? Math.max(MIN_DP, Math.min(maximum, value)) : fallback;
    }
}
