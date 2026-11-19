package android.graphics;
public class Bitmap {
    public enum Config { ARGB_8888 }
    public static Bitmap last; public boolean recycled; public int width, height, color;
    public static Bitmap createBitmap(int width, int height, Config config) { last=new Bitmap(); last.width=width; last.height=height; return last; }
    public void eraseColor(int color) { this.color=color; }
    public void recycle() { recycled=true; }
}
