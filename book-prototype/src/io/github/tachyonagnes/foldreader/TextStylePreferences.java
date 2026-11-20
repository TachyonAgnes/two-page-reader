// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** Shared reading appearance for reflowable books; keeps the earlier global size. */
final class TextStylePreferences {
    private TextStylePreferences() { }
    static TextReadingStyle load(SharedPreferences prefs) {
        try {
            TextReadingStyle d = TextReadingStyle.defaults(prefs.getInt("textSizeSp", 18));
            return new TextReadingStyle(d.size, prefs.getInt("text.spacing", d.spacing), prefs.getInt("text.font", d.font),
                    prefs.getInt("text.paper", d.paper), prefs.getInt("text.ink", d.ink),
                    prefs.getInt("text.customPaper", d.customPaper), prefs.getInt("text.customInk", d.customInk));
        } catch (ClassCastException invalid) { return TextReadingStyle.defaults(18); }
    }
    static void save(SharedPreferences prefs, TextReadingStyle value) {
        prefs.edit().putInt("textSizeSp", value.size).putInt("text.spacing", value.spacing).putInt("text.font", value.font)
                .putInt("text.paper", value.paper).putInt("text.ink", value.ink)
                .putInt("text.customPaper", value.customPaper).putInt("text.customInk", value.customInk).apply();
    }
}
