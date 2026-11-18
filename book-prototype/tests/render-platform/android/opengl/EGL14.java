package android.opengl;
/** Host-only EGL implementation: the device has no compatible window config. */
public final class EGL14 {
    public static final int EGL_DEFAULT_DISPLAY = 0, EGL_RENDERABLE_TYPE = 0x3040, EGL_OPENGL_ES2_BIT = 4,
        EGL_SURFACE_TYPE = 0x3033, EGL_WINDOW_BIT = 4, EGL_RED_SIZE = 0x3024, EGL_GREEN_SIZE = 0x3023,
        EGL_BLUE_SIZE = 0x3022, EGL_ALPHA_SIZE = 0x3021, EGL_DEPTH_SIZE = 0x3025, EGL_NONE = 0x3038,
        EGL_CONTEXT_CLIENT_VERSION = 0x3098;
    public static final EGLDisplay EGL_NO_DISPLAY = new EGLDisplay();
    public static final EGLContext EGL_NO_CONTEXT = new EGLContext();
    public static final EGLSurface EGL_NO_SURFACE = new EGLSurface();
    private static final EGLDisplay DISPLAY = new EGLDisplay();
    public static volatile int terminated;
    public static volatile java.util.concurrent.CountDownLatch chooseEntered, unblockChoose;
    public static EGLDisplay eglGetDisplay(int display) { return DISPLAY; }
    public static boolean eglInitialize(EGLDisplay display, int[] major, int a, int[] minor, int b) { return true; }
    public static boolean eglChooseConfig(EGLDisplay display, int[] attrs, int a, EGLConfig[] configs, int b, int length, int[] count, int c) {
        if (chooseEntered != null) chooseEntered.countDown();
        if (unblockChoose != null) try { unblockChoose.await(); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        count[c] = 0; return true;
    }
    public static int eglGetError() { return 0x3005; }
    public static EGLContext eglCreateContext(EGLDisplay d, EGLConfig c, EGLContext share, int[] a, int o) { return EGL_NO_CONTEXT; }
    public static EGLSurface eglCreateWindowSurface(EGLDisplay d, EGLConfig c, Object target, int[] a, int o) { return EGL_NO_SURFACE; }
    public static boolean eglMakeCurrent(EGLDisplay d, EGLSurface draw, EGLSurface read, EGLContext ctx) { return true; }
    public static boolean eglDestroySurface(EGLDisplay d, EGLSurface s) { return true; }
    public static boolean eglDestroyContext(EGLDisplay d, EGLContext c) { return true; }
    public static boolean eglReleaseThread() { return true; }
    public static boolean eglTerminate(EGLDisplay d) { terminated++; return true; }
    public static boolean eglSwapBuffers(EGLDisplay d, EGLSurface s) { return false; }
}
