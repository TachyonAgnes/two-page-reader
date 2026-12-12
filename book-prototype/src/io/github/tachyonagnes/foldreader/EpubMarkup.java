// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Removes unsupported embedded material in linear time before Android's HTML-to-text conversion. */
final class EpubMarkup {
    private EpubMarkup() { }
    static String clean(String html) {
        StringBuilder out = new StringBuilder(html.length()); int pos = 0;
        while (pos < html.length()) {
            int start = html.indexOf('<', pos);
            if (start < 0) { out.append(html, pos, html.length()); break; }
            out.append(html, pos, start);
            String tag = tag(html, start, "head") ? "head" : tag(html, start, "script") ? "script" :
                    tag(html, start, "style") ? "style" : tag(html, start, "svg") ? "svg" : tag(html, start, "img") ? "img" : null;
            if (tag == null) { out.append('<'); pos = start + 1; continue; }
            int end = endOfTag(html, start + 1);
            if (end < 0) { out.append(html, start, html.length()); break; }
            if (tag.equals("img")) { out.append(Language.text("<p>[插图暂不支持]</p>")); pos = end + 1; continue; }
            int close = closing(html, end + 1, tag);
            if (tag.equals("svg")) out.append(Language.text("<p>[矢量插图暂不支持]</p>"));
            if (close < 0) break;
            int closeEnd = endOfTag(html, close + 2);
            if (closeEnd < 0) break;
            pos = closeEnd + 1;
        }
        return out.toString();
    }
    private static boolean tag(String html, int at, String name) {
        int end = at + 1 + name.length();
        if (end >= html.length() || !html.regionMatches(true, at + 1, name, 0, name.length())) return false;
        char next = html.charAt(end); return next == '>' || next == '/' || Character.isWhitespace(next);
    }
    private static int endOfTag(String html, int pos) {
        char quote = 0;
        for (int i = pos; i < html.length(); i++) {
            char c = html.charAt(i);
            if (quote != 0) { if (c == quote) quote = 0; }
            else if (c == '\'' || c == '"') quote = c;
            else if (c == '>') return i;
        }
        return -1;
    }
    private static int closing(String html, int pos, String name) {
        for (int at = html.indexOf('<', pos); at >= 0; at = html.indexOf('<', at + 1)) {
            int end = at + 2 + name.length();
            if (at + 1 < html.length() && html.charAt(at + 1) == '/' && end < html.length() &&
                    html.regionMatches(true, at + 2, name, 0, name.length())) {
                char next = html.charAt(end); if (next == '>' || Character.isWhitespace(next)) return at;
            }
        }
        return -1;
    }
}
