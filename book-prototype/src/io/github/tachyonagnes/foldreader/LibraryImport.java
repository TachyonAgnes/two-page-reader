// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Imports selected documents, making app-owned copies only when access cannot be persisted. */
public final class LibraryImport {
    private LibraryImport() { }
    public interface Source {
        String title(String uri);
        default String mime(String uri) { return ""; }
        InputStream open(String uri) throws IOException;
    }
    public static final class Selection {
        public final String uri;
        public final boolean persisted;
        public Selection(String uri, boolean persisted) { this.uri = uri; this.persisted = persisted; }
    }
    public static final class Result {
        public final int added, failed, copied;
        public final List<String> uris;
        Result(List<LibraryStore.Import> imports, int failed, int copied) {
            List<String> accepted = new ArrayList<>(imports.size());
            for (LibraryStore.Import item : imports) accepted.add(item.uri);
            this.uris = Collections.unmodifiableList(accepted);
            this.added = accepted.size();
            this.failed = failed;
            this.copied = copied;
        }
    }
    public static Result files(List<Selection> selections, Source source, LibraryFiles owned, LibraryStore catalog) {
        List<LibraryStore.Import> imports = new ArrayList<>(); int failed = 0, copied = 0;
        for (Selection selected : selections) {
            try {
                String name = source.title(selected.uri), copyName = null;
                DocumentFormat format = DocumentFormat.identify(name, source.mime(selected.uri));
                if (format == DocumentFormat.UNKNOWN) {
                    try (InputStream input = source.open(selected.uri)) { format = DocumentFormat.sniff(input); }
                }
                if (format == DocumentFormat.UNKNOWN) throw new IOException("不支持此文件格式");
                if (!selected.persisted) {
                    try (InputStream input = source.open(selected.uri)) {
                        if (input == null) throw new IOException("Unavailable document");
                        copyName = owned.copy(input, () -> true).getName(); copied++;
                    }
                }
                imports.add(new LibraryStore.Import(selected.uri, name, copyName, "", "单独添加", true, format));
            } catch (IOException | RuntimeException | OutOfMemoryError error) { failed++; }
        }
        for (String replaced : catalog.addAll(imports)) owned.remove(replaced);
        return new Result(imports, failed, copied);
    }
}
