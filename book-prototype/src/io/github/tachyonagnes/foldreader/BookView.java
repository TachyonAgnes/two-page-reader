// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import java.util.Collections;
import java.util.Map;
import java.util.HashMap;

public final class BookView extends FrameLayout {
    public interface Listener {
        void onPageTurnStarted();
        void onSpreadChanged(int direction);
        void onFocusChanged();
        void onBookSizeChanged();
        void onToggleControls();
        void onRendererFailed();
        void onFrameReady();
        void onFrameLost();
    }
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF left = new RectF(), right = new RectF();
    private final int slop;
    private SpreadState state;
    private Map<Integer, Bitmap> pages = Collections.emptyMap();
    private Map<Integer, PageBody> pageBodies = Collections.emptyMap();
    private SharedResource<Map<Integer, Bitmap>> images = ownedPages(Collections.emptyMap());
    private CurlSurface curl;
    private boolean curlFailed, resumed, released;
    private float gripY = .75f, curlDragY;
    private Bitmap blank;
    private Listener listener;
    private ValueAnimator animator;
    private VelocityTracker velocity;
    private TurnDrag drag;
    private boolean busy = true, tracking, dragged, touching, cancelAnimation, viewportMenuTap;
    private float downX, downY;
    private float leafWidth, leafHeight, spine, top;
    private float customRatio;
    private float retainedPageRatio, retainedPageWidth;
    private int turnSensitivity = TurnDrag.DEFAULT_SENSITIVITY;

