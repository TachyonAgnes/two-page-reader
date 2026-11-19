// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** Manual PDF section cuts are saved for one document and orientation. */
final class PdfSectionsPreferences {
    private PdfSectionsPreferences() { }
    static PdfPageSections.Settings load(SharedPreferences prefs, String profile) {
        try {
            // Older automatic-trim preferences are intentionally ignored; manual cuts start at zero.
            return new PdfPageSections.Settings(prefs.getBoolean(profile + "pdf.sections.enabled", false),
                    prefs.getFloat(profile + "pdf.sections.header", .1f), prefs.getFloat(profile + "pdf.sections.footer", .1f),
                    prefs.getFloat(profile + "pdf.sections.headerTrim", 0), prefs.getFloat(profile + "pdf.sections.footerTrim", 0));
        } catch (IllegalArgumentException | ClassCastException invalid) { return PdfPageSections.defaults(); }
    }
    static void save(SharedPreferences prefs, String profile, PdfPageSections.Settings value) {
        prefs.edit().putBoolean(profile + "pdf.sections.enabled", value.enabled)
                .putFloat(profile + "pdf.sections.header", value.header).putFloat(profile + "pdf.sections.footer", value.footer)
                .putFloat(profile + "pdf.sections.headerTrim", value.headerTrim).putFloat(profile + "pdf.sections.footerTrim", value.footerTrim)
                .remove(profile + "pdf.sections.strong").apply();
    }
}
