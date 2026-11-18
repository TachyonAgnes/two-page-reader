package android.graphics;
/** Minimal host rasterizer; nearest-neighbour pixels do not simulate Android GPU filtering. */
public class Canvas {
    private final Bitmap bitmap;
    public Canvas(Bitmap bitmap) { this.bitmap = bitmap; }
    public void drawRect(Rect rect, Paint paint) {
        for (int y = rect.top; y < rect.bottom; y++) for (int x = rect.left; x < rect.right; x++) bitmap.setPixel(x, y, paint.getColor());
    }
    public void drawBitmap(Bitmap source, Rect from, Rect to, Paint paint) {
        for (int y = to.top; y < to.bottom; y++) for (int x = to.left; x < to.right; x++) {
            int sx = from.left + (x - to.left) * from.width() / to.width();
            int sy = from.top + (y - to.top) * from.height() / to.height();
            bitmap.setPixel(x, y, source.getPixel(sx, sy));
        }
    }
}
