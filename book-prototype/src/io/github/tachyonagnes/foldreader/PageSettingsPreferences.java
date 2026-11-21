// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** PDF page-layout persistence, including legacy global values. */
final class PageSettingsPreferences {
    private PageSettingsPreferences() { }
    private static String scanKey(String source) { return "book." + source.length() + ":" + source + ".pdf.scanWidth"; }
    static float scanWidth(SharedPreferences prefs, String source) {
        try {
            float value = prefs.getFloat(scanKey(source), 1f);
            return Float.isFinite(value) && value >= .5f && value <= 1.5f ? value : 1f;
        } catch (ClassCastException ignored) { return 1f; }
    }
    static void saveScanWidth(SharedPreferences prefs, String source, float value) {
        if (!Float.isFinite(value) || value < .5f || value > 1.5f) throw new IllegalArgumentException("扫描宽度须在 50–150% 之间");
        prefs.edit().putFloat(scanKey(source), value).apply();
    }
    static SharedPreferences.Editor clearScanWidth(SharedPreferences.Editor edit, String source) { return edit.remove(scanKey(source)); }
    static PageLayout.Settings loadBook(SharedPreferences prefs, String profile) {
        return read(prefs, profile, PageLayout.defaults());
    }
    static String globalProfile(String orientation) { return "page.global." + orientation + "."; }
    static PageLayout.Settings load(SharedPreferences prefs, String profile, String globalProfile) {
        PageLayout.Settings defaults = read(prefs, globalProfile, PageLayout.defaults());
        if (profile.equals(globalProfile)) return defaults;
        boolean saved = prefs.contains(profile + "crop") || prefs.contains(profile + "ratio") ||
                prefs.contains(profile + "left") || prefs.contains(profile + "top") ||
                prefs.contains(profile + "right") || prefs.contains(profile + "bottom") || prefs.contains(profile + "mirrorEven");
        return saved ? read(prefs, profile, PageLayout.defaults()) : defaults;
    }
    private static PageLayout.Settings read(SharedPreferences prefs, String key, PageLayout.Settings defaults) {
        try {
            return new PageLayout.Settings(prefs.getInt(key + "crop", defaults.cropMode), prefs.getFloat(key + "ratio", defaults.ratio),
                    prefs.getFloat(key + "left", defaults.left), prefs.getFloat(key + "top", defaults.top),
                    prefs.getFloat(key + "right", defaults.right), prefs.getFloat(key + "bottom", defaults.bottom),
                    prefs.getBoolean(key + "mirrorEven", defaults.mirrorEven));
        } catch (IllegalArgumentException | ClassCastException invalid) { return defaults; }
    }
    static void save(SharedPreferences prefs, String key, PageLayout.Settings value) {
        prefs.edit().putInt(key + "crop", value.cropMode).putFloat(key + "ratio", value.ratio)
                .putFloat(key + "left", value.left).putFloat(key + "top", value.top)
                .putFloat(key + "right", value.right).putFloat(key + "bottom", value.bottom)
                .putBoolean(key + "mirrorEven", value.mirrorEven).apply();
    }
    static void clear(SharedPreferences prefs, String key) {
        SharedPreferences.Editor edit = prefs.edit(); clear(edit, key); edit.apply();
    }
    static void clear(SharedPreferences.Editor edit, String key) {
        edit.remove(key + "crop").remove(key + "ratio").remove(key + "left").remove(key + "top")
                .remove(key + "right").remove(key + "bottom").remove(key + "mirrorEven");
    }
}
