// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Walk only the user-selected document tree; tolerate unavailable folders and cycles. */
public final class LibraryScan {
    private LibraryScan() { }
    public interface Source { List<Node> children(String folderId) throws IOException; }
    public static final class Node {
        public final String id, uri, name, mime;
        public final boolean directory;
        public Node(String id, String uri, String name, boolean directory, String mime) {
            this.id = id; this.uri = uri; this.name = name == null ? "未命名" : name; this.directory = directory; this.mime = mime == null ? "" : mime;
        }
    }
    public static final class Result {
        public final List<LibraryStore.Import> books;
        public final int failures;
        Result(List<LibraryStore.Import> books, int failures) { this.books = books; this.failures = failures; }
    }
    private static final class Folder {
        final String id, label;
        Folder(String id, String label) { this.id = id; this.label = label; }
    }
    public static Result walk(String tree, String rootId, String rootLabel, Source source) {
        ArrayDeque<Folder> pending = new ArrayDeque<>(); pending.add(new Folder(rootId, rootLabel));
        Set<String> visited = new HashSet<>(); Map<String, LibraryStore.Import> found = new LinkedHashMap<>(); int failures = 0;
        while (!pending.isEmpty()) {
            Folder folder = pending.removeFirst(); if (!visited.add(folder.id)) continue;
            try {
                List<Node> children = source.children(folder.id);
                if (children == null) { failures++; continue; }
                String folderKey = tree.length() + ":" + tree + folder.id;
                for (Node item : children) {
                    if (item.directory) {
                        if (item.id != null && !visited.contains(item.id)) pending.addLast(new Folder(item.id, folder.label + " / " + item.name));
                    } else if (item.uri != null && ("application/pdf".equalsIgnoreCase(item.mime) || item.name.toLowerCase(Locale.ROOT).endsWith(".pdf"))) {
                        if (!found.containsKey(item.uri)) found.put(item.uri, new LibraryStore.Import(item.uri, item.name, null, folderKey, folder.label));
                    }
                }
            } catch (IOException | RuntimeException unavailable) { failures++; }
        }
        return new Result(new ArrayList<>(found.values()), failures);
    }
}
