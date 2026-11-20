// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** PDF scan filters belong to a document, not an orientation or a global format setting. */
final class PdfFilterPreferences {
    private PdfFilterPreferences() { }
    private static String key(String source) { return "book." + source.length() + ":" + source + ".pdf.filter."; }
    private static final String GLOBAL = "pdf.filter.global.";
    static PdfImageFilter.Settings load(SharedPreferences prefs, String source) {
        String key = key(source);
        boolean saved = prefs.contains(key + "mode") || prefs.contains(key + "contrast") ||
                prefs.contains(key + "brightness") || prefs.contains(key + "neutralize") || prefs.contains(key + "sharpness");
        return saved ? read(prefs, key, PdfImageFilter.defaults()) : loadGlobal(prefs);
    }
    static PdfImageFilter.Settings loadGlobal(SharedPreferences prefs) {
        return read(prefs, GLOBAL, PdfImageFilter.defaults());
    }
    private static PdfImageFilter.Settings read(SharedPreferences prefs, String key, PdfImageFilter.Settings defaults) {
        try {
            return new PdfImageFilter.Settings(prefs.getInt(key + "mode", defaults.mode), prefs.getInt(key + "contrast", defaults.contrast),
                    prefs.getInt(key + "brightness", defaults.brightness), prefs.getInt(key + "neutralize", defaults.neutralize),
                    prefs.getInt(key + "sharpness", defaults.sharpness));
        } catch (IllegalArgumentException | ClassCastException invalid) { return defaults; }
    }
    static void save(SharedPreferences prefs, String source, PdfImageFilter.Settings value) {
        saveAt(prefs, key(source), value);
    }
    static void saveGlobal(SharedPreferences prefs, PdfImageFilter.Settings value) { saveAt(prefs, GLOBAL, value); }
    static void clear(SharedPreferences prefs, String source) {
        SharedPreferences.Editor edit = prefs.edit(); clear(edit, source); edit.apply();
    }
    static void clear(SharedPreferences.Editor edit, String source) {
        String key = key(source);
        edit.remove(key + "mode").remove(key + "contrast").remove(key + "brightness")
                .remove(key + "neutralize").remove(key + "sharpness");
    }
    private static void saveAt(SharedPreferences prefs, String key, PdfImageFilter.Settings value) {
        prefs.edit().putInt(key + "mode", value.mode).putInt(key + "contrast", value.contrast)
                .putInt(key + "brightness", value.brightness).putInt(key + "neutralize", value.neutralize)
                .putInt(key + "sharpness", value.sharpness).apply();
    }
}
