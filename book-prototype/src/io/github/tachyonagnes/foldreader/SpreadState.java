// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Pure page navigation. Zero-based PDF pages; -1 is an intentional blank. */
public final class SpreadState {
    public final int pageCount;
    public boolean turning;
    public float progress;
    public int direction;
    private boolean coverAlone;
    private boolean single;
    private int start;
    private int focus;

    public SpreadState(int count, boolean coverAlone) {
        if (count < 1) throw new IllegalArgumentException("A document needs a page");
        pageCount = count;
        this.coverAlone = coverAlone;
        jumpTo(0);
    }
    private int valid(int page) { return page >= 0 && page < pageCount ? page : -1; }
    private int step() { return single ? 1 : 2; }
    private int firstStart() { return !single && coverAlone ? -1 : 0; }
    public boolean isSinglePage() { return single; }
    public boolean isCoverAlone() { return coverAlone; }
    public int focusedPage() { return focus; }
    public int leftPage() { return valid(start); }
    public int rightPage() { return single ? -1 : valid(start + 1); }
    public boolean canTurn(int d) {
        return d == 1 ? start + step() < pageCount : d == -1 && start > firstStart();
    }
    public boolean begin(int d) {
        if (turning || !canTurn(d)) return false;
        turning = true; direction = d; progress = 0;
        return true;
    }
    public void setProgress(float value) {
        if (turning && Float.isFinite(value)) progress = Math.max(0, Math.min(1, value));
    }
    public void settle(boolean complete) {
        if (!turning) return;
        if (complete) { start += direction * step(); focus = Math.max(0, start); }
        cancel();
    }
    public void cancel() { turning = false; progress = 0; direction = 0; }
    public void jumpTo(int page) {
        cancel();
        focus = Math.max(0, Math.min(pageCount - 1, page));
        start = single ? focus : coverAlone ? ((focus + 1) / 2) * 2 - 1 : (focus / 2) * 2;
    }
    boolean focusVisiblePage(int page) {
        if (turning || page < 0 || page == focus || (page != leftPage() && page != rightPage())) return false;
        focus = page;
        return true;
    }
    public void setSinglePage(boolean value) { single = value; jumpTo(focus); }
    public void setCoverAlone(boolean value) { coverAlone = value; jumpTo(focus); }
    public int frontPage() { return single || direction < 0 ? leftPage() : rightPage(); }
    public int backPage() { return valid(start + direction * step() + (direction < 0 && !single ? 1 : 0)); }
    public int underLeftPage() { return direction > 0 ? leftPage() : valid(start - step()); }
    public int underRightPage() { return direction < 0 ? rightPage() : valid(start + step() + (single ? 0 : 1)); }
}
