// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Map;

/** A persistent, draggable lens; touches outside its glass pass through to the reader. */
final class ReaderMagnifier extends FrameLayout implements AutoCloseable {
    private final ReaderUi ui;
    private final SharedPreferences preferences;
    private final LensGeometry geometry;
    private final LensView lens;
    private final View marker;
    private final ImageButton dismiss, resize;
    private PageSnapshot<Map<Integer, Bitmap>> snapshot;
    private MagnifierPages<Bitmap> pages;
    private int bookLeft, bookTop, bookWidth, bookHeight, safeLeft, safeTop, safeRight, safeBottom;
    private boolean closed;
    private float magnification = 2.5f;
    private float preferredWidth, preferredHeight, resizeWidth, resizeHeight, resizePreferredWidth, resizePreferredHeight;
    private AlertDialog sizeDialog;

    ReaderMagnifier(Context context, SharedPreferences preferences, PageSnapshot<Map<Integer, Bitmap>> snapshot,
                    int bookLeft, int bookTop, int bookWidth, int bookHeight,
                    int safeLeft, int safeTop, int safeRight, int safeBottom,
                    float targetX, float targetY, Runnable onClose) {
        super(context); ui = new ReaderUi(context); this.preferences = preferences; this.snapshot = snapshot;
        preferredWidth = LensSizePreferences.width(preferences) * density(); preferredHeight = LensSizePreferences.height(preferences) * density();
        pages = new MagnifierPages<>(snapshot, Bitmap::recycle);
        this.bookLeft = bookLeft; this.bookTop = bookTop; this.bookWidth = bookWidth; this.bookHeight = bookHeight;
        this.safeLeft = safeLeft; this.safeTop = safeTop; this.safeRight = safeRight; this.safeBottom = safeBottom;
        geometry = new LensGeometry(bookLeft, bookTop, bookWidth, bookHeight); geometry.aim(targetX, targetY);
        setClipChildren(false); setClipToPadding(false); setClickable(false); setSaveEnabled(false); setSaveFromParentEnabled(false); setMotionEventSplittingEnabled(false);
        lens = new LensView(context); addView(lens, new LayoutParams(ui.dp(280), ui.dp(180), Gravity.TOP | Gravity.LEFT));
        marker = new AimMarker(context, ui.primary); marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(marker, new LayoutParams(ui.dp(18), ui.dp(18), Gravity.TOP | Gravity.LEFT));
        dismiss = ui.icon("close", "关闭放大镜"); dismiss.setBackground(ui.toggleBackground(true));
        addView(dismiss, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT)); dismiss.setOnClickListener(view -> onClose.run());
        resize = ui.icon("resize", "调整放大镜宽度和高度，拖动手柄或点按使用滑块"); resize.setBackground(ui.toggleBackground(true));
        addView(resize, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        resize.setOnClickListener(view -> showSizeDialog());
        LensResizeGesture resizing = new LensResizeGesture(resize, ViewConfiguration.get(context).getScaledTouchSlop(), new LensResizeGesture.Target() {
            @Override public void begin() {
                float[] area = lensArea(); resizeWidth = area[2]; resizeHeight = area[3];
                resizePreferredWidth = preferredWidth; resizePreferredHeight = preferredHeight;
            }
            @Override public void resize(float dx, float dy) {
                float[] available = available();
                preferredWidth = Math.abs(dx) < ui.dp(2) ? resizePreferredWidth : boundedSize(resizeWidth + 2 * dx, available[0]);
                preferredHeight = Math.abs(dy) < ui.dp(2) ? resizePreferredHeight : boundedSize(resizeHeight + 2 * dy, available[1]);
                layoutLens(); lens.invalidate();
            }
            @Override public void finish(boolean commit) {
                if (commit) saveSize();
                else { preferredWidth = resizePreferredWidth; preferredHeight = resizePreferredHeight; layoutLens(); lens.invalidate(); }
            }
            @Override public void click() { resize.performClick(); }
        });
        resize.setOnTouchListener((view, event) -> resizing.touch(event));
        layoutLens();
    }
    void aim(float x, float y) { if (!closed) { geometry.aim(x, y); layoutLens(); lens.invalidate(); } }
    void updateGeometry(int left, int top, int width, int height, int safeLeft, int safeTop, int safeRight, int safeBottom) {
        if (closed || width < 1 || height < 1) return;
        if (sizeDialog != null && sizeDialog.isShowing() &&
                (left != bookLeft || top != bookTop || width != bookWidth || height != bookHeight ||
                 safeLeft != this.safeLeft || safeTop != this.safeTop || safeRight != this.safeRight || safeBottom != this.safeBottom)) sizeDialog.dismiss();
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
    @Override public void close() { if (!closed) { closed = true; if (sizeDialog != null) sizeDialog.dismiss(); lens.dispose(); pages.close(); } }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if ((w != oldw || h != oldh) && oldw > 0 && oldh > 0 && sizeDialog != null && sizeDialog.isShowing()) sizeDialog.dismiss();
        layoutLens();
    }
    @Override public boolean onTouchEvent(MotionEvent event) { return false; }

