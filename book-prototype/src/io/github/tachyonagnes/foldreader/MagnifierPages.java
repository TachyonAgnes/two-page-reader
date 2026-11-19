// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.Collections;
import java.util.Map;
import java.util.function.Consumer;

/** Owns an optional high-resolution batch and a retained base spread. */
final class MagnifierPages<T> implements AutoCloseable {
    private final PageSnapshot<Map<Integer, T>> base;
    private final Consumer<T> dispose;
    private Map<Integer, T> enhanced = Collections.emptyMap();
    private boolean closed;
    MagnifierPages(PageSnapshot<Map<Integer, T>> base, Consumer<T> dispose) { this.base = base; this.dispose = dispose; }
    synchronized T page(int index) {
        if (closed) return null;
        T value = enhanced.get(index); return value != null ? value : base.pages().get(index);
    }
    /** Takes ownership even if the view has already closed. */
    synchronized void replace(Map<Integer, T> value) {
        if (closed) { release(value); return; }
        release(enhanced); enhanced = value;
    }
    private void release(Map<Integer, T> value) { for (T item : value.values()) dispose.accept(item); }
    @Override public synchronized void close() {
        if (closed) return; closed = true; release(enhanced); enhanced = Collections.emptyMap(); base.close();
    }
}
