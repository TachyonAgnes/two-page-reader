package android.view;
/** Host-only callback surface for testing EGL failure paths. */
public class View {
    public static final int IMPORTANT_FOR_ACCESSIBILITY_NO = 2;
    private final android.content.Context context;
    public View(android.content.Context context) { this.context = context; }
    public android.content.Context getContext() { return context; }
    public void setImportantForAccessibility(int value) {}
    public boolean post(Runnable action) { action.run(); return true; }
    public boolean postDelayed(Runnable action, long delay) { return true; }
    public boolean removeCallbacks(Runnable action) { return true; }
}
