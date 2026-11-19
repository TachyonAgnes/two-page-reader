// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.Locale;

/** Formats the prototype can import; EPUB support is currently text-only. */
public enum DocumentFormat {
    PDF, EPUB, TEXT, MARKDOWN, UNKNOWN;

    public static DocumentFormat identify(String name, String mime) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        String m = mime == null ? "" : mime.toLowerCase(Locale.ROOT).split(";", 2)[0].trim();
        if (n.endsWith(".pdf")) return PDF;
        if (n.endsWith(".epub")) return EPUB;
        if (n.endsWith(".md") || n.endsWith(".markdown") || n.endsWith(".mdown")) return MARKDOWN;
        if (n.endsWith(".txt")) return TEXT;
        if (m.equals("application/pdf")) return PDF;
        if (m.equals("application/epub+zip") || m.equals("application/x-epub+zip")) return EPUB;
        if (m.equals("text/markdown") || m.equals("text/x-markdown") || m.equals("text/x-web-markdown") || m.equals("application/x-markdown")) return MARKDOWN;
        if (m.equals("text/plain")) return TEXT;
        return UNKNOWN;
    }
    public boolean reflowable() { return this == EPUB || this == TEXT || this == MARKDOWN; }
    public String label() { return this == TEXT ? "TXT" : this == MARKDOWN ? "MD" : name(); }
}
