// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** A seek gesture previews a page without changing the open spread until committed. */
final class PageScrub {
    private SpreadState document;
    private int target;
    void begin(SpreadState state, int page) { document = state; preview(page); }
    boolean active() { return document != null; }
    int preview(int page) {
        if (document == null) return -1;
        target = Math.max(0, Math.min(document.pageCount - 1, page)); return target;
    }
    int finish(SpreadState current, boolean cancelled) {
        int selected = document != null && current == document && !cancelled ? target : -1;
        document = null; return selected;
    }
    void cancel() { document = null; }
    /** Focus may change without changing the visible spread; return whether it must be rerendered. */
    static boolean jump(SpreadState state, int page) {
        int left = state.leftPage(), right = state.rightPage();
        state.jumpTo(page); return left != state.leftPage() || right != state.rightPage();
    }
}
