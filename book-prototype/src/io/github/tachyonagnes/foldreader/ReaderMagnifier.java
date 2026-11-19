// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import java.util.Map;

/** A persistent, draggable lens; touches outside its glass pass through to the reader. */
final class ReaderMagnifier extends FrameLayout implements AutoCloseable {
    private final ReaderUi ui;
    private final LensGeometry geometry;
    private final LensView lens;
    private final View marker;
    private final ImageButton dismiss;
    private PageSnapshot<Map<Integer, Bitmap>> snapshot;
    private MagnifierPages<Bitmap> pages;
    private int bookLeft, bookTop, bookWidth, bookHeight, safeLeft, safeTop, safeRight, safeBottom;
    private boolean closed;
    private float magnification = 2.5f;

    ReaderMagnifier(Context context, PageSnapshot<Map<Integer, Bitmap>> snapshot,
                    int bookLeft, int bookTop, int bookWidth, int bookHeight,
                    int safeLeft, int safeTop, int safeRight, int safeBottom,
                    float targetX, float targetY, Runnable onClose) {
        super(context); ui = new ReaderUi(context); this.snapshot = snapshot;
        pages = new MagnifierPages<>(snapshot, Bitmap::recycle);
        this.bookLeft = bookLeft; this.bookTop = bookTop; this.bookWidth = bookWidth; this.bookHeight = bookHeight;
        this.safeLeft = safeLeft; this.safeTop = safeTop; this.safeRight = safeRight; this.safeBottom = safeBottom;
        geometry = new LensGeometry(bookLeft, bookTop, bookWidth, bookHeight); geometry.aim(targetX, targetY);
        setClipChildren(false); setClipToPadding(false); setClickable(false);
        lens = new LensView(context); addView(lens, new LayoutParams(ui.dp(200), ui.dp(200), Gravity.TOP | Gravity.LEFT));
        marker = new AimMarker(context, ui.primary); marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(marker, new LayoutParams(ui.dp(18), ui.dp(18), Gravity.TOP | Gravity.LEFT));
        dismiss = ui.icon("close", "关闭放大镜"); dismiss.setBackground(ui.toggleBackground(true));
        addView(dismiss, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT)); dismiss.setOnClickListener(view -> onClose.run());
        layoutLens();
    }
    void aim(float x, float y) { if (!closed) { geometry.aim(x, y); layoutLens(); lens.invalidate(); } }
    void updateGeometry(int left, int top, int width, int height, int safeLeft, int safeTop, int safeRight, int safeBottom) {
        if (closed || width < 1 || height < 1) return;
        geometry.setBookFrame(left, top, width, height); bookLeft = left; bookTop = top; bookWidth = width; bookHeight = height;
        this.safeLeft = safeLeft; this.safeTop = safeTop; this.safeRight = safeRight; this.safeBottom = safeBottom;
        layoutLens(); lens.invalidate();
    }
    /** Takes ownership of the replacement snapshot. */
    boolean replaceSnapshot(PageSnapshot<Map<Integer, Bitmap>> value) {
        if (closed) { value.close(); return false; }
        MagnifierPages<Bitmap> replacement;
        try { replacement = new MagnifierPages<>(value, Bitmap::recycle); }
        catch (RuntimeException | OutOfMemoryError error) { value.close(); return false; }
        MagnifierPages<Bitmap> old = pages; pages = replacement; snapshot = value; lens.invalidate(); old.close(); return true;
    }
    void setEnhancedPages(Map<Integer, Bitmap> value) { pages.replace(value); if (!closed) lens.invalidate(); }
    @Override public void close() { if (!closed) { closed = true; lens.dispose(); pages.close(); } }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) { super.onSizeChanged(w, h, oldw, oldh); layoutLens(); }
    @Override public boolean onTouchEvent(MotionEvent event) { return false; }

    private void layoutLens() {
        if (getWidth() <= 0 || getHeight() <= 0 || closed) return;
        float[] area = geometry.layout(getWidth(), getHeight(), safeLeft, safeTop, safeRight, safeBottom, ui.dp(200), ui.dp(8));
        int diameter = Math.max(1, Math.round(area[2]));
        LayoutParams params = (LayoutParams)lens.getLayoutParams();
        if (params.width != diameter || params.height != diameter) { params.width = diameter; params.height = diameter; lens.setLayoutParams(params); }
        lens.setX(area[0]); lens.setY(area[1]);
        float maxX = Math.max(safeLeft, getWidth() - safeRight - ui.dp(48));
        float maxY = Math.max(safeTop, getHeight() - safeBottom - ui.dp(48));
        dismiss.setX(Math.max(safeLeft, Math.min(maxX, area[0] + diameter - ui.dp(36))));
        dismiss.setY(Math.max(safeTop, Math.min(maxY, area[1] - ui.dp(12))));
        marker.setX(geometry.targetX() - ui.dp(9)); marker.setY(geometry.targetY() - ui.dp(9));
        boolean offset = Math.abs(geometry.targetX() - (area[0] + diameter / 2f)) > ui.dp(1) ||
                Math.abs(geometry.targetY() - (area[1] + diameter / 2f)) > ui.dp(1);
        marker.setVisibility(offset ? VISIBLE : INVISIBLE);
    }

    private static final class AimMarker extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        AimMarker(Context context, int color) { super(context); paint.setColor(color); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2 * getResources().getDisplayMetrics().density); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) * .65f;
            canvas.drawCircle(x, y, r, paint); canvas.drawLine(x - r, y, x + r, y, paint); canvas.drawLine(x, y - r, x, y + r, paint);
        }
    }
    private final class LensView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path clip = new Path();
        private final ScaleGestureDetector scale;
        private int pointer = -1;
        private float lastX, lastY;
        private boolean disposed;
        LensView(Context context) {
            super(context); setFocusable(true);
            setContentDescription("浮动放大镜，可拖动到想看的位置，双指调整放大倍数；松手后保留。");
            scale = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector detector) {
                    float factor = detector.getScaleFactor();
                    if (Float.isFinite(factor) && factor > 0) magnification = Math.max(1.5f, Math.min(5, magnification * factor));
                    invalidate(); return true;
                }
            });
        }
        void dispose() { disposed = true; }
        private float rawX(MotionEvent e, int index) { return e.getRawX() - e.getX(0) + e.getX(index); }
        private float rawY(MotionEvent e, int index) { return e.getRawY() - e.getY(0) + e.getY(index); }
        @Override public boolean onTouchEvent(MotionEvent event) {
            scale.onTouchEvent(event);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    float dx = event.getX() - getWidth() / 2f, dy = event.getY() - getHeight() / 2f;
                    float radius = Math.min(getWidth(), getHeight()) / 2f;
                    if (dx * dx + dy * dy > radius * radius) return false;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    pointer = event.getPointerId(0); lastX = rawX(event, 0); lastY = rawY(event, 0); return true;
                case MotionEvent.ACTION_MOVE:
                    int index = event.findPointerIndex(pointer);
                    if (index >= 0) {
                        float x = rawX(event, index), y = rawY(event, index);
                        if (event.getPointerCount() == 1 && !scale.isInProgress()) aim(geometry.targetX() + x - lastX, geometry.targetY() + y - lastY);
                        lastX = x; lastY = y;
                    }
                    return true;
                case MotionEvent.ACTION_POINTER_UP:
                    int leaving = event.getActionIndex();
                    if (event.getPointerId(leaving) == pointer) {
                        int next = leaving == 0 ? 1 : 0;
                        if (next < event.getPointerCount()) { pointer = event.getPointerId(next); lastX = rawX(event, next); lastY = rawY(event, next); }
                        else pointer = -1;
                    } else {
                        int active = event.findPointerIndex(pointer);
                        if (active >= 0) { lastX = rawX(event, active); lastY = rawY(event, active); }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    int active = event.findPointerIndex(pointer);
                    if (active >= 0 && event.getPointerCount() == 1 && !scale.isInProgress()) {
                        aim(geometry.targetX() + rawX(event, active) - lastX, geometry.targetY() + rawY(event, active) - lastY);
                    }
                    pointer = -1; performClick(); return true;
                case MotionEvent.ACTION_CANCEL: pointer = -1; return true;
                default: return true;
            }
        }
        @Override public boolean performClick() { super.performClick(); return true; }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (disposed || getWidth() == 0 || getHeight() == 0) return;
            float x = getWidth() / 2f, y = getHeight() / 2f, radius = Math.max(1, Math.min(x, y) - ui.dp(2));
            clip.reset(); clip.addCircle(x, y, radius, Path.Direction.CW); canvas.save(); canvas.clipPath(clip); canvas.drawColor(ui.ground);
            canvas.save(); canvas.translate(x, y); canvas.scale(magnification, magnification);
            canvas.translate(-(geometry.targetX() - bookLeft), -(geometry.targetY() - bookTop));
            float[] size = PageLayout.leaf(bookWidth, bookHeight, snapshot.single, snapshot.ratio);
            float width = size[0], height = size[1], spine = bookWidth / 2f, top = (bookHeight - height) / 2f;
            if (snapshot.single) drawPage(canvas, snapshot.left, new RectF(spine - width / 2, top, spine + width / 2, top + height));
            else {
                drawPage(canvas, snapshot.left, new RectF(spine - width, top, spine, top + height));
                drawPage(canvas, snapshot.right, new RectF(spine, top, spine + width, top + height));
            }
            canvas.restore();
            canvas.restore();
            paint.setShader(null); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(ui.dp(2)); paint.setColor(ui.primary); canvas.drawCircle(x, y, radius, paint);
            paint.setAlpha(150); float shortGap = ui.dp(5), arm = ui.dp(10);
            canvas.drawLine(x - arm, y, x - shortGap, y, paint); canvas.drawLine(x + shortGap, y, x + arm, y, paint);
            canvas.drawLine(x, y - arm, x, y - shortGap, paint); canvas.drawLine(x, y + shortGap, x, y + arm, paint);
            paint.setAlpha(255); paint.setStyle(Paint.Style.FILL);
        }
        private void drawPage(Canvas canvas, int page, RectF destination) {
            paint.setShader(null); paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); paint.setAlpha(page < 0 ? 85 : 255);
            Bitmap image = pages.page(page);
            if (image == null) canvas.drawRect(destination, paint); else canvas.drawBitmap(image, null, destination, paint);
            paint.setAlpha(255);
        }
    }
}
