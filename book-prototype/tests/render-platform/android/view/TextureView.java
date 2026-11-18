package android.view;
public class TextureView extends View {
    public interface SurfaceTextureListener {
        void onSurfaceTextureAvailable(android.graphics.SurfaceTexture texture, int width, int height);
        void onSurfaceTextureSizeChanged(android.graphics.SurfaceTexture texture, int width, int height);
        boolean onSurfaceTextureDestroyed(android.graphics.SurfaceTexture texture);
        void onSurfaceTextureUpdated(android.graphics.SurfaceTexture texture);
    }
    public TextureView(android.content.Context context) { super(context); }
    public void setOpaque(boolean value) {}
    public void setSurfaceTextureListener(SurfaceTextureListener listener) {}
}
