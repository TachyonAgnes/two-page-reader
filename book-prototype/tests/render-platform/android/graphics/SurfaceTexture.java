package android.graphics;
public class SurfaceTexture {
    public volatile boolean released;
    public SurfaceTexture(int ignored) {}
    public void release() { released = true; }
}
