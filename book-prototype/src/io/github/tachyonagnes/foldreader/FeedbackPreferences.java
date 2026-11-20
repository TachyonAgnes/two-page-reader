// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;

/** Global reading feedback settings. */
final class FeedbackPreferences {
    private static final String PAGE_SOUND = "feedback.pageSound";
    private static final String MAGNIFIER_HAPTIC = "feedback.magnifierHaptic";
    private static final String HAPTIC_FREQUENCY = "feedback.hapticFrequency";
    private FeedbackPreferences() { }
    static boolean pageSound(SharedPreferences prefs) { return prefs.getBoolean(PAGE_SOUND, false); }
    static boolean magnifierHaptic(SharedPreferences prefs) { return prefs.getBoolean(MAGNIFIER_HAPTIC, false); }
    static int hapticFrequency(SharedPreferences prefs) { return Math.max(0, Math.min(100, prefs.getInt(HAPTIC_FREQUENCY, 50))); }
    static void savePageSound(SharedPreferences prefs, boolean enabled) { prefs.edit().putBoolean(PAGE_SOUND, enabled).apply(); }
    static void saveMagnifierHaptic(SharedPreferences prefs, boolean enabled) { prefs.edit().putBoolean(MAGNIFIER_HAPTIC, enabled).apply(); }
    static void saveHapticFrequency(SharedPreferences prefs, int value) { prefs.edit().putInt(HAPTIC_FREQUENCY, Math.max(0, Math.min(100, value))).apply(); }
}
