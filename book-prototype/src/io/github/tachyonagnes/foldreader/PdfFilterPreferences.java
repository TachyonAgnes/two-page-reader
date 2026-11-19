// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** PDF scan filters belong to a document, not an orientation or a global format setting. */
final class PdfFilterPreferences {
    private PdfFilterPreferences() { }
    private static String key(String source) { return "book." + source.length() + ":" + source + ".pdf.filter."; }
    static PdfImageFilter.Settings load(SharedPreferences prefs, String source) {
        String key = key(source); PdfImageFilter.Settings defaults = PdfImageFilter.defaults();
        try {
            return new PdfImageFilter.Settings(prefs.getInt(key + "mode", defaults.mode), prefs.getInt(key + "contrast", defaults.contrast),
                    prefs.getInt(key + "brightness", defaults.brightness), prefs.getInt(key + "neutralize", defaults.neutralize),
                    prefs.getInt(key + "sharpness", defaults.sharpness));
        } catch (IllegalArgumentException | ClassCastException invalid) { return defaults; }
    }
    static void save(SharedPreferences prefs, String source, PdfImageFilter.Settings value) {
        String key = key(source);
        prefs.edit().putInt(key + "mode", value.mode).putInt(key + "contrast", value.contrast)
                .putInt(key + "brightness", value.brightness).putInt(key + "neutralize", value.neutralize)
                .putInt(key + "sharpness", value.sharpness).apply();
    }
}