    private float density() { return getResources().getDisplayMetrics().density; }
    private float[] available() { return LensGeometry.available(getWidth(), getHeight(), safeLeft, safeTop, safeRight, safeBottom, ui.dp(8)); }
    private float[] lensArea() {
        return geometry.layout(getWidth(), getHeight(), safeLeft, safeTop, safeRight, safeBottom, preferredWidth, preferredHeight, ui.dp(8));
    }
    private float boundedSize(float value, float maximum) {
        maximum = Math.min(maximum, ui.dp(LensSizePreferences.MAX_DP));
        return Math.max(Math.min(ui.dp(LensSizePreferences.MIN_DP), maximum), Math.min(maximum, value));
    }
    private void saveSize() { LensSizePreferences.save(preferences, preferredWidth / density(), preferredHeight / density()); }

    private void layoutLens() {
        if (getWidth() <= 0 || getHeight() <= 0 || closed) return;
        float[] area = lensArea();
        int width = Math.max(1, Math.round(area[2])), height = Math.max(1, Math.round(area[3]));
        LayoutParams params = (LayoutParams)lens.getLayoutParams();
        if (params.width != width || params.height != height) { params.width = width; params.height = height; lens.setLayoutParams(params); }
        lens.setX(area[0]); lens.setY(area[1]);
        float maxX = Math.max(safeLeft, getWidth() - safeRight - ui.dp(48));
        float maxY = Math.max(safeTop, getHeight() - safeBottom - ui.dp(48));
        dismiss.setX(Math.max(safeLeft, Math.min(maxX, area[0] + width - ui.dp(36))));
        dismiss.setY(Math.max(safeTop, Math.min(maxY, area[1] - ui.dp(12))));
        resize.setX(Math.max(safeLeft, Math.min(maxX, area[0] + width - ui.dp(36))));
        resize.setY(Math.max(safeTop, Math.min(maxY, area[1] + height - ui.dp(36))));
        marker.setX(geometry.targetX() - ui.dp(9)); marker.setY(geometry.targetY() - ui.dp(9));
        boolean offset = Math.abs(geometry.targetX() - (area[0] + width / 2f)) > ui.dp(1) ||
                Math.abs(geometry.targetY() - (area[1] + height / 2f)) > ui.dp(1);
        marker.setVisibility(offset ? VISIBLE : INVISIBLE);
    }

