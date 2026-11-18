// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.function.Consumer;

/** One initial owner. Each retain must have one close; disposal follows the last reader. */
public final class SharedResource<T> implements AutoCloseable {
    private final T value;
    private final Consumer<T> dispose;
    private int owners = 1;
    public SharedResource(T value, Consumer<T> dispose) { this.value = value; this.dispose = dispose; }
    public synchronized SharedResource<T> retain() {
        if (owners == 0) throw new IllegalStateException("Resource already retired");
        owners++; return this;
    }
    public synchronized T value() {
        if (owners == 0) throw new IllegalStateException("Resource already retired");
        return value;
    }
    @Override public void close() {
        boolean last;
        synchronized (this) {
            if (owners == 0) throw new IllegalStateException("Resource released twice");
            last = --owners == 0;
        }
        if (last) dispose.accept(value);
    }
}
