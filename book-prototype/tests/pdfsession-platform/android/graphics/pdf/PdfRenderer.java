package android.graphics.pdf;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.os.ParcelFileDescriptor;
import java.io.IOException;
/** Synthetic raster fixture; no real PDF decoder or Android graphics behavior is simulated. */
public class PdfRenderer implements java.io.Closeable {
    public static Bitmap fixture;
    public PdfRenderer(ParcelFileDescriptor descriptor) throws IOException { }
    public int getPageCount() { return 1; }
    public Page openPage(int index) { if (index != 0) throw new IllegalArgumentException(); return new Page(fixture); }
    public void close() { }
    public static class Page implements java.io.Closeable {
        public static final int RENDER_MODE_FOR_DISPLAY = 1;
        private final Bitmap image;
        Page(Bitmap image) { this.image = image; }
        public int getWidth() { return image.getWidth(); }
        public int getHeight() { return image.getHeight(); }
        public void render(Bitmap target, Rect clip, Matrix matrix, int mode) {
            int l = clip == null ? 0 : clip.left, t = clip == null ? 0 : clip.top;
            int r = clip == null ? target.getWidth() : clip.right, b = clip == null ? target.getHeight() : clip.bottom;
            for (int y = t; y < b; y++) for (int x = l; x < r; x++) {
                int sourceX = (int)Math.floor((x - matrix.dx) / matrix.sx), sourceY = (int)Math.floor((y - matrix.dy) / matrix.sy);
                if (sourceX >= 0 && sourceY >= 0 && sourceX < image.getWidth() && sourceY < image.getHeight())
                    target.setPixel(x, y, image.getPixel(sourceX, sourceY));
            }
        }
        public void close() { }
    }
}
