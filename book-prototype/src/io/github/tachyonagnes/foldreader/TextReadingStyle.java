// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.Locale;

/** Text-reader presentation; choice indexes are stable for persisted settings. */
final class TextReadingStyle {
    static final int CUSTOM = 4;
    static final int DARK_INK = 0xff202b25, LIGHT_INK = 0xffe7eee6;
    final int size, spacing, font, paper, ink, customPaper, customInk;
    TextReadingStyle(int size, int spacing, int font, int paper, int ink, int customPaper, int customInk) {
        this.size = clamp(size, 14, 30); this.spacing = Math.round(clamp(spacing, 100, 200) / 5f) * 5;
        this.font = clamp(font, 0, 2); this.paper = clamp(paper, 0, CUSTOM); this.ink = clamp(ink, 0, CUSTOM);
        this.customPaper = customPaper | 0xff000000; this.customInk = customInk | 0xff000000;
    }
    static TextReadingStyle defaults(int legacySize) { return new TextReadingStyle(legacySize, 135, 0, 0, 0, 0xfff5ebd6, DARK_INK); }
    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
    TextReadingStyle withSize(int value) { return new TextReadingStyle(value, spacing, font, paper, ink, customPaper, customInk); }
    TextReadingStyle withSpacing(int value) { return new TextReadingStyle(size, value, font, paper, ink, customPaper, customInk); }
    TextReadingStyle withFont(int value) { return new TextReadingStyle(size, spacing, value, paper, ink, customPaper, customInk); }
    TextReadingStyle withPaper(int value) { return new TextReadingStyle(size, spacing, font, value, ink, customPaper, customInk); }
    TextReadingStyle withInk(int value) { return new TextReadingStyle(size, spacing, font, paper, value, customPaper, customInk); }
    TextReadingStyle withCustomPaper(int value) { return new TextReadingStyle(size, spacing, font, CUSTOM, ink, value, customInk); }
    TextReadingStyle withCustomInk(int value) { return new TextReadingStyle(size, spacing, font, paper, CUSTOM, customPaper, value); }
    String family() { return font == 1 ? "sans-serif" : font == 2 ? "monospace" : "serif"; }
    float lineSpacing() { return spacing / 100f; }
    int paperColor(int systemPaper) {
        switch (paper) { case 1: return 0xfff5ebd6; case 2: return 0xffffffff; case 3: return 0xff202723; case CUSTOM: return customPaper; default: return systemPaper; }
    }
    int inkColor(int systemPaper, int systemInk) {
        switch (ink) {
            case 1: return DARK_INK; case 2: return 0xff594231; case 3: return LIGHT_INK; case CUSTOM: return customInk;
            default:
                if (paper == 0) return systemInk;
                int background = paperColor(systemPaper);
                return contrast(background, DARK_INK) >= contrast(background, LIGHT_INK) ? DARK_INK : LIGHT_INK;
        }
    }
    static String hex(int color) { return String.format(Locale.ROOT, "#%06X", color & 0xffffff); }
    static int parseHex(String value) {
        String s = value == null ? "" : value.trim(); if (s.startsWith("#")) s = s.substring(1);
        if (s.length() != 6) throw new IllegalArgumentException("请输入 6 位颜色，例如 #F5EBD6");
        for (int i = 0; i < s.length(); i++) if (Character.digit(s.charAt(i), 16) < 0) throw new IllegalArgumentException("请输入 6 位颜色，例如 #F5EBD6");
        try { return 0xff000000 | Integer.parseInt(s, 16); }
        catch (NumberFormatException invalid) { throw new IllegalArgumentException("请输入 6 位颜色，例如 #F5EBD6"); }
    }
    static double contrast(int a, int b) {
        double x = luminance(a), y = luminance(b); return (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
    }
    private static double luminance(int color) {
        return .2126 * channel((color >> 16) & 255) + .7152 * channel((color >> 8) & 255) + .0722 * channel(color & 255);
    }
    private static double channel(int c) { double v = c / 255d; return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }
}
