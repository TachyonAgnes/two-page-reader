// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/** Local, atomic metadata only. Source files are never changed by this catalog. */
public final class LibraryStore {
    private static final Object LOCK = new Object();
    private static final Set<Runnable> LISTENERS = new CopyOnWriteArraySet<>();
    private static final String INDEX = "sources", MIGRATED = "migrated.v1";
    private final SharedPreferences prefs;
    public LibraryStore(SharedPreferences prefs) { this.prefs = prefs; }
    public static void listen(Runnable callback) { LISTENERS.add(callback); }
    public static void unlisten(Runnable callback) { LISTENERS.remove(callback); }
    private static void changed() {
        for (Runnable listener : LISTENERS) try { listener.run(); } catch (RuntimeException ignored) { }
    }
    private static String key(String uri) { return "book." + uri.length() + ":" + uri + "."; }
    private static String clean(String title) { return title == null || title.trim().isEmpty() ? "未命名 PDF" : title.trim(); }
    public static final class Import {
        public final String uri, title, copyName, folderKey, folderTitle;
        public final boolean replaceCopy;
        public final DocumentFormat format;
        public Import(String uri, String title, String copyName, String folderKey, String folderTitle) {
            this(uri, title, copyName, folderKey, folderTitle, false);
        }
        public Import(String uri, String title, String copyName, String folderKey, String folderTitle, boolean replaceCopy) {
            this(uri, title, copyName, folderKey, folderTitle, replaceCopy, DocumentFormat.identify(title, null));
        }
        public Import(String uri, String title, String copyName, String folderKey, String folderTitle, boolean replaceCopy, DocumentFormat format) {
            this.uri = uri; this.title = clean(title); this.copyName = copyName;
            this.folderKey = folderKey == null ? "" : folderKey; this.folderTitle = folderTitle == null ? "单独添加" : folderTitle;
            this.replaceCopy = replaceCopy; this.format = format == null ? DocumentFormat.UNKNOWN : format;
        }
    }
    public static final class Book {
        public final String uri, title, copyName, folderKey, folderTitle;
        public final int page, pages;
        public final long lastOpened;
        public final boolean favorite;
        public final LibraryCatalog.Status status;
        Book(String uri, String title, String copyName, String folderKey, String folderTitle, int page, int pages,
             long lastOpened, boolean favorite, LibraryCatalog.Status status) {
            this.uri = uri; this.title = clean(title); this.copyName = copyName; this.folderKey = folderKey; this.folderTitle = folderTitle;
            this.pages = Math.max(0, pages); this.page = this.pages > 0 ? Math.max(0, Math.min(this.pages - 1, page)) : Math.max(0, page);
            this.lastOpened = Math.max(0, lastOpened); this.favorite = favorite; this.status = status;
        }
    }
    private Set<String> ids() { return new HashSet<>(prefs.getStringSet(INDEX, Collections.emptySet())); }
    private boolean contains(String uri) { return prefs.getStringSet(INDEX, Collections.emptySet()).contains(uri); }
    private Book read(String uri) {
        String k = key(uri); LibraryCatalog.Status status;
        try { status = LibraryCatalog.Status.valueOf(prefs.getString(k + "status", "UNSET")); }
        catch (IllegalArgumentException | NullPointerException invalid) { status = LibraryCatalog.Status.UNSET; }
        return new Book(uri, prefs.getString(k + "title", "未命名 PDF"), prefs.getString(k + "copy", null),
                prefs.getString(k + "folder", ""), prefs.getString(k + "folderTitle", "单独添加"),
                prefs.getInt(k + "page", 0), prefs.getInt(k + "pages", 0), prefs.getLong(k + "opened", 0),
                prefs.getBoolean(k + "favorite", false), status);
    }
    private void write(SharedPreferences.Editor edit, Book b) {
        String k = key(b.uri); edit.putString(k + "title", b.title).putString(k + "copy", b.copyName)
                .putString(k + "folder", b.folderKey).putString(k + "folderTitle", b.folderTitle)
                .putInt(k + "page", b.page).putInt(k + "pages", b.pages).putLong(k + "opened", b.lastOpened)
                .putBoolean(k + "favorite", b.favorite).putString(k + "status", b.status.name());
    }
    public Book find(String uri) { synchronized (LOCK) { return uri != null && contains(uri) ? read(uri) : null; } }
    public DocumentFormat format(String uri) {
        synchronized (LOCK) {
            if (uri == null || !contains(uri)) return DocumentFormat.UNKNOWN;
            try {
                String stored = prefs.getString(key(uri) + "format", "");
                if (!stored.isEmpty()) return DocumentFormat.valueOf(stored);
            } catch (IllegalArgumentException ignored) { }
            DocumentFormat detected = DocumentFormat.identify(read(uri).title, null);
            return detected == DocumentFormat.UNKNOWN ? DocumentFormat.PDF : detected;
        }
    }
    public List<Book> all() {
        synchronized (LOCK) { List<Book> result = new ArrayList<>(); for (String uri : ids()) result.add(read(uri)); return result; }
    }
    /** Returns replaced app-private copy names for safe cleanup after the metadata transaction. */
    public List<String> addAll(List<Import> imports) {
        List<String> replaced = new ArrayList<>();
        synchronized (LOCK) {
            Set<String> ids = ids(); Map<String, Book> updates = new HashMap<>(); Map<String, DocumentFormat> formats = new HashMap<>();
            for (Import item : imports) {
                if (item.uri == null || item.uri.isEmpty() || item.uri.equals("demo")) continue;
                Book old = updates.containsKey(item.uri) ? updates.get(item.uri) : ids.contains(item.uri) ? read(item.uri) : null;
                String copy = item.replaceCopy || item.copyName != null ? item.copyName : old == null ? null : old.copyName;
                if (old != null && old.copyName != null && !old.copyName.equals(copy)) replaced.add(old.copyName);
                String folder = old != null && item.folderKey.isEmpty() ? old.folderKey : item.folderKey;
                String folderTitle = old != null && item.folderKey.isEmpty() ? old.folderTitle : item.folderTitle;
                Book next = new Book(item.uri, item.title, copy, folder, folderTitle, old == null ? 0 : old.page, old == null ? 0 : old.pages,
                        old == null ? 0 : old.lastOpened, old != null && old.favorite, old == null ? LibraryCatalog.Status.UNSET : old.status);
                updates.put(item.uri, next); ids.add(item.uri);
                if (item.format != DocumentFormat.UNKNOWN) formats.put(item.uri, item.format);
            }
            if (updates.isEmpty()) return replaced;
            SharedPreferences.Editor edit = prefs.edit().putStringSet(INDEX, ids); for (Book book : updates.values()) write(edit, book);
            for (Map.Entry<String, DocumentFormat> entry : formats.entrySet()) edit.putString(key(entry.getKey()) + "format", entry.getValue().name());
            edit.apply();
        }
        changed(); return replaced;
    }
    public void migrateLegacy(String source, int page) {
        boolean changed = false;
        synchronized (LOCK) {
            if (prefs.getBoolean(MIGRATED, false)) return;
            SharedPreferences.Editor edit = prefs.edit().putBoolean(MIGRATED, true); Set<String> ids = ids();
            if (source != null && !source.isEmpty() && !source.equals("demo") && !ids.contains(source)) {
                ids.add(source); edit.putStringSet(INDEX, ids);
                write(edit, new Book(source, "上次阅读的 PDF", null, "", "单独添加", page, 0, System.currentTimeMillis(), false, LibraryCatalog.Status.READING));
                changed = true;
            }
            edit.apply();
        }
        if (changed) changed();
    }
    public void opened(String uri, String title, int page, int pages, long time) {
        if (uri == null || uri.isEmpty() || uri.equals("demo")) return;
        synchronized (LOCK) {
            Set<String> ids = ids(); Book old = ids.contains(uri) ? read(uri) : null; ids.add(uri);
            LibraryCatalog.Status status = old == null || old.status == LibraryCatalog.Status.UNSET || old.status == LibraryCatalog.Status.TO_READ ? LibraryCatalog.Status.READING : old.status;
            Book b = new Book(uri, title, old == null ? null : old.copyName, old == null ? "" : old.folderKey,
                    old == null ? "单独添加" : old.folderTitle, page, pages, time, old != null && old.favorite, status);
            SharedPreferences.Editor edit = prefs.edit().putStringSet(INDEX, ids); write(edit, b); edit.apply();
        }
        changed();
    }
    public void saveProgress(String uri, int page, int pages) { update(uri, page, pages, null, null); }
    public void favorite(String uri, boolean value) { update(uri, -1, -1, value, null); }
    public void status(String uri, LibraryCatalog.Status value) { update(uri, -1, -1, null, value); }
    private void update(String uri, int page, int pages, Boolean favorite, LibraryCatalog.Status status) {
        synchronized (LOCK) {
            if (uri == null || !contains(uri)) return;
            Book b = read(uri);
            Book next = new Book(uri, b.title, b.copyName, b.folderKey, b.folderTitle, page < 0 ? b.page : page, pages < 0 ? b.pages : pages,
                    b.lastOpened, favorite == null ? b.favorite : favorite, status == null ? b.status : status);
            SharedPreferences.Editor edit = prefs.edit(); write(edit, next); edit.apply();
        }
        changed();
    }
    public Book remove(String uri) {
        Book removed;
        synchronized (LOCK) {
            Set<String> ids = ids(); if (uri == null || !ids.remove(uri)) return null;
            removed = read(uri); String k = key(uri); SharedPreferences.Editor edit = prefs.edit().putStringSet(INDEX, ids);
            for (String field : new String[] {"title", "copy", "folder", "folderTitle", "page", "pages", "opened", "favorite", "status", "format"}) edit.remove(k + field);
            edit.apply();
        }
        changed(); return removed;
    }
}
