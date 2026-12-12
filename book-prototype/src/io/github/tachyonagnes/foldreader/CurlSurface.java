// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Trace;
import android.util.Log;
import android.view.TextureView;
import com.eschao.android.widget.pageflip.Page;
import com.eschao.android.widget.pageflip.PageFlip;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** UI submits snapshots; an owned worker catches EGL failures and owns every GL object. */
final class CurlSurface extends TextureView implements TextureView.SurfaceTextureListener {
    static final class Frame implements AutoCloseable {
        final CurlFrameSpec pose;
        final int width, height;
        final SharedResource<Map<Integer, Bitmap>> images;
        Frame(CurlFrameSpec pose, float leafWidth, float leafHeight, SharedResource<Map<Integer, Bitmap>> images) {
            this.pose = pose; width = Math.max(2, Math.round(leafWidth) * (pose.single ? 1 : 2)); height = Math.max(1, Math.round(leafHeight));
            this.images = images.retain();
        }
        @Override public void close() { images.close(); }
    }
    private final LatestFrame<Frame> pending = new LatestFrame<>();
    private final AtomicBoolean failed = new AtomicBoolean(), scheduled = new AtomicBoolean();
    private final HandlerThread worker = new HandlerThread("FoldReader-GL");
    private final Handler handler;
    private final Runnable fallback, frameReady, frameLost;
    private final Engine renderer = new Engine();
    private final int ground;
    private volatile boolean disposed, paused;
    private volatile SurfaceTexture surface;
    private volatile int surfaceWidth, surfaceHeight;
    private volatile long epoch, readyEpoch = -1;
    private volatile SharedResource<Map<Integer, Bitmap>> readyImages, expectedImages;
    private boolean watchdogArmed;
    private final Runnable watchdog = () -> {
        watchdogArmed = false;
        if (!disposed && !paused && !isPresented()) fail(new IllegalStateException("No paper frame presented"));
    };

