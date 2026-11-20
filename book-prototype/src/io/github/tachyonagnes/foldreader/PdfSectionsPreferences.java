// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** Manual PDF section cuts are saved for one document and orientation. */
final class PdfSectionsPreferences {
    private PdfSectionsPreferences() { }
    static PdfPageSections.Settings load(SharedPreferences prefs, String profile) {
        return read(prefs, profile, PdfPageSections.defaults());
    }
    static PdfPageSections.Settings load(SharedPreferences prefs, String profile, String globalProfile) {
        PdfPageSections.Settings defaults = load(prefs, globalProfile);
        if (profile.equals(globalProfile)) return defaults;
        boolean saved = prefs.contains(profile + "pdf.sections.enabled") || prefs.contains(profile + "pdf.sections.header") ||
                prefs.contains(profile + "pdf.sections.footer") || prefs.contains(profile + "pdf.sections.headerTrim") ||
                prefs.contains(profile + "pdf.sections.footerTrim");
        return saved ? read(prefs, profile, PdfPageSections.defaults()) : defaults;
    }
    private static PdfPageSections.Settings read(SharedPreferences prefs, String profile, PdfPageSections.Settings defaults) {
        try {
            // Older automatic-trim preferences are intentionally ignored; manual cuts start at zero.
            return new PdfPageSections.Settings(prefs.getBoolean(profile + "pdf.sections.enabled", defaults.enabled),
                    prefs.getFloat(profile + "pdf.sections.header", defaults.header), prefs.getFloat(profile + "pdf.sections.footer", defaults.footer),
                    prefs.getFloat(profile + "pdf.sections.headerTrim", defaults.headerTrim), prefs.getFloat(profile + "pdf.sections.footerTrim", defaults.footerTrim));
        } catch (IllegalArgumentException | ClassCastException invalid) { return defaults; }
    }
    static void save(SharedPreferences prefs, String profile, PdfPageSections.Settings value) {
        prefs.edit().putBoolean(profile + "pdf.sections.enabled", value.enabled)
                .putFloat(profile + "pdf.sections.header", value.header).putFloat(profile + "pdf.sections.footer", value.footer)
                .putFloat(profile + "pdf.sections.headerTrim", value.headerTrim).putFloat(profile + "pdf.sections.footerTrim", value.footerTrim)
                .remove(profile + "pdf.sections.strong").apply();
    }
    static void clear(SharedPreferences prefs, String profile) {
        SharedPreferences.Editor edit = prefs.edit(); clear(edit, profile); edit.apply();
    }
    static void clear(SharedPreferences.Editor edit, String profile) {
        edit.remove(profile + "pdf.sections.enabled").remove(profile + "pdf.sections.header")
                .remove(profile + "pdf.sections.footer").remove(profile + "pdf.sections.headerTrim")
                .remove(profile + "pdf.sections.footerTrim").remove(profile + "pdf.sections.strong");
    }
}
