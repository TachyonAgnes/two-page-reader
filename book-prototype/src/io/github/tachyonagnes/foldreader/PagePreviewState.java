// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.concurrent.atomic.AtomicInteger;

/** Coalesces scrub previews into at most one worker task, invalidating stale results. */
final class PagePreviewState {
    static final class Request {
        final int page, revision;
        Request(int page, int revision) { this.page = page; this.revision = revision; }
    }
    private final AtomicInteger revision = new AtomicInteger();
    private int page = -1;
    private boolean running;
    boolean request(int nextPage) {
        if (page == nextPage) return false;
        page = nextPage; revision.incrementAndGet(); return true;
    }
    int page() { return page; }
    boolean canBegin() { return page >= 0 && !running; }
    Request begin() {
        if (!canBegin()) return null;
        running = true; return new Request(page, revision.get());
    }
    boolean current(Request request) { return request != null && revision.get() == request.revision; }
    boolean finish(Request request) { running = false; return page >= 0 && !current(request); }
    void hide() { page = -1; revision.incrementAndGet(); }
}
