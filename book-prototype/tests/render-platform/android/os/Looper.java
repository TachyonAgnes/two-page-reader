package android.os;
public class Looper {
    final java.util.concurrent.BlockingQueue<Runnable> queue = new java.util.concurrent.LinkedBlockingQueue<>();
    volatile boolean quit;
}
