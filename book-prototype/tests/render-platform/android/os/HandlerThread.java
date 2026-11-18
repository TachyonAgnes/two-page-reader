package android.os;
public class HandlerThread extends Thread {
    public static volatile java.util.concurrent.CountDownLatch startupGate;
    private final Looper looper = new Looper();
    private final java.util.concurrent.CountDownLatch gate = startupGate;
    public HandlerThread(String name) { super(name); setDaemon(true); }
    public Looper getLooper() { return looper; }
    public boolean quitSafely() { looper.quit = true; looper.queue.offer(() -> {}); return true; }
    @Override public void run() {
        try { if (gate != null) gate.await(); while (!looper.quit || !looper.queue.isEmpty()) looper.queue.take().run(); }
        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
    }
}