    public BookView(Context context) {
        super(context);
        setWillNotDraw(false);
        setFocusable(true); setClickable(true); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }
    public void setListener(Listener value) { listener = value; }
    void setViewportMenuTap(boolean value) { viewportMenuTap = value; }
    public void setState(SpreadState value) { interrupt(); state = value; redraw(); }
    public void setPageRatio(float ratio) {
        if (Float.compare(customRatio, ratio) != 0) preservePageAspect();
        customRatio = ratio; layoutBook(); redraw();
    }
    float pageRatio() { return customRatio; }
    public void setBusy(boolean value) { busy = value; }
    public void setTurnSensitivity(int value) { turnSensitivity = Math.max(0, Math.min(100, value)); }
    public boolean isBusy() { return busy; }
    boolean canTurn(int direction) { return !busy && state != null && state.canTurn(direction) && animator == null && isFrameReady(); }
    /** Takes ownership of fresh, distinct bitmaps; callers must not reuse them in a later batch. */
    public void setPages(Map<Integer, Bitmap> value) {
        setPages(value, Collections.emptyMap());
    }
    void setPages(Map<Integer, Bitmap> value, Map<Integer, PageBody> bodies) {
        setPages(ownedPages(value), bodies);
    }
    /** Takes ownership of a retained batch, which may share bitmaps with the preceding spread. */
    void setPages(SharedResource<Map<Integer, Bitmap>> value, Map<Integer, PageBody> bodies) {
        SharedResource<Map<Integer, Bitmap>> old = images;
        images = value; pages = images.value();
        retainedPageRatio = retainedPageWidth = 0;
        pageBodies = Collections.unmodifiableMap(new HashMap<>(bodies)); old.close(); redraw();
    }
    /** Keep old page pixels uniformly scaled until replacement pages arrive after a viewport change. */
    void preservePageAspect() {
        if (retainedPageRatio > 0 || state == null) return;
        Bitmap image = pages.get(state.leftPage());
        if (image == null) image = pages.get(state.rightPage());
        if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
            layoutBook(); retainedPageWidth = leafWidth;
            retainedPageRatio = image.getWidth() / (float)image.getHeight();
        }
    }
    private static SharedResource<Map<Integer, Bitmap>> ownedPages(Map<Integer, Bitmap> value) {
        return new SharedResource<>(Collections.unmodifiableMap(new HashMap<>(value)),
                retired -> { for (Bitmap image : retired.values()) image.recycle(); });
    }
    public boolean isFrameReady() { return curl == null || curl.ready(images); }
    /** The caller owns the retained snapshot and must close it. */
    PageSnapshot<Map<Integer, Bitmap>> snapshot() {
        if (released || busy || state == null || state.turning || !isFrameReady()) return null;
        int leftPage = state.leftPage(), rightPage = state.rightPage();
        if ((leftPage >= 0 && !pages.containsKey(leftPage)) || (rightPage >= 0 && !pages.containsKey(rightPage))) return null;
        return new PageSnapshot<>(images, leftPage, rightPage, state.isSinglePage(), customRatio,
                pageBodies.getOrDefault(leftPage, PageBody.FULL), pageBodies.getOrDefault(rightPage, PageBody.FULL));
    }
    void focusMagnifiedPage(PageSnapshot<Map<Integer, Bitmap>> snapshot, int page) {
        // A magnifier can briefly retain the previous view while the next spread renders.
        if (released || busy || state == null || state.isSinglePage() || snapshot.single
                || snapshot.left != state.leftPage() || snapshot.right != state.rightPage()
                || snapshot.pages() != pages) return;
        if (state.focusVisiblePage(page) && listener != null) listener.onFocusChanged();
    }
    public void onReaderResume() { resumed = true; if (curl != null) curl.resumeReader(); redraw(); }
    public void onReaderPause() { interrupt(); resumed = false; if (curl != null) curl.pauseReader(); }
    private void redraw() {
        if (released) return;
        layoutBook();
        boolean show = !curlFailed && state != null && getWidth() > 0 && getHeight() > 0;
        if (show && curl == null) {
            curl = new CurlSurface(getContext(), new ReaderUi(getContext()).ground, () -> {
                curlFailed = true; interrupt(); if (listener != null) listener.onRendererFailed();
            }, () -> { if (listener != null) listener.onFrameReady(); }, () -> { if (listener != null) listener.onFrameLost(); });
            addView(curl, new FrameLayout.LayoutParams(-1, -1));
            if (!resumed) curl.pauseReader();
        } else if (!show && curl != null) {
            curl.dispose(); removeView(curl); curl = null;
        }
        if (curl != null) curl.submit(new CurlSurface.Frame(new CurlFrameSpec(state, gripY, curlDragY), leafWidth, leafHeight, images));
        invalidate();
    }
    public void release() {
        interrupt(); released = true;
        if (curl != null) { curl.dispose(); removeView(curl); curl = null; }
        images.close(); pages = Collections.emptyMap(); pageBodies = Collections.emptyMap();
        if (blank != null) { blank.recycle(); blank = null; }
    }
    /** The live leaf may temporarily retain the old raster's dimensions during a viewport resize. */
    float[] displayedLeaf(float width, float height, boolean single, float ratio) {
        if (retainedPageRatio > 0) {
            // Clip the old, undistorted page while the new viewport is rendered; never squeeze it.
            return PageLayout.retainedLeaf(width, single, retainedPageWidth, retainedPageRatio);
        }
        return PageLayout.leaf(width, height, single, ratio);
    }
    private void layoutBook() {
        boolean single = state != null && state.isSinglePage();
        float[] size = displayedLeaf(getWidth(), getHeight(), single, customRatio);
        leafWidth = size[0]; leafHeight = size[1];
        spine = getWidth() * .5f; top = (getHeight() - leafHeight) * .5f;
        left.set(spine - leafWidth, top, spine, top + leafHeight);
        right.set(spine, top, spine + leafWidth, top + leafHeight);
        if (single) left.set(spine - leafWidth / 2, top, spine + leafWidth / 2, top + leafHeight);
    }
    private int[] targetRaster() {
        float[] target = PageLayout.leaf(getWidth(), getHeight(), state != null && state.isSinglePage(), customRatio);
        return PageLayout.raster(target[0], target[1]);
    }
    public int rasterWidth() { return targetRaster()[0]; }
    public int rasterHeight() { return targetRaster()[1]; }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        interrupt(); layoutBook();
        if (listener != null && w > 0 && h > 0) listener.onBookSizeChanged();
    }
    public void interrupt() {
        tracking = false; touching = false; drag = null;
        if (velocity != null) { velocity.recycle(); velocity = null; }
        if (animator != null) {
            cancelAnimation = true; animator.cancel(); animator = null; cancelAnimation = false;
        }
        if (state != null) state.cancel();
        redraw();
    }
    private Bitmap image(int page) {
        Bitmap result = pages.get(page);
        if (result != null) return result;
        if (blank == null) { blank = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888); blank.eraseColor(Color.WHITE); }
        return blank;
    }
    private void drawPage(Canvas canvas, int page, RectF area) {
        Bitmap themedBlank = page < 0 ? pages.get(-1) : null;
        paint.setShader(null); paint.setColor(Color.WHITE); paint.setAlpha(page < 0 && themedBlank == null ? 85 : 255);
        if (themedBlank != null) canvas.drawBitmap(themedBlank, null, area, paint);
        else if (page < 0) canvas.drawRect(area, paint);
        else canvas.drawBitmap(image(page), null, area, paint);
        paint.setAlpha(255);
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (curl != null || state == null || getWidth() == 0) return;
        layoutBook();
        if (state.isSinglePage()) {
            drawPage(canvas, state.leftPage(), left);
            return;
        }
        // If GPU paper curl is unavailable, retain the current spread until the turn commits.
        drawPage(canvas, state.leftPage(), left); drawPage(canvas, state.rightPage(), right); drawSpine(canvas);
    }
    private void drawSpine(Canvas canvas) {
        float shade = Math.max(3, leafWidth * .025f);
        paint.setShader(new LinearGradient(spine - shade, 0, spine + shade, 0,
                new int[] {0x00000000, 0x20000000, 0x00000000}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRect(spine - shade, top, spine + shade, top + leafHeight, paint); paint.setShader(null);
    }
    private boolean begin(int direction) {
        if (curl != null && !curl.ready(images)) return false;
        if (busy || state == null || !state.begin(direction)) return false;
        int[] needed = {state.frontPage(), state.backPage(), state.underLeftPage(), state.underRightPage()};
        for (int page : needed) if (page >= 0 && !pages.containsKey(page)) { state.cancel(); return false; }
        return true;
    }
    public void turn(int direction) {
        gripY = .75f; curlDragY = 0;
        if (animator == null && begin(direction)) animateTo(true);
    }
    private void animateTo(boolean complete) {
        if (state == null || !state.turning) return;
        if (complete && listener != null) listener.onPageTurnStarted();
        final int direction = state.direction;
        if (curlFailed || !ValueAnimator.areAnimatorsEnabled()) {
            state.settle(complete); redraw(); if (listener != null) listener.onSpreadChanged(complete ? direction : 0); return;
        }
        final float target = complete ? 1 : 0;
        animator = ValueAnimator.ofFloat(state.progress, target);
        animator.setDuration(Math.max(140, (int) (440 * Math.abs(target - state.progress))));
        animator.setInterpolator(new DecelerateInterpolator(1.3f));
        animator.addUpdateListener(value -> { state.setProgress((float) value.getAnimatedValue()); redraw(); });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (cancelAnimation) return;
                animator = null; state.settle(complete); redraw();
                if (listener != null) listener.onSpreadChanged(complete ? direction : 0);
            }
        });
        animator.start();
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (animator != null) return true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX(); downY = event.getY(); dragged = false; touching = true; tracking = false;
                layoutBook(); drag = new TurnDrag(downX, getWidth(), leafWidth, slop, turnSensitivity);
                gripY = Math.max(0, Math.min(1, (downY - top) / Math.max(1, leafHeight))); curlDragY = 0;
                velocity = VelocityTracker.obtain(); velocity.addMovement(event); return true;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                interrupt(); return true;
            case MotionEvent.ACTION_MOVE:
                if (!touching) return true;
                velocity.addMovement(event);
                float dx = event.getX() - downX, dy = event.getY() - downY;
                drag.update(dx, dy);
                if (drag.cancelled) { interrupt(); return true; }
                if (!dragged && drag.direction != 0) {
                    dragged = true; tracking = begin(drag.direction);
                }
                if (tracking) { curlDragY = dy; state.setProgress(drag.progress); redraw(); }
                return true;
            case MotionEvent.ACTION_UP:
                if (!touching) return true;
                touching = false;
                // A quick swipe may have its final movement only in ACTION_UP.
                drag.update(event.getX() - downX, event.getY() - downY);
                if (drag.cancelled) { interrupt(); return true; }
                if (!dragged && drag.direction != 0) { dragged = true; tracking = begin(drag.direction); }
                if (tracking) { curlDragY = event.getY() - downY; state.setProgress(drag.progress); redraw(); }
                boolean tap = !dragged && Math.abs(event.getX() - downX) <= slop && Math.abs(event.getY() - downY) <= slop;
                View parent = getParent() instanceof View ? (View)getParent() : null;
                boolean menuTap = viewportMenuTap && parent != null ?
                        SplitViewport.centerTap(downX + getLeft(), parent.getWidth()) : SplitViewport.centerTap(downX, getWidth());
                if (tap && menuTap) {
                    if (velocity != null) { velocity.recycle(); velocity = null; }
                    performClick(); return true;
                }
                if (tap) tracking = begin(downX >= getWidth() / 2f ? 1 : -1);
                if (tracking) {
                    velocity.addMovement(event); velocity.computeCurrentVelocity(1000);
                    boolean complete = !dragged || drag.shouldComplete(velocity.getXVelocity(), getResources().getDisplayMetrics().density);
                    tracking = false; animateTo(complete);
                }
                if (velocity != null) { velocity.recycle(); velocity = null; }
                drag = null;
                return true;
            default: return true;
        }
    }
    @Override public boolean performClick() { super.performClick(); if (listener != null) listener.onToggleControls(); return true; }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info); info.setClassName("android.widget.ScrollView");
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, Language.text("显示或收起工具栏")));
        if (state != null) {
            info.setScrollable(true);
            if (state.canTurn(1)) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            if (state.canTurn(-1)) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }
    }
    @Override public boolean performAccessibilityAction(int action, android.os.Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) { turn(1); return true; }
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) { turn(-1); return true; }
        return super.performAccessibilityAction(action, args);
    }
}
