package android.view;
import android.content.Context;
/** Minimal deterministic pinch callback fixture, not Android's real scale detector. */
public class ScaleGestureDetector {
    public interface OnScaleGestureListener { boolean onScale(ScaleGestureDetector detector); }
    public static class SimpleOnScaleGestureListener implements OnScaleGestureListener {
        public boolean onScale(ScaleGestureDetector detector) { return false; }
    }
    private final OnScaleGestureListener listener; private boolean active; private MotionEvent event;
    public ScaleGestureDetector(Context context, OnScaleGestureListener listener) { this.listener=listener; }
    public boolean onTouchEvent(MotionEvent event) {
        this.event=event;
        if (event.action==MotionEvent.ACTION_POINTER_DOWN) active=true;
        else if (event.action==MotionEvent.ACTION_MOVE && active && event.ids.length>1) listener.onScale(this);
        else if (event.action==MotionEvent.ACTION_POINTER_UP || event.action==MotionEvent.ACTION_CANCEL || event.action==MotionEvent.ACTION_UP) active=false;
        return true;
    }
    public boolean isInProgress() { return active; }
    public float getScaleFactor() { return event.factor; }
    public float getFocusX() { return (event.xs[0]+event.xs[1])/2; }
    public float getFocusY() { return (event.ys[0]+event.ys[1])/2; }
}
