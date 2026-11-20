package android.view;
public class View {
    public ViewParent parent;
    public boolean pressed;
    public int clicks, holds;
    public boolean longClickable;
    public Runnable pendingHold;
    public ViewParent getParent() { return parent; }
    public void setPressed(boolean value) { pressed = value; }
    public boolean performClick() { clicks++; return true; }
    public boolean isLongClickable() { return longClickable; }
    public boolean isShown() { return true; }
    public boolean isAttachedToWindow() { return true; }
    public boolean postDelayed(Runnable action, long delay) { pendingHold = action; return true; }
    public boolean removeCallbacks(Runnable action) { if (pendingHold == action) pendingHold = null; return true; }
    public boolean performLongClick() { holds++; return true; }
}
