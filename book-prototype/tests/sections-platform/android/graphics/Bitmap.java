package android.graphics;
public class Bitmap {
    private final int width, height;
    private final int[] pixels;
    public Bitmap(int w, int h) { width = w; height = h; pixels = new int[w * h]; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getPixel(int x, int y) { return pixels[y * width + x]; }
    public void setPixel(int x, int y, int color) { pixels[y * width + x] = color; }
    public void eraseColor(int color) { java.util.Arrays.fill(pixels, color); }
}
