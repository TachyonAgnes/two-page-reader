// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** Per-document double-page pairing; existing installs inherit their old global preference. */
final class PagePairingPreferences {
    private PagePairingPreferences() { }
    private static String key(String source) { return "book." + source.length() + ":" + source + ".cover"; }
    static boolean load(SharedPreferences prefs, String source) {
        return prefs.getBoolean(key(source), prefs.getBoolean("cover", true));
    }
    static void save(SharedPreferences prefs, String source, boolean firstPageRight) {
        prefs.edit().putBoolean(key(source), firstPageRight).apply();
    }
    static boolean hasOverride(SharedPreferences prefs, String source) { return prefs.contains(key(source)); }
    static void clear(SharedPreferences prefs, String source) { prefs.edit().remove(key(source)).apply(); }
}
