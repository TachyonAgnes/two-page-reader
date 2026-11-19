package android.graphics;
/** Only the uniform scale/translation used by PdfSession is modeled here. */
public class Matrix {
    public float sx = 1, sy = 1, dx, dy;
    public void setScale(float x, float y) { sx = x; sy = y; dx = dy = 0; }
    public boolean postTranslate(float x, float y) { dx += x; dy += y; return true; }
}
