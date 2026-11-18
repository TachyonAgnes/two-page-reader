package android.graphics;
public class Paint {
    public static final int FILTER_BITMAP_FLAG = 2;
    private int color;
    public Paint() {}
    public Paint(int flags) {}
    public void setColor(int value) { color = value; }
    public int getColor() { return color; }
}