    CurlSurface(Context context, int ground, Runnable fallback, Runnable frameReady, Runnable frameLost) {
        super(context); this.ground = ground; this.fallback = fallback; this.frameReady = frameReady; this.frameLost = frameLost;
        setOpaque(true); setSurfaceTextureListener(this);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        worker.start(); handler = new Handler(worker.getLooper());
    }
    void submit(Frame frame) {
        if (expectedImages != frame.images) { expectedImages = frame.images; readyImages = null; disarmWatchdog(); }
        pending.offer(frame); requestFrame(); armWatchdog();
    }
    private boolean isPresented() {
        return surface != null && expectedImages != null && readyImages == expectedImages && readyEpoch == epoch;
    }
    boolean ready(SharedResource<Map<Integer, Bitmap>> images) { return !paused && !failed.get() && expectedImages == images && isPresented(); }
    void resumeReader() { paused = false; epoch++; readyImages = null; requestFrame(); armWatchdog(); }
    void pauseReader() {
        paused = true; long pauseEpoch = ++epoch; readyImages = null; disarmWatchdog();
        handler.post(() -> { if (paused || epoch == pauseEpoch) renderer.stopSession(); });
    }
    void dispose() {
        disposed = true; paused = true; epoch++; readyImages = null; disarmWatchdog(); pending.close();
        if (!handler.post(() -> { renderer.stopSession(); renderer.releaseFrame(); worker.quitSafely(); })) worker.quitSafely();
    }
    private void armWatchdog() {
        if (!disposed && !paused && !isPresented() && !watchdogArmed) {
            watchdogArmed = true; postDelayed(watchdog, 6000);
        }
    }
    private void disarmWatchdog() { removeCallbacks(watchdog); watchdogArmed = false; }
    private void fail(Throwable error) {
        if (failed.compareAndSet(false, true)) {
            Log.e("FoldReader", "Paper curl unavailable; showing static pages", error);
            post(() -> { if (!disposed) fallback.run(); });
        }
    }
    private void requestFrame() {
        if (disposed || paused || failed.get() || !scheduled.compareAndSet(false, true)) return;
        if (!handler.post(() -> {
            scheduled.set(false);
            try { drawLatest(); } catch (RuntimeException | OutOfMemoryError | LinkageError error) { fail(error); }
        })) { scheduled.set(false); fail(new IllegalStateException("Paper renderer stopped")); }
    }
    private void drawLatest() {
        SurfaceTexture target = surface; long generation = epoch;
        if (disposed || paused || failed.get() || target == null || surfaceWidth < 1 || surfaceHeight < 1) return;
        Frame next = pending.take();
        if (next != null) { renderer.releaseFrame(); renderer.current = next; }
        if (renderer.current == null) return;
        renderer.render(target, generation, surfaceWidth, surfaceHeight);
    }
    private boolean currentSurface(SurfaceTexture target, long generation) {
        return !disposed && !paused && surface == target && epoch == generation;
    }
    @Override public void onSurfaceTextureAvailable(SurfaceTexture target, int width, int height) {
        surface = target; surfaceWidth = width; surfaceHeight = height; epoch++; readyImages = null;
        requestFrame(); armWatchdog();
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture target, int width, int height) {
        if (surface == target) { surfaceWidth = width; surfaceHeight = height; requestFrame(); }
    }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture target) {
        if (surface == target) { surface = null; epoch++; readyImages = null; }
        disarmWatchdog();
        // Returning false keeps the texture alive until the worker has finished with EGL.
        if (!handler.post(() -> { renderer.stopSessionFor(target); target.release(); })) target.release();
        if (!disposed && !paused) { frameLost.run(); armWatchdog(); }
        return false;
    }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture target) { }

    /** EGL display is process-shared; do not terminate it while another reader owns a context. */
    private static final class Displays {
        private static EGLDisplay shared = EGL14.EGL_NO_DISPLAY;
        private static int owners;
        static synchronized EGLDisplay acquire() {
            if (owners == 0) {
                EGLDisplay candidate = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
                if (candidate == EGL14.EGL_NO_DISPLAY) throw eglFailure("eglGetDisplay");
                int[] version = new int[2];
                if (!EGL14.eglInitialize(candidate, version, 0, version, 1)) throw eglFailure("eglInitialize");
                shared = candidate;
            }
            owners++; return shared;
        }
        static synchronized void release(EGLDisplay display) {
            if (display == EGL14.EGL_NO_DISPLAY || display != shared || owners < 1) return;
            if (--owners == 0) { EGL14.eglTerminate(shared); shared = EGL14.EGL_NO_DISPLAY; }
        }
    }
    private static IllegalStateException eglFailure(String call) {
        return new IllegalStateException(call + " failed: EGL 0x" + Integer.toHexString(EGL14.eglGetError()));
    }
    private final class Engine implements SafeRender.Driver {
        private PageFlip curl;
        private Frame current;
        private SafeRender session;
        private SurfaceTexture target;
        private long targetEpoch = -1;
        private int windowWidth, windowHeight;
        private EGLDisplay display = EGL14.EGL_NO_DISPLAY;
        private EGLContext context = EGL14.EGL_NO_CONTEXT;
        private EGLSurface window = EGL14.EGL_NO_SURFACE;
        private boolean madeCurrent;
        private final Map<Integer, Integer> textures = new HashMap<>();
        private final int[] surfaceSize = new int[2];
        private SharedResource<Map<Integer, Bitmap>> uploadedImages;
        private Map<Integer, Bitmap> uploadedPages = Collections.emptyMap();
        private int blankTexture, bookWidth, bookHeight, projectionWidth, projectionHeight;
        private boolean singlePage;

        void render(SurfaceTexture texture, long generation, int width, int height) {
            if (session == null || target != texture || targetEpoch != generation) {
                stopSession(); target = texture; targetEpoch = generation;
                session = new SafeRender(this, error -> { if (currentSurface(texture, generation)) fail(error); });
            }
            windowWidth = width; windowHeight = height;
            if (session.render() && currentSurface(texture, generation)) {
                SharedResource<Map<Integer, Bitmap>> shown = current.images;
                boolean changed = readyImages != shown || readyEpoch != generation;
                readyImages = shown; readyEpoch = generation;
                if (changed) post(() -> {
                    if (currentSurface(texture, generation) && expectedImages == shown && isPresented()) { disarmWatchdog(); frameReady.run(); }
                });
            }
        }
        void stopSession() { if (session != null) { session.close(); session = null; } target = null; targetEpoch = -1; }
        void stopSessionFor(SurfaceTexture old) { if (target == old) stopSession(); }
        void releaseFrame() { if (current != null) { current.close(); current = null; } }
        @Override public void create() throws Exception {
            display = Displays.acquire();
            int[] attributes = {EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                    EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_NONE};
            EGLConfig[] configs = new EGLConfig[1]; int[] count = new int[1];
            if (!EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) || count[0] < 1)
                throw eglFailure("eglChooseConfig");
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                    new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
            if (context == EGL14.EGL_NO_CONTEXT) throw eglFailure("eglCreateContext");
            window = EGL14.eglCreateWindowSurface(display, configs[0], target, new int[] {EGL14.EGL_NONE}, 0);
            if (window == EGL14.EGL_NO_SURFACE) throw eglFailure("eglCreateWindowSurface");
            if (!EGL14.eglMakeCurrent(display, window, window, context)) throw eglFailure("eglMakeCurrent");
            madeCurrent = true;
            curl = new PageFlip(getContext()); curl.useDoublePages();
            curl.setPixelsOfMesh(10).setSemiPerimeterRatio(.8f);
            curl.setShadowColorOfFoldEdges(0, .16f, 0, 0).setShadowColorOfFoldBase(0, .22f, 0, 0);
            curl.setShadowWidthOfFoldEdges(1, 18, .16f).setShadowWidthOfFoldBase(1, 28, .24f);
            curl.onSurfaceCreated();
            GLES20.glClearColor(Color.red(ground) / 255f, Color.green(ground) / 255f, Color.blue(ground) / 255f, 1);
            checkGl("context creation");
        }
        @Override public void draw() throws Exception {
            Trace.beginSection("FoldReader.draw");
            try {
                boolean retryAfterResize = false;
                if (bookWidth != current.width || bookHeight != current.height || singlePage != current.pose.single) {
                    singlePage = current.pose.single;
                    if (singlePage) curl.enableAutoPage(false); else curl.useDoublePages();
                    bookWidth = current.width; bookHeight = current.height; curl.onSurfaceChanged(bookWidth, bookHeight);
                    projectionWidth = projectionHeight = 0;
                }
                if (projectionWidth != windowWidth || projectionHeight != windowHeight) {
                    boolean widthKnown = EGL14.eglQuerySurface(display, window, EGL14.EGL_WIDTH, surfaceSize, 0);
                    boolean heightKnown = EGL14.eglQuerySurface(display, window, EGL14.EGL_HEIGHT, surfaceSize, 1);
                    retryAfterResize = widthKnown && heightKnown && (surfaceSize[0] != windowWidth || surfaceSize[1] != windowHeight);
                    projectionWidth = windowWidth; projectionHeight = windowHeight; curl.setSurfaceProjection(windowWidth, windowHeight);
                }
                if (uploadedImages != current.images) uploadImages(current.images);
                CurlFrameSpec p = current.pose;
                if (p.single) drawSingle(p);
                else if (!p.turning || p.progress <= 0) drawSpread(p.left, p.right);
                else {
                    curl.selectTurnPage(p.direction);
                    Page active = curl.getFirstPage(), other = curl.getSecondPage();
                    active.setSharedTextures(texture(p.front), texture(p.direction > 0 ? p.underRight : p.underLeft), texture(p.back));
                    int stationary = texture(p.direction > 0 ? p.underLeft : p.underRight);
                    other.setSharedTextures(stationary, stationary, stationary);
                    if (p.progress < 1 && curl.buildControlledFold(p.offsetX(bookWidth / 2f), p.offsetY(bookWidth / 2f, bookHeight))) curl.drawFlipFrame();
                    else if (p.progress < .5f) drawSpread(p.left, p.right);
                    else drawSpread(p.direction > 0 ? p.back : p.underLeft, p.direction > 0 ? p.underRight : p.back);
                }
                if (!p.single) curl.drawSpineShadow(); checkGl("draw");
                if (!EGL14.eglSwapBuffers(display, window)) throw eglFailure("eglSwapBuffers");
                // The first swap can still target the old TextureView buffer. Draw once more into the resized buffer.
                if (retryAfterResize) requestFrame();
            } finally { Trace.endSection(); }
        }
        @Override public void destroy() {
            if (madeCurrent) {
                for (int id : textures.values()) GLES20.glDeleteTextures(1, new int[] {id}, 0);
                if (blankTexture != 0) GLES20.glDeleteTextures(1, new int[] {blankTexture}, 0);
                if (curl != null) curl.release();
            }
            textures.clear(); uploadedPages = Collections.emptyMap(); uploadedImages = null;
            blankTexture = 0; curl = null; bookWidth = bookHeight = projectionWidth = projectionHeight = 0;
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                if (window != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, window);
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context);
                EGL14.eglReleaseThread(); Displays.release(display);
            }
            madeCurrent = false; display = EGL14.EGL_NO_DISPLAY; context = EGL14.EGL_NO_CONTEXT; window = EGL14.EGL_NO_SURFACE;
        }
        private void drawSpread(int left, int right) {
            Page first = curl.getFirstPage(), second = curl.getSecondPage();
            int a = texture(first.isLeftPage() ? left : right), b = texture(second.isLeftPage() ? left : right);
            first.setSharedTextures(a, a, a); second.setSharedTextures(b, b, b); curl.drawPageFrame();
        }
        private void drawSingle(CurlFrameSpec p) {
            Page page = curl.getFirstPage();
            int currentPage = texture(p.left), targetPage = texture(p.back);
            if (!p.turning || p.progress <= 0) {
                page.setSharedTextures(currentPage, currentPage, currentPage); curl.drawPageFrame();
            } else {
                page.setSharedTextures(currentPage, targetPage, targetPage);
                if (p.progress < 1 && curl.buildControlledFold(p.offsetX(bookWidth), p.offsetY(bookWidth, bookHeight))) curl.drawFlipFrame();
                else {
                    int visible = p.progress < .5f ? currentPage : targetPage;
                    page.setSharedTextures(visible, visible, visible); curl.drawPageFrame();
                }
            }
        }
        private int texture(int page) { Integer id = textures.get(page); return id == null ? blankTexture : id; }
        private void uploadImages(SharedResource<Map<Integer, Bitmap>> batch) {
            Trace.beginSection("FoldReader.upload"); readyImages = null;
            try {
                Map<Integer, Bitmap> pages = batch.value();
                // Previous bitmaps may have been recycled. Only compare their identity.
                textures.entrySet().removeIf(texture -> {
                    int page = texture.getKey();
                    if (pages.get(page) == uploadedPages.get(page)) return false;
                    GLES20.glDeleteTextures(1, new int[] {texture.getValue()}, 0);
                    return true;
                });
                if (blankTexture == 0) {
                    Bitmap blank = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888); blank.eraseColor(Color.WHITE);
                    try { blankTexture = upload(blank); } finally { blank.recycle(); }
                }
                for (Map.Entry<Integer, Bitmap> page : pages.entrySet()) {
                    textures.computeIfAbsent(page.getKey(), unused -> upload(page.getValue()));
                }
                checkGl("texture upload");
                uploadedPages = pages;
                uploadedImages = batch;
            } finally { Trace.endSection(); }
        }
        private int upload(Bitmap image) {
            int[] id = new int[1]; GLES20.glGenTextures(1, id, 0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0]);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, image, 0); return id[0];
        }
        private void checkGl(String operation) {
            int error = GLES20.glGetError(); if (error != GLES20.GL_NO_ERROR) throw new IllegalStateException(operation + ": GL " + error);
        }
    }
}
