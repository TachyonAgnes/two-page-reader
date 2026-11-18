// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.function.Consumer;

/** Worker-owned graphics lifetime: partial creation and draw failures always tear down once. */
final class SafeRender implements AutoCloseable {
    interface Driver { void create() throws Exception; void draw() throws Exception; void destroy(); }
    private final Driver driver;
    private final Consumer<Throwable> onFailure;
    private boolean created, needsCleanup, failed, closed;
    SafeRender(Driver driver, Consumer<Throwable> onFailure) { this.driver = driver; this.onFailure = onFailure; }
    boolean render() {
        if (failed || closed) return false;
        try {
            if (!created) { needsCleanup = true; driver.create(); created = true; }
            driver.draw(); return true;
        } catch (Exception | OutOfMemoryError | LinkageError error) {
            failed = true; cleanup(error); onFailure.accept(error); return false;
        }
    }
    private void cleanup(Throwable original) {
        if (!needsCleanup) return;
        needsCleanup = false; created = false;
        try { driver.destroy(); } catch (RuntimeException | OutOfMemoryError | LinkageError error) {
            if (original != null) original.addSuppressed(error);
        }
    }
    @Override public void close() { if (!closed) { closed = true; cleanup(null); } }
}
