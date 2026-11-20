package android.graphics;

/** A small software rasterizer for the transform and bitmap calls made by MagnifierPainter. */
public class Canvas {
    private final Bitmap target;
    private float sx = 1, sy = 1, tx, ty;
    private final java.util.ArrayDeque<float[]> transforms = new java.util.ArrayDeque<>();
    public Canvas(Bitmap target) { this.target = target; }
    public int save() { transforms.push(new float[] {sx, sy, tx, ty}); return transforms.size(); }
    public void restore() { float[] v = transforms.pop(); sx = v[0]; sy = v[1]; tx = v[2]; ty = v[3]; }
    public void translate(float x, float y) { tx += x * sx; ty += y * sy; }
    public void scale(float x, float y) { sx *= x; sy *= y; }
    public void drawColor(int color) { target.eraseColor(color); }
    public void drawRect(RectF rect, Paint paint) {
        for (int y = 0; y < target.getHeight(); y++) for (int x = 0; x < target.getWidth(); x++) {
            float px = (x + .5f - tx) / sx, py = (y + .5f - ty) / sy;
            if (px >= rect.left && px < rect.right && py >= rect.top && py < rect.bottom) target.setPixel(x, y, paint.getColor());
        }
    }
    public void drawBitmap(Bitmap image, Rect ignored, RectF rect, Paint paint) {
        for (int y = 0; y < target.getHeight(); y++) for (int x = 0; x < target.getWidth(); x++) {
            float px = (x + .5f - tx) / sx, py = (y + .5f - ty) / sy;
            if (px >= rect.left && px < rect.right && py >= rect.top && py < rect.bottom) {
                int ix = (int)((px - rect.left) * image.getWidth() / (rect.right - rect.left));
                int iy = (int)((py - rect.top) * image.getHeight() / (rect.bottom - rect.top));
                target.setPixel(x, y, image.getPixel(ix, iy));
            }
        }
    }
}
