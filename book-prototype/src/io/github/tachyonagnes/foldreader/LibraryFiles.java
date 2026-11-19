// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.BooleanSupplier;

/** Owns only app-private fallback copies; never removes a user's selected source. */
public final class LibraryFiles {
    private final File directory;
    public LibraryFiles(File appFiles) { directory = new File(appFiles, "library-files"); }
    public File copy(InputStream input, BooleanSupplier active) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot create library storage");
        return DocumentFiles.copy(input, directory, active, ".bin").getCanonicalFile();
    }
    public File resolve(String name) {
        if (name == null || !name.startsWith("fold-reader-") || (!name.endsWith(".pdf") && !name.endsWith(".bin")) || !new File(name).getName().equals(name)) return null;
        try {
            File base = directory.getCanonicalFile(), file = new File(base, name).getCanonicalFile();
            return base.equals(file.getParentFile()) ? file : null;
        } catch (IOException invalid) { return null; }
    }
    public boolean remove(String name) { File file = resolve(name); return file != null && file.isFile() && file.delete(); }
}
