// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** UI-thread cache. One document job at a time, visible tiles before the surrounding ring. */
final class MagnifierTiles<T> implements AutoCloseable {
    interface Loader<T> {
        // The completion runs on the UI thread, including cancellation and failure.
        void load(MagnifierTile tile, BooleanSupplier active, Consumer<T> completion);
    }
    private Loader<T> loader;
    private final Consumer<T> dispose;
    private final Runnable redraw;
    private final Map<MagnifierTile, T> images = new HashMap<>();
    private final Map<MagnifierTile, T> previousLevel = new HashMap<>();
    private final Set<MagnifierTile> failed = new HashSet<>();
    private final Set<MagnifierTile> retried = new HashSet<>();
    private Set<MagnifierTile> wanted = Collections.emptySet();
    private Set<MagnifierTile> onScreen = Collections.emptySet();
    private int pageWidth, pageHeight;
    private Request inFlight;
    private boolean closed;
    private static final class Request {
        final MagnifierTile tile;
        volatile boolean active = true;
        Request(MagnifierTile tile) { this.tile = tile; }
    }
    MagnifierTiles(Loader<T> loader, Consumer<T> dispose, Runnable redraw) {
        this.loader = loader; this.dispose = dispose; this.redraw = redraw;
    }
    T image(MagnifierTile key) { return images.get(key); }
    Iterable<Map.Entry<MagnifierTile, T>> previousLevel() { return previousLevel.entrySet(); }
    void resolution(int width, int height) {
        if (width == pageWidth && height == pageHeight) return;
        // During a pinch keep the last readable document tiles until their replacements arrive.
        if (!images.isEmpty() && (previousLevel.isEmpty() || images.keySet().containsAll(onScreen))) {
            release(previousLevel);
            for (MagnifierTile tile : onScreen) {
                T value = images.remove(tile);
                if (value != null) previousLevel.put(tile, value);
            }
        }
        clearRequests();
        pageWidth = width; pageHeight = height;
    }
    void use(Loader<T> source) {
        if (loader != source) { reset(); loader = source; }
    }

    void request(Set<MagnifierTile> visible, Set<MagnifierTile> nearby) {
        if (closed) return;
        onScreen = visible;
        if (!previousLevel.isEmpty() && images.keySet().containsAll(visible)) release(previousLevel);
        // Limit the current level to 24 MiB on typical displays. Always admit the visible pixels.
        Set<MagnifierTile> requested = new LinkedHashSet<>(visible);
        for (MagnifierTile tile : nearby) {
            if (requested.size() >= 42) break;
            requested.add(tile);
        }
        wanted = requested;
        if (inFlight != null && !wanted.contains(inFlight.tile)) inFlight.active = false;
        for (Iterator<Map.Entry<MagnifierTile, T>> it = images.entrySet().iterator(); it.hasNext();) {
            Map.Entry<MagnifierTile, T> entry = it.next();
            if (!wanted.contains(entry.getKey())) { dispose.accept(entry.getValue()); it.remove(); }
        }
        failed.retainAll(wanted); retried.retainAll(wanted);
        next();
    }
    private void next() {
        if (closed || inFlight != null) return;
        for (MagnifierTile tile : wanted) {
            if (images.containsKey(tile) || failed.contains(tile)) continue;
            Request request = new Request(tile);
            inFlight = request;
            loader.load(tile, () -> request.active, value -> {
                inFlight = null;
                if (request.active && !closed) {
                    if (value == null) { if (!retried.add(tile)) failed.add(tile); }
                    else { images.put(tile, value); redraw.run(); }
                } else if (value != null) dispose.accept(value);
                next();
            });
            break;
        }
    }
    private void release(Map<MagnifierTile, T> values) {
        for (T image : values.values()) dispose.accept(image);
        values.clear();
    }
    private void clearRequests() {
        if (inFlight != null) inFlight.active = false;
        wanted = onScreen = Collections.emptySet(); failed.clear(); retried.clear();
        release(images);
    }
    private void reset() { clearRequests(); release(previousLevel); }
    @Override public void close() { closed = true; reset(); }
}
