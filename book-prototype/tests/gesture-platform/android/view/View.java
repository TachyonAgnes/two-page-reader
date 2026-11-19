package android.view;
public class View {
    public ViewParent parent;
    public boolean pressed;
    public int clicks;
    public ViewParent getParent() { return parent; }
    public void setPressed(boolean value) { pressed = value; }
    public boolean performClick() { clicks++; return true; }
}
