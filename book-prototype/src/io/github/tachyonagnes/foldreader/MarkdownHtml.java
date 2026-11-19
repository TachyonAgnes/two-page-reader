// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** A deliberately small Markdown subset. Unsupported inline markup remains visible. */
final class MarkdownHtml {
    private MarkdownHtml() { }
    static String convert(String source) {
        StringBuilder html = new StringBuilder(); boolean code = false;
        for (String line : source.split("\n", -1)) {
            if (line.trim().startsWith("```")) { html.append(code ? "</pre>" : "<pre>"); code = !code; continue; }
            String escaped = escape(line);
            if (code) { html.append(escaped).append('\n'); continue; }
            int marks = 0; while (marks < line.length() && line.charAt(marks) == '#') marks++;
            if (marks > 0 && marks <= 6 && marks < line.length() && line.charAt(marks) == ' ') {
                int size = Math.min(6, marks); html.append("<h").append(size).append('>')
                        .append(inline(escape(line.substring(marks + 1)))).append("</h").append(size).append('>');
            } else if (line.startsWith("> ")) html.append("<blockquote>").append(inline(escape(line.substring(2)))).append("</blockquote>");
            else if (line.startsWith("- ") || line.startsWith("* ")) html.append("<p>• ").append(inline(escape(line.substring(2)))).append("</p>");
            else if (line.trim().isEmpty()) html.append("<br>");
            else html.append("<p>").append(inline(escaped)).append("</p>");
        }
        if (code) html.append("</pre>"); return html.toString();
    }
    private static String inline(String value) {
        StringBuilder out = new StringBuilder(); int i = 0;
        while (i < value.length()) {
            if (value.startsWith("**", i)) {
                int end = value.indexOf("**", i + 2);
                if (end > i + 2) { out.append("<b>").append(value, i + 2, end).append("</b>"); i = end + 2; continue; }
            }
            if (value.charAt(i) == '`') {
                int end = value.indexOf('`', i + 1);
                if (end > i + 1) { out.append("<tt>").append(value, i + 1, end).append("</tt>"); i = end + 1; continue; }
            }
            out.append(value.charAt(i++));
        }
        return out.toString();
    }
    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
