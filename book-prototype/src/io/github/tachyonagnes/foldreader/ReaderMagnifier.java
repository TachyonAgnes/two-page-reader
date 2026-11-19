// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import java.util.Map;

/** Temporary inspection layer over the current spread; it never changes reading position. */
final class ReaderMagnifier extends FrameLayout implements AutoCloseable {
    private final MagnifierPages<Bitmap> pages;
    private final ZoomCanvas zoom;
    private boolean closed;
    ReaderMagnifier(Context context, PageSnapshot<Map<Integer, Bitmap>> snapshot,
                    int pageLeft, int pageTop, int pageRight, int pageBottom,
                    int safeTop, int safeRight, int safeBottom, Runnable onClose) {
        super(context); pages = new MagnifierPages<>(snapshot, Bitmap::recycle); ReaderUi ui = new ReaderUi(context); setBackgroundColor(ui.ground);
        zoom = new ZoomCanvas(context, snapshot, pages, ui.ground);
        LayoutParams content = new LayoutParams(-1, -1); content.setMargins(pageLeft, pageTop, pageRight, pageBottom); addView(zoom, content);
        ImageButton close = ui.icon("close", "关闭放大镜"); close.setBackground(ui.toggleBackground(true));
        LayoutParams closeParams = new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.RIGHT);
        closeParams.setMargins(0, safeTop + ui.dp(12), safeRight + ui.dp(12), 0); addView(close, closeParams);
        close.setOnClickListener(view -> onClose.run());
        LinearLayout controls = new LinearLayout(context); controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)); controls.setBackground(ui.shape(ui.surface, 12)); controls.setElevation(ui.dp(8));
        ImageButton less = ui.icon("minus", "缩小书页"); controls.addView(less);
        Button level = ui.button("200%", false); level.setContentDescription("重置放大镜位置和倍数"); controls.addView(level);
        ImageButton more = ui.icon("plus", "放大书页"); controls.addView(more);
        LayoutParams toolbar = new LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        toolbar.setMargins(0, 0, 0, safeBottom + ui.dp(12)); addView(controls, toolbar);
        zoom.changed = () -> {
            int percent = Math.round(zoom.scale() * 100); level.setText(percent + "%");
            level.setContentDescription("书页放大 " + percent + "%，点击重置位置和倍数");
            less.setEnabled(zoom.scale() > 1.001f); more.setEnabled(zoom.scale() < 5.999f);
        };
        less.setOnClickListener(view -> zoom.zoomBy(1 / 1.35f)); more.setOnClickListener(view -> zoom.zoomBy(1.35f));
        level.setOnClickListener(view -> zoom.reset()); zoom.changed.run();
    }
    void setEnhancedPages(Map<Integer, Bitmap> value) { pages.replace(value); if (!closed) zoom.invalidate(); }
    @Override public void close() { if (!closed) { closed = true; zoom.dispose(); pages.close(); } }

    private static final class ZoomCanvas extends View {
        private final PageSnapshot<Map<Integer, Bitmap>> snapshot;
        private final MagnifierPages<Bitmap> pages;
        private final ZoomTransform transform = new ZoomTransform();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final PanZoomGesture gesture;
        private final int ground;
        private boolean disposed;
        Runnable changed;
        ZoomCanvas(Context context, PageSnapshot<Map<Integer, Bitmap>> snapshot, MagnifierPages<Bitmap> pages, int ground) {
            super(context); this.snapshot = snapshot; this.pages = pages; this.ground = ground;
            setContentDescription("放大镜：拖动查看书页，双指缩放；底部按钮也可调整倍数。");
            setFocusable(true);
            gesture = new PanZoomGesture(this, context, new PanZoomGesture.Target() {
                @Override public void pan(float dx, float dy) { transform.pan(dx, dy); invalidate(); }
                @Override public void zoom(float factor, float x, float y) {
                    transform.zoomAt(factor, x, y); if (changed != null) changed.run(); invalidate();
                }
            });
        }
        float scale() { return transform.scale(); }
        void zoomBy(float factor) { transform.zoomAt(factor, getWidth() / 2f, getHeight() / 2f); if (changed != null) changed.run(); invalidate(); }
        void reset() { transform.reset(); if (changed != null) changed.run(); invalidate(); }
        void dispose() { disposed = true; }
        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) { super.onSizeChanged(w, h, oldw, oldh); transform.resize(w, h); }
        @Override public boolean onTouchEvent(MotionEvent event) { return gesture.touch(event); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (disposed || getWidth() == 0 || getHeight() == 0) return;
            canvas.drawColor(ground);
            float[] size = PageLayout.leaf(getWidth(), getHeight(), snapshot.single, snapshot.ratio);
            float width = size[0], height = size[1], spine = getWidth() / 2f, top = (getHeight() - height) / 2f;
            canvas.save(); canvas.translate(spine + transform.x(), getHeight() / 2f + transform.y());
            canvas.scale(transform.scale(), transform.scale()); canvas.translate(-spine, -getHeight() / 2f);
            if (snapshot.single) {
                drawPage(canvas, snapshot.left, new RectF(spine - width / 2, top, spine + width / 2, top + height));
            } else {
                drawPage(canvas, snapshot.left, new RectF(spine - width, top, spine, top + height));
                drawPage(canvas, snapshot.right, new RectF(spine, top, spine + width, top + height));
                float shade = Math.max(3, width * .025f);
                paint.setShader(new LinearGradient(spine - shade, 0, spine + shade, 0,
                        new int[] {0x00000000, 0x20000000, 0x00000000}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
                canvas.drawRect(spine - shade, top, spine + shade, top + height, paint); paint.setShader(null);
            }
            canvas.restore();
        }
        private void drawPage(Canvas canvas, int page, RectF destination) {
            paint.setShader(null); paint.setColor(Color.WHITE); paint.setAlpha(page < 0 ? 85 : 255);
            Bitmap image = pages.page(page);
            if (image == null) canvas.drawRect(destination, paint); else canvas.drawBitmap(image, null, destination, paint);
            paint.setAlpha(255);
        }
    }
}
