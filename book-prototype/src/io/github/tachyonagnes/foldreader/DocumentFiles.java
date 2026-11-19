// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.io.*;
import java.util.function.BooleanSupplier;

public final class DocumentFiles {
    private DocumentFiles() { }
    public static File copy(InputStream input, File directory, BooleanSupplier active) throws IOException {
        return copy(input, directory, active, ".pdf");
    }
    public static File copy(InputStream input, File directory, BooleanSupplier active, String suffix) throws IOException {
        if (!".pdf".equals(suffix) && !".bin".equals(suffix)) throw new IllegalArgumentException("Invalid temporary suffix");
        File file = File.createTempFile("fold-reader-", suffix, directory);
        boolean success = false;
        try (FileOutputStream output = new FileOutputStream(file)) {
            byte[] buffer = new byte[65536]; int count;
            while ((count = input.read(buffer)) != -1) {
                if (!active.getAsBoolean()) throw new InterruptedIOException("Document replaced");
                output.write(buffer, 0, count);
            }
            if (!active.getAsBoolean()) throw new InterruptedIOException("Document replaced");
            output.flush();
            success = true;
            return file;
        } finally { if (!success) file.delete(); }
    }
}