    /** Sliders provide precise, keyboard- and screen-reader-accessible sizing. */
    private void showSizeDialog() {
        if (closed || getWidth() <= 0 || getHeight() <= 0 || (sizeDialog != null && sizeDialog.isShowing())) return;
        float oldWidth = preferredWidth, oldHeight = preferredHeight;
        float[] bounds = available(), area = lensArea();
        int maxWidth = Math.max(1, Math.min(Math.round(LensSizePreferences.MAX_DP), Math.round(bounds[0] / density())));
        int maxHeight = Math.max(1, Math.min(Math.round(LensSizePreferences.MAX_DP), Math.round(bounds[1] / density())));
        int minWidth = Math.min(Math.round(LensSizePreferences.MIN_DP), maxWidth), minHeight = Math.min(Math.round(LensSizePreferences.MIN_DP), maxHeight);
        LinearLayout content = new LinearLayout(getContext()); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(8));
        ScrollView scroll = new ScrollView(getContext()); scroll.setVerticalScrollBarEnabled(false); scroll.addView(content);
        TextView hint = ui.text("拖动镜片右下角也可调整；双指可调节放大倍数。", 14, false); content.addView(hint);
        SeekBar widthBar = sizeSlider(content, "宽度", minWidth, maxWidth, Math.round(area[2] / density()), true);
        SeekBar heightBar = sizeSlider(content, "高度", minHeight, maxHeight, Math.round(area[3] / density()), false);
        final boolean[] applied = {false};
        AlertDialog dialog = new AlertDialog.Builder(getContext()).setTitle("放大镜尺寸").setView(scroll)
                .setNegativeButton("取消", null).setNeutralButton("重置", null).setPositiveButton("应用", null).create();
        sizeDialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (!applied[0] && !closed) { preferredWidth = oldWidth; preferredHeight = oldHeight; layoutLens(); lens.invalidate(); }
            if (sizeDialog == dialog) sizeDialog = null;
        });
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 440);
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                widthBar.setProgress(Math.max(0, Math.min(widthBar.getMax(), Math.round(LensSizePreferences.DEFAULT_WIDTH_DP) - minWidth)));
                heightBar.setProgress(Math.max(0, Math.min(heightBar.getMax(), Math.round(LensSizePreferences.DEFAULT_HEIGHT_DP) - minHeight)));
                preferredWidth = ui.dp(LensSizePreferences.DEFAULT_WIDTH_DP); preferredHeight = ui.dp(LensSizePreferences.DEFAULT_HEIGHT_DP);
                layoutLens(); lens.invalidate();
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> { applied[0] = true; saveSize(); dialog.dismiss(); });
        });
        dialog.show();
    }
    private SeekBar sizeSlider(LinearLayout content, String label, int minimum, int maximum, int value, boolean width) {
        TextView title = ui.text(label, 14, true); title.setPadding(0, ui.dp(12), 0, 0); content.addView(title);
        SeekBar slider = new SeekBar(getContext()); slider.setMax(maximum - minimum); slider.setKeyProgressIncrement(1);
        slider.setProgress(Math.max(0, Math.min(slider.getMax(), value - minimum))); slider.setMinHeight(ui.dp(48));
        slider.setContentDescription("放大镜" + label); content.addView(slider, new LinearLayout.LayoutParams(-1, ui.dp(48)));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (width) preferredWidth = (minimum + progress) * density(); else preferredHeight = (minimum + progress) * density();
                layoutLens(); lens.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        return slider;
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
        private final RectF outline = new RectF();
        private final LensGesture gesture;
        private boolean disposed;
        LensView(Context context) {
            super(context); setFocusable(true);
            setContentDescription("浮动放大镜，可拖动到想看的位置，双指调整放大倍数；松手后保留。");
            gesture = new LensGesture(this, ui.dp(24), new LensGesture.Target() {
                @Override public void drag(float dx, float dy) { aim(geometry.targetX() + dx, geometry.targetY() + dy); }
                @Override public void zoom(float factor) {
                    magnification = LensGesture.magnify(magnification, factor); invalidate();
                }
                @Override public void click() { performClick(); }
            });
        }
        void dispose() { disposed = true; }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN &&
                    !LensGeometry.contains(event.getX(), event.getY(), getWidth(), getHeight(), ui.dp(14))) return false;
            return gesture.touch(event);
        }
        @Override public boolean performClick() { super.performClick(); return true; }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (disposed || getWidth() == 0 || getHeight() == 0) return;
            float x = getWidth() / 2f, y = getHeight() / 2f;
            float inset = Math.min(ui.dp(2), Math.min(x, y) / 2f);
            outline.set(inset, inset, getWidth() - inset, getHeight() - inset);
            float radius = Math.min(ui.dp(14), Math.min(outline.width(), outline.height()) / 2f);
            clip.reset(); clip.addRoundRect(outline, radius, radius, Path.Direction.CW); canvas.save(); canvas.clipPath(clip); canvas.drawColor(ui.ground);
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
            paint.setShader(null); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(ui.dp(2)); paint.setColor(ui.primary); canvas.drawRoundRect(outline, radius, radius, paint);
            paint.setAlpha(150); float shortGap = ui.dp(5), arm = ui.dp(10);
            canvas.drawLine(x - arm, y, x - shortGap, y, paint); canvas.drawLine(x + shortGap, y, x + arm, y, paint);
            canvas.drawLine(x, y - arm, x, y - shortGap, paint); canvas.drawLine(x, y + shortGap, x, y + arm, paint);
            paint.setAlpha(255); paint.setStyle(Paint.Style.FILL);
        }
        private void drawPage(Canvas canvas, int page, RectF destination) {
            Bitmap image = pages.page(page);
            paint.setShader(null); paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); paint.setAlpha(page < 0 && image == null ? 85 : 255);
            if (image == null) canvas.drawRect(destination, paint); else canvas.drawBitmap(image, null, destination, paint);
            paint.setAlpha(255);
        }
    }
}
