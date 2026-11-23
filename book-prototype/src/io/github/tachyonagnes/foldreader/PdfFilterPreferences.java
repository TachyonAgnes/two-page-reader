// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;
import java.util.List;

/** Presets are global; a book alone decides whether a filter is enabled. */
final class PdfFilterPreferences {
    private static final String GLOBAL = "pdf.filter.global.", MIGRATED = "pdf.filter.presets.v1";
    private PdfFilterPreferences() { }
    private static String key(String source) { return "book." + source.length() + ":" + source + ".pdf.filter."; }
    private static String preset(String base, int mode) { return base + "preset." + mode + "."; }
    private static PdfImageFilter.Settings defaults(int mode) {
        PdfImageFilter.Settings d = PdfImageFilter.defaults();
        return new PdfImageFilter.Settings(mode, d.contrast, d.brightness, d.neutralize, d.sharpness);
    }
    static PdfImageFilter.Settings defaultPreset(int mode) {
        if (mode != 1 && mode != 2) throw new IllegalArgumentException("Invalid preset mode");
        return defaults(mode);
    }
    private static int readMode(SharedPreferences prefs, String key) {
        try { int mode = prefs.getInt(key + "mode", 0); return mode >= 0 && mode <= 2 ? mode : 0; }
        catch (ClassCastException invalid) { return 0; }
    }
    private static boolean hasValues(SharedPreferences prefs, String key) {
        return prefs.contains(key + "contrast") || prefs.contains(key + "brightness") ||
                prefs.contains(key + "neutralize") || prefs.contains(key + "sharpness");
    }
    private static PdfImageFilter.Settings read(SharedPreferences prefs, String key, PdfImageFilter.Settings defaults) {
        try {
            return new PdfImageFilter.Settings(defaults.mode, prefs.getInt(key + "contrast", defaults.contrast),
                    prefs.getInt(key + "brightness", defaults.brightness), prefs.getInt(key + "neutralize", defaults.neutralize),
                    prefs.getInt(key + "sharpness", defaults.sharpness));
        } catch (IllegalArgumentException | ClassCastException invalid) { return defaults; }
    }
    static PdfImageFilter.Settings globalPreset(SharedPreferences prefs, int mode) {
        if (mode != 1 && mode != 2) throw new IllegalArgumentException("Invalid preset mode");
        String slot = preset(GLOBAL, mode);
        if (hasValues(prefs, slot)) return read(prefs, slot, defaults(mode));
        // Older versions used one shared set of parameters for both enhancement modes.
        return hasValues(prefs, GLOBAL) ? read(prefs, GLOBAL, defaults(mode)) : defaults(mode);
    }
    static PdfImageFilter.Settings bookPreset(SharedPreferences prefs, String source, int mode) {
        PdfImageFilter.Settings base = globalPreset(prefs, mode);
        String book = key(source), slot = preset(book, mode);
        if (hasValues(prefs, slot)) return read(prefs, slot, base);
        return readMode(prefs, book) == mode && hasValues(prefs, book) ? read(prefs, book, base) : base;
    }
    static PdfImageFilter.Settings load(SharedPreferences prefs, String source) {
        int mode = readMode(prefs, key(source));
        return mode == 0 ? defaults(0) : bookPreset(prefs, source, mode);
    }
    private static void put(SharedPreferences.Editor edit, String key, PdfImageFilter.Settings value) {
        edit.putInt(key + "contrast", value.contrast).putInt(key + "brightness", value.brightness)
                .putInt(key + "neutralize", value.neutralize).putInt(key + "sharpness", value.sharpness);
    }
    private static void removeValues(SharedPreferences.Editor edit, String key) {
        edit.remove(key + "contrast").remove(key + "brightness").remove(key + "neutralize").remove(key + "sharpness");
    }
    static void savePresets(SharedPreferences prefs, PdfImageFilter.Settings color, PdfImageFilter.Settings gray) {
        SharedPreferences.Editor edit = prefs.edit(); put(edit, preset(GLOBAL, 1), color); put(edit, preset(GLOBAL, 2), gray); edit.apply();
    }
    static void saveBook(SharedPreferences prefs, String source, int mode, PdfImageFilter.Settings color, PdfImageFilter.Settings gray,
                         boolean changedColor, boolean changedGray) {
        String book = key(source); int old = readMode(prefs, book); SharedPreferences.Editor edit = prefs.edit();
        // Preserve an older single-profile setting before replacing its mode or legacy fields.
        if (old != 0 && hasValues(prefs, book) && !hasValues(prefs, preset(book, old)))
            put(edit, preset(book, old), bookPreset(prefs, source, old));
        if (changedColor || mode == 1) put(edit, preset(book, 1), color);
        if (changedGray || mode == 2) put(edit, preset(book, 2), gray);
        edit.putInt(book + "mode", mode); removeValues(edit, book); edit.apply();
    }
    static void clear(SharedPreferences prefs, String source) {
        SharedPreferences.Editor edit = prefs.edit(); clear(edit, source); edit.apply();
    }
    static void clear(SharedPreferences.Editor edit, String source) {
        String book = key(source); edit.remove(book + "mode"); removeValues(edit, book);
        removeValues(edit, preset(book, 1)); removeValues(edit, preset(book, 2));
    }
    /** Preserve the filter previously inherited by already-opened books, but not by new books. */
    static void migrate(SharedPreferences prefs, List<String> openedSources) {
        if (prefs.getBoolean(MIGRATED, false)) return;
        int oldMode = readMode(prefs, GLOBAL); SharedPreferences.Editor edit = prefs.edit();
        if (oldMode != 0) {
            PdfImageFilter.Settings old = read(prefs, GLOBAL, defaults(oldMode));
            if (!hasValues(prefs, preset(GLOBAL, oldMode))) put(edit, preset(GLOBAL, oldMode), old);
            for (String source : openedSources) {
                String book = key(source);
                if (!prefs.contains(book + "mode") && !hasValues(prefs, book)) {
                    edit.putInt(book + "mode", oldMode); put(edit, preset(book, oldMode), old);
                }
            }
        }
        edit.putBoolean(MIGRATED, true).apply();
    }
}
