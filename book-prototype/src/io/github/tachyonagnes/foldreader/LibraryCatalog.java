// SPDX-License-Identifier: GPL-3.0-or-later
// Filtering and ordering concepts adapted from MJ PDF HomeLibraryController.kt and HomeModels.kt.
package io.github.tachyonagnes.foldreader;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class LibraryCatalog {
    private LibraryCatalog() { }
    public enum Status {
        UNSET("未设置"), TO_READ("想读"), READING("在读"), ON_HOLD("搁置"), COMPLETED("已读"), ABANDONED("弃读");
        public final String label;
        Status(String label) { this.label = label; }
    }
    public enum Filter { RECENT, ALL, FAVORITE, TO_READ, READING, ON_HOLD, COMPLETED, ABANDONED }
    public static List<LibraryStore.Book> select(List<LibraryStore.Book> all, Filter filter, String query, boolean byName, String folder) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<LibraryStore.Book> result = new ArrayList<>();
        for (LibraryStore.Book book : all) {
            if (folder != null && !folder.equals(book.folderKey)) continue;
            if (!book.title.toLowerCase(Locale.ROOT).contains(needle)) continue;
            if (filter == Filter.RECENT && book.lastOpened <= 0) continue;
            if (filter == Filter.FAVORITE && !book.favorite) continue;
            if (filter == Filter.TO_READ && book.status != Status.TO_READ) continue;
            if (filter == Filter.READING && book.status != Status.READING) continue;
            if (filter == Filter.ON_HOLD && book.status != Status.ON_HOLD) continue;
            if (filter == Filter.COMPLETED && book.status != Status.COMPLETED) continue;
            if (filter == Filter.ABANDONED && book.status != Status.ABANDONED) continue;
            result.add(book);
        }
        result.sort((a, b) -> {
            if (!byName) { int time = Long.compare(b.lastOpened, a.lastOpened); if (time != 0) return time; }
            int title = String.CASE_INSENSITIVE_ORDER.compare(a.title, b.title); return title != 0 ? title : a.uri.compareTo(b.uri);
        });
        return result;
    }
}
