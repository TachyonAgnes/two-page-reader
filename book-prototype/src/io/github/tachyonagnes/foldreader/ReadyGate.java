// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Keep loading until the current document generation has a presented frame. UI thread only. */
final class ReadyGate {
    private int waiting = -1;
    void await(int generation) { waiting = generation; }
    void clear() { waiting = -1; }
    boolean complete(int generation, boolean presented) {
        if (waiting == -1 || waiting != generation || !presented) return false;
        waiting = -1; return true;
    }
}
