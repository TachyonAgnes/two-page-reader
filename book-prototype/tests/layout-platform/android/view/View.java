package android.view;
import android.content.Context;
import android.content.res.Resources;
public class View {
    private final Context context;
    private ViewGroup.LayoutParams params;
    public int measuredWidthSpec, measuredHeightSpec;
    public View(Context context) { this.context = context; }
    public Resources getResources() { return context.getResources(); }
    public void setLayoutParams(ViewGroup.LayoutParams value) { params = value; }
    public ViewGroup.LayoutParams getLayoutParams() { return params; }
    public void setPadding(int left, int top, int right, int bottom) { }
    public void setFocusableInTouchMode(boolean value) { }
    public boolean requestFocus() { return true; }
    public final void measure(int width, int height) { onMeasure(width, height); }
    protected void onMeasure(int width, int height) { measuredWidthSpec = width; measuredHeightSpec = height; }
    public static class MeasureSpec {
        public static final int UNSPECIFIED = 0, EXACTLY = 1 << 30, AT_MOST = 2 << 30;
        public static int makeMeasureSpec(int size, int mode) { return (size & 0x3fffffff) | mode; }
        public static int getMode(int spec) { return spec & 0xc0000000; }
        public static int getSize(int spec) { return spec & 0x3fffffff; }
    }
}
