// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Read a selected source or its app-private fallback. The returned stream/descriptor is caller-owned. */
final class LibraryAccess {
    private LibraryAccess() { }
    private static File copy(Context context, LibraryStore.Book book) {
        if (book == null || book.copyName == null) return null;
        File file = new LibraryFiles(context.getFilesDir()).resolve(book.copyName);
        return file != null && file.isFile() ? file : null;
    }
    static InputStream open(Context context, LibraryStore.Book book, Uri uri) throws IOException {
        File file = copy(context, book); if (file != null) return new FileInputStream(file);
        InputStream stream = context.getContentResolver().openInputStream(uri);
        if (stream == null) throw new IOException("Document is unavailable"); return stream;
    }
    static ParcelFileDescriptor descriptor(Context context, LibraryStore.Book book) throws IOException {
        File file = copy(context, book);
        ParcelFileDescriptor descriptor = file != null ? ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY) :
                context.getContentResolver().openFileDescriptor(Uri.parse(book.uri), "r");
        if (descriptor == null) throw new IOException("Document is unavailable"); return descriptor;
    }
}
