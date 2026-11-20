// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Retains a stable spread while a separate inspection view is open. */
final class PageSnapshot<T> implements AutoCloseable {
    private final SharedResource<T> images;
    final int left, right;
    final boolean single;
    final float ratio;
    final PageBody leftBody, rightBody;
    private boolean closed;
    PageSnapshot(SharedResource<T> images, int left, int right, boolean single, float ratio, PageBody leftBody, PageBody rightBody) {
        this.images = images.retain(); this.left = left; this.right = right; this.single = single; this.ratio = ratio;
        this.leftBody = leftBody; this.rightBody = rightBody;
    }
    synchronized T pages() { if (closed) throw new IllegalStateException("Snapshot closed"); return images.value(); }
    @Override public synchronized void close() { if (!closed) { closed = true; images.close(); } }
}
