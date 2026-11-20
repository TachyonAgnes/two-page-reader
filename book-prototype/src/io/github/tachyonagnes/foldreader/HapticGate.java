// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Limits movement feedback to discrete ticks while the sampled area moves. */
final class HapticGate {
    private static final long INTERVAL_MS = 250;
    private long last;
    private boolean started;
    boolean allow(long now) {
        if (started && now - last < INTERVAL_MS) return false;
        last = now; started = true; return true;
    }
    void reset() { started = false; }
}
