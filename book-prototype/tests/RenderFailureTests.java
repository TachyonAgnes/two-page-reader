// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercises the real worker on an EGL stub without a compatible window config. */
public final class RenderFailureTests {
    public static void main(String[] args) throws Exception {
        CountDownLatch fallback = new CountDownLatch(1); AtomicInteger recycled = new AtomicInteger();
        SharedResource<Map<Integer, Bitmap>> images = new SharedResource<>(Collections.emptyMap(), ignored -> recycled.incrementAndGet());
        CurlSurface first = new CurlSurface(null, 0, fallback::countDown, () -> {}, () -> {});
        SurfaceTexture one = new SurfaceTexture(1);
        first.onSurfaceTextureAvailable(one, 900, 1200);
        first.submit(new CurlSurface.Frame(new CurlFrameSpec(new SpreadState(4, true), .7f, 0), 450, 1200, images));
        if (!fallback.await(3, TimeUnit.SECONDS)) throw new AssertionError("No fallback for unavailable EGL config");
        if (EGL14.terminated != 1) throw new AssertionError("Partial EGL creation was not cleaned up");
        first.dispose(); first.onSurfaceTextureDestroyed(one); images.close();
        await(() -> one.released && recycled.get() == 1, "surface and frame retirement");

        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        EGL14.chooseEntered = entered; EGL14.unblockChoose = release;
        AtomicInteger staleFallback = new AtomicInteger(), lost = new AtomicInteger();
        CurlSurface second = new CurlSurface(null, 0, staleFallback::incrementAndGet, () -> {}, lost::incrementAndGet);
        SharedResource<Map<Integer, Bitmap>> next = new SharedResource<>(Collections.emptyMap(), ignored -> {});
        SurfaceTexture two = new SurfaceTexture(2);
        second.onSurfaceTextureAvailable(two, 900, 1200);
        second.submit(new CurlSurface.Frame(new CurlFrameSpec(new SpreadState(4, true), .7f, 0), 450, 1200, next));
        if (!entered.await(3, TimeUnit.SECONDS)) throw new AssertionError("Worker did not enter EGL");
        if (second.onSurfaceTextureDestroyed(two)) throw new AssertionError("Surface ownership was returned before worker stopped");
        if (two.released || lost.get() != 1) throw new AssertionError("Surface released while EGL worker still used it");
        release.countDown(); await(() -> two.released, "deferred surface release");
        if (staleFallback.get() != 0) throw new AssertionError("Lost surface caused a stale failure callback");
        second.dispose(); next.close();
        EGL14.chooseEntered = null; EGL14.unblockChoose = null;
        surfaceReplacementRace(); pauseResumeRace();
        System.out.println("PASS actual render worker: unavailable EGL fallback, cleanup and surface/lifecycle races");
    }
    private static void surfaceReplacementRace() throws Exception {
        CountDownLatch gate = new CountDownLatch(1); android.os.HandlerThread.startupGate = gate;
        CurlSurface view = new CurlSurface(null, 0, () -> {}, () -> {}, () -> {}); android.os.HandlerThread.startupGate = null;
        SurfaceTexture old = new SurfaceTexture(3), replacement = new SurfaceTexture(4);
        view.onSurfaceTextureAvailable(old, 900, 1200); view.onSurfaceTextureDestroyed(old);
        view.onSurfaceTextureAvailable(replacement, 900, 1200);
        AtomicInteger destroyed = new AtomicInteger(); installSession(view, replacement, destroyed);
        gate.countDown(); await(() -> old.released, "old surface release after replacement");
        if (destroyed.get() != 0) throw new AssertionError("Old surface teardown destroyed the new session");
        view.dispose(); view.onSurfaceTextureDestroyed(replacement);
        await(() -> destroyed.get() == 1 && replacement.released, "replacement session disposal");
    }
    private static void pauseResumeRace() throws Exception {
        CountDownLatch gate = new CountDownLatch(1); android.os.HandlerThread.startupGate = gate;
        CurlSurface view = new CurlSurface(null, 0, () -> {}, () -> {}, () -> {}); android.os.HandlerThread.startupGate = null;
        view.pauseReader(); view.resumeReader();
        AtomicInteger destroyed = new AtomicInteger(); installSession(view, new SurfaceTexture(5), destroyed);
        CountDownLatch drained = new CountDownLatch(1);
        ((android.os.Handler)field(view, "handler")).post(drained::countDown); gate.countDown();
        if (!drained.await(3, TimeUnit.SECONDS)) throw new AssertionError("Pause/resume queue did not drain");
        if (destroyed.get() != 0) throw new AssertionError("Stale pause destroyed the resumed session");
        view.dispose(); await(() -> destroyed.get() == 1, "resumed session disposal");
    }
    private static Object field(Object target, String name) throws Exception {
        java.lang.reflect.Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(target);
    }
    private static void set(Object target, String name, Object value) throws Exception {
        java.lang.reflect.Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); f.set(target, value);
    }
    private static void installSession(CurlSurface view, SurfaceTexture target, AtomicInteger destroyed) throws Exception {
        Object engine = field(view, "renderer");
        SafeRender session = new SafeRender(new SafeRender.Driver() {
            public void create() {} public void draw() {} public void destroy() { destroyed.incrementAndGet(); }
        }, error -> { throw new AssertionError(error); });
        if (!session.render()) throw new AssertionError("Could not prepare fake session");
        set(engine, "session", session); set(engine, "target", target);
    }
    private interface Condition { boolean ready(); }
    private static void await(Condition test, String message) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (!test.ready() && System.nanoTime() < end) Thread.sleep(5);
        if (!test.ready()) throw new AssertionError("Timed out: " + message);
    }
}
