package android.graphics;
public class Canvas {
    public static Canvas last; public float scaleX, scaleY, left, top, right, bottom, translateX, translateY;
    public Canvas(Bitmap bitmap) { last=this; }
    public void scale(float x, float y) { scaleX=x; scaleY=y; }
    public boolean clipRect(int l, int t, int r, int b) { left=l; top=t; right=r; bottom=b; return true; }
    public void translate(float x, float y) { translateX=x; translateY=y; }
}
