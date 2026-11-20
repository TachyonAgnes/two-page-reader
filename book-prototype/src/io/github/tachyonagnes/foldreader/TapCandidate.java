// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Recognizes an unmoved single-finger tap without interfering with the active gesture. */
final class TapCandidate {
    private final float slop;
    private float startX, startY;
    private boolean active;
    TapCandidate(float slop) { this.slop = Math.max(0, slop); }
    void down(float x, float y, boolean enabled) { startX = x; startY = y; active = enabled; }
    void move(float x, float y) { if (Math.hypot(x - startX, y - startY) > slop) active = false; }
    void cancel() { active = false; }
    boolean up(float x, float y) { move(x, y); boolean result = active; active = false; return result; }
    float startX() { return startX; }
}
