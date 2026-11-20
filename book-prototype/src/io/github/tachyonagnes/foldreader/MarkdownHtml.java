// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Converts a conservative Markdown subset to the tags Android's Html reader understands. */
final class MarkdownHtml {
    private MarkdownHtml() { }

    static String convert(String source) {
        StringBuilder html = new StringBuilder(), paragraph = new StringBuilder();
        String[] lines = source.split("\n", -1);
        boolean code = false; char fence = 0; int fenceLength = 0;
        for (String line : lines) {
            String trimmed = line.trim();
            int run = fenceRun(trimmed);
            if (code) {
                if (run >= fenceLength && trimmed.charAt(0) == fence && trimmed.substring(run).trim().isEmpty()) {
                    html.append("</pre>"); code = false;
                } else html.append(escape(line)).append('\n');
                continue;
            }
            if (run >= 3) {
                flush(html, paragraph); code = true; fence = trimmed.charAt(0); fenceLength = run;
                html.append("<pre>"); continue;
            }
            if (trimmed.isEmpty()) { flush(html, paragraph); continue; }
            int heading = headingLength(line);
            if (heading > 0) {
                flush(html, paragraph);
                html.append("<h").append(heading).append('>').append(inline(line.substring(heading).trim()))
                        .append("</h").append(heading).append('>');
                continue;
            }
            if (trimmed.startsWith(">") && (trimmed.length() == 1 || Character.isWhitespace(trimmed.charAt(1)))) {
                flush(html, paragraph);
                html.append("<blockquote>").append(inline(trimmed.substring(1).trim())).append("</blockquote>");
                continue;
            }
            int item = listPrefix(trimmed);
            if (item > 0) {
                flush(html, paragraph);
                String marker = Character.isDigit(trimmed.charAt(0)) ? escape(trimmed.substring(0, item).trim()) : "•";
                html.append("<p>").append(marker).append(' ').append(inline(trimmed.substring(item).trim())).append("</p>");
                continue;
            }
            if (paragraph.length() > 0) paragraph.append(' ');
            paragraph.append(trimmed);
        }
        flush(html, paragraph);
        if (code) html.append("</pre>");
        return html.toString();
    }

    private static void flush(StringBuilder html, StringBuilder paragraph) {
        if (paragraph.length() == 0) return;
        html.append("<p>").append(inline(paragraph.toString())).append("</p>");
        paragraph.setLength(0);
    }
    private static int fenceRun(String text) {
        if (text.isEmpty() || (text.charAt(0) != '`' && text.charAt(0) != '~')) return 0;
        int count = 1; while (count < text.length() && text.charAt(count) == text.charAt(0)) count++;
        return count;
    }
    private static int headingLength(String line) {
        int n = 0; while (n < line.length() && line.charAt(n) == '#') n++;
        return n > 0 && n <= 6 && n < line.length() && Character.isWhitespace(line.charAt(n)) ? n : 0;
    }
    private static int listPrefix(String s) {
        if (s.length() >= 2 && (s.charAt(0) == '-' || s.charAt(0) == '*' || s.charAt(0) == '+') && Character.isWhitespace(s.charAt(1))) return 2;
        int i = 0; while (i < s.length() && i < 9 && Character.isDigit(s.charAt(i))) i++;
        return i > 0 && i + 1 < s.length() && (s.charAt(i) == '.' || s.charAt(i) == ')') && Character.isWhitespace(s.charAt(i + 1)) ? i + 2 : 0;
    }
    private static String inline(String text) {
        StringBuilder out = new StringBuilder(); int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length() && "\\`*_{}[]()#+-.!>".indexOf(text.charAt(i + 1)) >= 0) {
                out.append(escape(text.substring(i + 1, i + 2))); i += 2; continue;
            }
            if (c == '`') {
                int end = text.indexOf('`', i + 1);
                if (end > i + 1) { out.append("<tt>").append(escape(text.substring(i + 1, end))).append("</tt>"); i = end + 1; continue; }
            }
            if (c == '*' || c == '_') {
                int count = i + 1 < text.length() && text.charAt(i + 1) == c ? 2 : 1;
                String mark = count == 2 ? "" + c + c : "" + c;
                int end = text.indexOf(mark, i + count);
                // Underscores inside identifiers are literal, and unmatched markers stay visible.
                boolean identifier = c == '_' && i > 0 && Character.isLetterOrDigit(text.charAt(i - 1));
                if (!identifier && end > i + count && !Character.isWhitespace(text.charAt(i + count)) && !Character.isWhitespace(text.charAt(end - 1))) {
                    String tag = count == 2 ? "b" : "i";
                    out.append('<').append(tag).append('>').append(escape(text.substring(i + count, end))).append("</").append(tag).append('>');
                    i = end + count; continue;
                }
            }
            switch (c) {
                case '&': out.append("&amp;"); break;
                case '<': out.append("&lt;"); break;
                case '>': out.append("&gt;"); break;
                case '"': out.append("&quot;"); break;
                default: out.append(c);
            }
            i++;
        }
        return out.toString();
    }
    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
