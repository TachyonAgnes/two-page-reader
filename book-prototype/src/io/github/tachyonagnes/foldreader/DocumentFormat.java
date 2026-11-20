// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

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
    /** Detect extensionless books with unknown provider MIME, using a bounded ZIP inspection. */
    public static DocumentFormat sniff(InputStream source) throws IOException {
        if (source == null) return UNKNOWN;
        BufferedInputStream in = new BufferedInputStream(source); in.mark(1024);
        byte[] header = new byte[512]; int count = 0, part;
        while (count < header.length && (part = in.read(header, count, header.length - count)) > 0) count += part;
        in.reset();
        if (count <= 0) return UNKNOWN;
        String prefix = new String(header, 0, count, StandardCharsets.ISO_8859_1);
        if (count < 4 || header[0] != 'P' || header[1] != 'K' || header[2] != 3 || header[3] != 4)
            return prefix.contains("%PDF-") ? PDF : UNKNOWN;
        InputStream borrowed = new java.io.FilterInputStream(in) { @Override public void close() { } };
        try (ZipInputStream zip = new ZipInputStream(borrowed)) {
            byte[] buffer = new byte[8192]; int inspected = 0;
            for (int i = 0; i < 128 && inspected < 2 * 1024 * 1024; i++) {
                ZipEntry entry = zip.getNextEntry(); if (entry == null) break;
                if ("META-INF/container.xml".equals(entry.getName())) return EPUB;
                boolean mimetype = "mimetype".equals(entry.getName()); ByteArrayOutputStream content = mimetype ? new ByteArrayOutputStream() : null;
                int n;
                while (inspected < 2 * 1024 * 1024 && (n = zip.read(buffer, 0, Math.min(buffer.length, 2 * 1024 * 1024 - inspected))) != -1) {
                    inspected += n;
                    if (mimetype) { if (content.size() + n <= 64) content.write(buffer, 0, n); else mimetype = false; }
                }
                if (mimetype && "application/epub+zip".equals(new String(content.toByteArray(), StandardCharsets.US_ASCII).trim())) return EPUB;
            }
        }
        return UNKNOWN;
    }
}
