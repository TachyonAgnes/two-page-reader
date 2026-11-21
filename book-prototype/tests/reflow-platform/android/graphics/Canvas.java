package android.graphics;
public class Canvas {
    public static Canvas last; public float scaleX, scaleY, left, top, right, bottom, translateX, translateY, tileX, tileY;
    public Canvas(Bitmap bitmap) { last=this; }
    public void scale(float x, float y) { scaleX=x; scaleY=y; }
    public boolean clipRect(int l, int t, int r, int b) { left=l; top=t; right=r; bottom=b; return true; }
    public void translate(float x, float y) {
        if (scaleX == 0) { tileX=x; tileY=y; } else { translateX=x; translateY=y; }
    }
}
