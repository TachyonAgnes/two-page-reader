// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Remembers only the origin of a consecutive group of jumps, for a short idle period. */
final class JumpHistory {
    static final long IDLE_MS = 15_000;
    static final class Origin {
        final int page, textOffset;
        Origin(int page, int textOffset) { this.page = page; this.textOffset = textOffset; }
    }
    private Origin origin;
    private long deadline = -1;
    boolean active() { return origin != null; }
    Origin origin() { return origin; }
    void record(int page, int textOffset) {
        if (origin == null) origin = new Origin(page, textOffset);
        deadline = -1;
    }
    void pause() { if (origin != null) deadline = -1; }
    void arm(long now) { if (origin != null) deadline = now + IDLE_MS; }
    boolean expire(long now) {
        if (origin != null && deadline >= 0 && now >= deadline) { clear(); return true; }
        return false;
    }
    Origin take() { Origin value = origin; clear(); return value; }
    void clear() { origin = null; deadline = -1; }
}
