package android.view;
/** Pointer fixture for the helper; it does not model Android's full event pipeline. */
public class MotionEvent {
    public static final int ACTION_DOWN=0, ACTION_UP=1, ACTION_MOVE=2, ACTION_CANCEL=3, ACTION_POINTER_DOWN=5, ACTION_POINTER_UP=6;
    public final int action, actionIndex; public final int[] ids; public final float[] xs, ys; public final float factor;
    public MotionEvent(int action, int actionIndex, int[] ids, float[] xs, float[] ys, float factor) {
        this.action=action; this.actionIndex=actionIndex; this.ids=ids; this.xs=xs; this.ys=ys; this.factor=factor;
    }
    public int getActionMasked() { return action; }
    public int getActionIndex() { return actionIndex; }
    public int getPointerCount() { return ids.length; }
    public int getPointerId(int index) { return ids[index]; }
    public float getX(int index) { return xs[index]; }
    public float getY(int index) { return ys[index]; }
    public float getRawX() { return xs[0]; }
    public float getRawY() { return ys[0]; }
    public int findPointerIndex(int id) { for (int i=0;i<ids.length;i++) if (ids[i]==id) return i; return -1; }
}
