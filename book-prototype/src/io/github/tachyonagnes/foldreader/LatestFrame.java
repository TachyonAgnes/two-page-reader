// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Single-slot mailbox takes ownership, retiring skipped frames instead of queueing stale work. */
public final class LatestFrame<T extends AutoCloseable> implements AutoCloseable {
    private T pending;
    private boolean closed;
    public void offer(T next) {
        T retired;
        synchronized (this) {
            retired = closed ? next : pending;
            if (!closed) pending = next;
        }
        retire(retired);
    }
    public synchronized T take() { T result = pending; pending = null; return result; }
    public void clear() { retire(take()); }
    @Override public void close() {
        T retired;
        synchronized (this) { closed = true; retired = pending; pending = null; }
        retire(retired);
    }
    private void retire(T value) {
        if (value != null) try { value.close(); } catch (Exception failure) { throw new IllegalStateException(failure); }
    }
}
