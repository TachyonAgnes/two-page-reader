// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** Stores display preferences and the reading control's position, never the sampled text position. */
final class LensSizePreferences {
    static final int TRACKBALL_AUTO = 0, TRACKBALL_SPREAD = 1, TRACKBALL_FREE = 2;
    private static final String TRACKBALL_MODE = "lens.trackball.mode";
    private static final String TRACKBALL_SPEED = "lens.trackball.moveSpeed";
    private static final String TRACKBALL_SPEED_V2 = "lens.trackball.moveSpeed.v2";
    private static final String TRACKBALL_SIZE = "lens.trackball.size.dp";
    private static final String TRACKBALL_DEAD_ZONE = "lens.trackball.deadZone";
    static final int DEFAULT_TRACKBALL_SPEED = 50;
    static final int MIN_TRACKBALL_SIZE = 28, DEFAULT_TRACKBALL_SIZE = 42, MAX_TRACKBALL_SIZE = 70;
    static int trackballSpeed(SharedPreferences prefs) {
        if (prefs.contains(TRACKBALL_SPEED_V2)) return Math.max(0, Math.min(100, prefs.getInt(TRACKBALL_SPEED_V2, 50)));
        if (prefs.contains(TRACKBALL_SPEED)) return Math.round(Math.max(0, Math.min(100, prefs.getInt(TRACKBALL_SPEED, 100))) / 2f);
        return DEFAULT_TRACKBALL_SPEED;
    }
    static void saveTrackballSpeed(SharedPreferences prefs, int value) {
        prefs.edit().putInt(TRACKBALL_SPEED_V2, Math.max(0, Math.min(100, value))).apply();
    }
    static int trackballDeadZone(SharedPreferences prefs) { return Math.max(0, Math.min(100, prefs.getInt(TRACKBALL_DEAD_ZONE, 10))); }
    static void saveTrackballDeadZone(SharedPreferences prefs, int value) {
        prefs.edit().putInt(TRACKBALL_DEAD_ZONE, Math.max(0, Math.min(100, value))).apply();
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
    static int trackballMode(SharedPreferences prefs, int profile) {
        int value = prefs.getInt(TRACKBALL_MODE + ".profile." + Math.max(0, Math.min(3, profile)), trackballMode(prefs));
        return value >= TRACKBALL_AUTO && value <= TRACKBALL_FREE ? value : TRACKBALL_AUTO;
    }
    static int trackballManualMode(SharedPreferences prefs, int profile) {
        int current = trackballMode(prefs, profile);
        int fallback = current == TRACKBALL_FREE ? TRACKBALL_FREE : TRACKBALL_SPREAD;
        int value = prefs.getInt(TRACKBALL_MODE + ".manual." + Math.max(0, Math.min(3, profile)), fallback);
        return value == TRACKBALL_FREE ? TRACKBALL_FREE : TRACKBALL_SPREAD;
    }
    static void saveTrackballMode(SharedPreferences prefs, int profile, int mode) {
        int value = mode >= TRACKBALL_AUTO && mode <= TRACKBALL_FREE ? mode : TRACKBALL_AUTO;
        int old = trackballMode(prefs, profile), index = Math.max(0, Math.min(3, profile));
        SharedPreferences.Editor edit = prefs.edit().putInt(TRACKBALL_MODE + ".profile." + index, value);
        if (value != TRACKBALL_AUTO) edit.putInt(TRACKBALL_MODE + ".manual." + index, value);
        else if (old != TRACKBALL_AUTO) edit.putInt(TRACKBALL_MODE + ".manual." + index, old);
        edit.apply();
    }
    static final float DEFAULT_WIDTH_DP = 280, DEFAULT_HEIGHT_DP = 180, MIN_DP = 96, MAX_DP = 1200, MAX_WIDTH_DP = 4096;
    private static final String WIDTH = "lens.width.dp", HEIGHT = "lens.height.dp", MODE = "lens.mode", PAGE_WIDTH = "lens.pageWidth", SCREEN_WIDTH_V2 = "lens.screenWidthV2";
    private LensSizePreferences() { }
    private static final String FIXED_HEIGHT_MANUAL = "lens.fixed.height.manual";
    static boolean hasSavedHeight(SharedPreferences prefs) { return prefs.getBoolean(FIXED_HEIGHT_MANUAL, prefs.contains(HEIGHT)); }
    private static String profileHeightKey(int profile) { return "lens.fixed.height.profile." + Math.max(0, Math.min(3, profile)); }
    static boolean hasProfileHeight(SharedPreferences prefs, int profile) { return prefs.contains(profileHeightKey(profile)) || hasSavedHeight(prefs); }
    static float profileHeight(SharedPreferences prefs, int profile) { return valid(prefs.getFloat(profileHeightKey(profile), prefs.getFloat(HEIGHT, DEFAULT_HEIGHT_DP)), DEFAULT_HEIGHT_DP); }
    static void saveProfileHeight(SharedPreferences prefs, int profile, float height) {
        prefs.edit().putFloat(profileHeightKey(profile), valid(height, DEFAULT_HEIGHT_DP)).apply();
    }
    static float sideFraction(SharedPreferences prefs) {
        float value = prefs.getFloat("lens.side.extraFraction", 0f);
        return Float.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0;
    }
    static void saveSideFraction(SharedPreferences prefs, float value) { prefs.edit().putFloat("lens.side.extraFraction", value).apply(); }
    private static String profileGripKey(int profile, boolean x) {
        return "lens.grip.profile." + Math.max(0, Math.min(3, profile)) + (x ? ".x" : ".y");
    }
    static float profileGripFraction(SharedPreferences prefs, int profile, boolean x) {
        float value = prefs.getFloat(profileGripKey(profile, x), gripFraction(prefs, (profile & 1) != 0, x));
        return Float.isFinite(value) ? Math.max(0, Math.min(1, value)) : (x ? .86f : .90f);
    }
    static void saveProfileGrip(SharedPreferences prefs, int profile, float x, float y) {
        prefs.edit().putFloat(profileGripKey(profile, true), x).putFloat(profileGripKey(profile, false), y).apply();
    }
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
    static float height(SharedPreferences prefs) {
        return valid(prefs.getFloat("lens.floating.height.dp", prefs.getFloat(HEIGHT, DEFAULT_HEIGHT_DP)), DEFAULT_HEIGHT_DP);
    }
    static float floatingZoom(SharedPreferences prefs) {
        return LensGeometry.magnification(prefs.getFloat("lens.floating.zoom", LensGeometry.DEFAULT_ZOOM));
    }
    static void saveFloatingZoom(SharedPreferences prefs, float zoom) {
        prefs.edit().putFloat("lens.floating.zoom", LensGeometry.magnification(zoom)).apply();
    }
    static int mode(SharedPreferences prefs) {
        int value = prefs.getInt(MODE, LensGeometry.FLOATING);
        return value >= LensGeometry.FLOATING && value <= LensGeometry.BOTTOM ? value : LensGeometry.FLOATING;
    }
    // The previous default followed fitted PDF content, not half of the reading viewport.
    static boolean pageWidth(SharedPreferences prefs) { return !prefs.getBoolean(SCREEN_WIDTH_V2, false) || prefs.getBoolean(PAGE_WIDTH, true); }
    static void saveMode(SharedPreferences prefs, int mode) { prefs.edit().putInt(MODE, mode).apply(); }
    static void saveFloatingSize(SharedPreferences prefs, float width, float height, boolean pageWidth) {
        prefs.edit().putFloat(WIDTH, valid(width, DEFAULT_WIDTH_DP, MAX_WIDTH_DP))
                .putFloat("lens.floating.height.dp", valid(height, DEFAULT_HEIGHT_DP))
                .putBoolean(PAGE_WIDTH, pageWidth).putBoolean(SCREEN_WIDTH_V2, true).apply();
    }
    private static float valid(float value, float fallback) {
        return valid(value, fallback, MAX_DP);
    }
    private static float valid(float value, float fallback, float maximum) {
        return Float.isFinite(value) ? Math.max(MIN_DP, Math.min(maximum, value)) : fallback;
    }
}
