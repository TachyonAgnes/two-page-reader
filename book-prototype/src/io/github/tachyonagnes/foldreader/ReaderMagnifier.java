// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import io.github.tachyonagnes.foldreader.prototype.R;
import java.util.Map;

/** Floating or fixed magnification with a draggable source target. */
final class ReaderMagnifier extends FrameLayout implements AutoCloseable {
    private final ReaderUi ui;
    private final SharedPreferences preferences;
    private final Runnable onSplitChanged;
    private final LensGeometry geometry;
    private final LensView lens;
    private final AimArea targetArea;
    private final View marker, toolbar;
    private final ImageButton dismiss, resize, settings, fixedResize;
    private PageSnapshot<Map<Integer, Bitmap>> snapshot;
    private MagnifierPages<Bitmap> pages;
    private int bookLeft, bookTop, bookWidth, bookHeight, safeLeft, safeTop, safeRight, safeBottom;
    private boolean closed;
    private static final float FLOATING_ZOOM = 2f;
    private float preferredWidth, preferredHeight, resizeWidth, resizeHeight, resizePreferredWidth, resizePreferredHeight;
    private int positionMode;
    private int committedMode;
    private float committedHeight;
    private boolean followPageWidth, resizeFollowPageWidth;
    private AlertDialog sizeDialog;

    ReaderMagnifier(Context context, SharedPreferences preferences, PageSnapshot<Map<Integer, Bitmap>> snapshot,
                    int bookLeft, int bookTop, int bookWidth, int bookHeight,
                    int safeLeft, int safeTop, int safeRight, int safeBottom,
                    float targetX, float targetY, Runnable onClose, Runnable onSplitChanged) {
        super(context); ui = new ReaderUi(context); this.preferences = preferences; this.snapshot = snapshot; this.onSplitChanged = onSplitChanged;
        preferredWidth = LensSizePreferences.width(preferences) * density(); preferredHeight = LensSizePreferences.height(preferences) * density();
        followPageWidth = LensSizePreferences.pageWidth(preferences); positionMode = LensSizePreferences.mode(preferences);
        committedMode = positionMode; committedHeight = preferredHeight;
        pages = new MagnifierPages<>(snapshot, Bitmap::recycle);
        this.bookLeft = bookLeft; this.bookTop = bookTop; this.bookWidth = bookWidth; this.bookHeight = bookHeight;
        this.safeLeft = safeLeft; this.safeTop = safeTop; this.safeRight = safeRight; this.safeBottom = safeBottom;
        geometry = new LensGeometry(bookLeft, bookTop, bookWidth, bookHeight); geometry.aim(targetX, targetY);
        setClipChildren(false); setClipToPadding(false); setClickable(false); setSaveEnabled(false); setSaveFromParentEnabled(false); setMotionEventSplittingEnabled(false);
        targetArea = new AimArea(context); targetArea.setVisibility(View.GONE);
        addView(targetArea, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        lens = new LensView(context); addView(lens, new LayoutParams(ui.dp(280), ui.dp(180), Gravity.TOP | Gravity.LEFT));
        marker = new AimMarker(context, ui.primary); marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(marker, new LayoutParams(ui.dp(18), ui.dp(18), Gravity.TOP | Gravity.LEFT));
        toolbar = new View(context); toolbar.setBackgroundColor(ui.surface); toolbar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        toolbar.setVisibility(View.GONE); addView(toolbar, new LayoutParams(-1, ui.dp(48), Gravity.TOP | Gravity.LEFT));
        settings = ui.icon("settings", "放大镜设置：显示方式和尺寸"); settings.setBackground(ui.toggleBackground(true));
        addView(settings, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT)); settings.setOnClickListener(view -> showSizeDialog());
        dismiss = ui.icon("close", "关闭放大镜"); dismiss.setBackground(ui.toggleBackground(true));
        addView(dismiss, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT)); dismiss.setOnClickListener(view -> onClose.run());
        resize = ui.icon("resize", "放大镜设置；拖动手柄调整大小，点按选择模式和尺寸"); resize.setBackground(ui.toggleBackground(true));
        addView(resize, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        resize.setOnClickListener(view -> showSizeDialog());
        fixedResize = ui.icon("height", "拖动调整固定放大区域高度，点按打开设置"); fixedResize.setBackground(ui.toggleBackground(false));
        fixedResize.setVisibility(View.GONE); addView(fixedResize, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        fixedResize.setOnClickListener(view -> showSizeDialog());
        LensResizeGesture.Target resizeTarget = new LensResizeGesture.Target() {
            @Override public void begin() {
                float[] area = lensArea(); resizeWidth = area[2]; resizeHeight = area[3];
                resizePreferredWidth = preferredWidth; resizePreferredHeight = preferredHeight;
                resizeFollowPageWidth = followPageWidth;
            }
            @Override public void resize(float dx, float dy) {
                float[] available = available();
                if (positionMode == LensGeometry.FLOATING && Math.abs(dx) >= ui.dp(2)) {
                    preferredWidth = boundedSize(resizeWidth + 2 * dx, available[0]); followPageWidth = false;
                } else { preferredWidth = resizePreferredWidth; followPageWidth = resizeFollowPageWidth; }
                float maxHeight = positionMode == LensGeometry.FLOATING ? available[1] : maxFixedHeight();
                float heightDelta = SplitViewport.resizeHeightDelta(positionMode, dy);
                preferredHeight = Math.abs(dy) < ui.dp(2) ? resizePreferredHeight : boundedSize(resizeHeight + heightDelta, maxHeight);
                layoutLens(); lens.invalidate();
            }
            @Override public void finish(boolean commit) {
                if (commit) { saveSize(); commitSplit(); }
                else { preferredWidth = resizePreferredWidth; preferredHeight = resizePreferredHeight; followPageWidth = resizeFollowPageWidth; layoutLens(); lens.invalidate(); }
            }
            @Override public void click() { if (positionMode == LensGeometry.FLOATING) resize.performClick(); else fixedResize.performClick(); }
        };
        LensResizeGesture resizing = new LensResizeGesture(resize, ViewConfiguration.get(context).getScaledTouchSlop(), resizeTarget);
        LensResizeGesture fixedResizing = new LensResizeGesture(fixedResize, ViewConfiguration.get(context).getScaledTouchSlop(), resizeTarget);
        resize.setOnTouchListener((view, event) -> resizing.touch(event));
        fixedResize.setOnTouchListener((view, event) -> fixedResizing.touch(event));
        layoutLens();
    }
    void aim(float x, float y) { if (!closed) { geometry.aim(x, y); layoutLens(); lens.invalidate(); } }
    /** Reposition only after a committed turn, using the newly settled spread. */
    void pageTurned(int direction, boolean single, int leftPage, int rightPage) {
        if (closed || direction == 0 || getWidth() < 1 || getHeight() < 1) return;
        float[] area = lensArea();
        float scale = positionMode == LensGeometry.FLOATING ? FLOATING_ZOOM : fixedScale(area[2]);
        float[] leaf = PageLayout.leaf(bookWidth, bookHeight, single, snapshot.ratio);
        float[] point = MagnifierTarget.afterTurn(direction, single, leftPage, rightPage,
                bookLeft, bookTop, bookWidth, bookHeight, leaf[0], leaf[1], area[2] / scale, area[3] / scale);
        if (point != null) aim(point[0], point[1]);
    }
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
        MagnifierPages<Bitmap> old = pages; pages = replacement; snapshot = value; layoutLens(); lens.invalidate(); old.close(); return true;
    }
    void setEnhancedPages(Map<Integer, Bitmap> value) { pages.replace(value); if (!closed) lens.invalidate(); }
    @Override public void close() { if (!closed) { closed = true; if (sizeDialog != null) sizeDialog.dismiss(); lens.dispose(); pages.close(); } }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if ((w != oldw || h != oldh) && oldw > 0 && oldh > 0 && sizeDialog != null && sizeDialog.isShowing()) sizeDialog.dismiss();
        layoutLens(); if (!closed && onSplitChanged != null) onSplitChanged.run();
    }
    @Override public boolean onTouchEvent(MotionEvent event) { return false; }

    private float density() { return getResources().getDisplayMetrics().density; }
    private float[] available() { return LensGeometry.available(getWidth(), getHeight(), safeLeft, safeTop, safeRight, safeBottom, ui.dp(8)); }
    private float fixedScale(float panelWidth) { return SplitViewport.fixedZoom(panelWidth, bookWidth); }
    private float maxFixedHeight() {
        float width = Math.max(1, getWidth() - safeLeft - safeRight);
        return SplitViewport.maxFilledPanelHeight(getHeight(), safeTop, safeBottom, ui.dp(48), ui.dp(160), fixedScale(width));
    }
    private float fixedHeight(float preferred) {
        return Math.max(1, Math.min(preferred, maxFixedHeight()));
    }
    int[] bookMargins(int baseTop, int baseBottom) {
        if (closed || getWidth() <= 0 || getHeight() <= 0 || committedMode == LensGeometry.FLOATING) return new int[] {baseTop, baseBottom};
        return SplitViewport.bookMargins(getHeight(), baseTop, baseBottom, safeTop, safeBottom, committedMode,
                fixedHeight(committedHeight), 0, ui.dp(48));
    }
    private void commitSplit() {
        committedMode = positionMode; committedHeight = preferredHeight;
        if (!closed && onSplitChanged != null) onSplitChanged.run();
    }
    private float[] lensArea() {
        float width = followPageWidth ? SplitViewport.pageWidth(bookWidth, snapshot.single) : preferredWidth;
        return positionMode == LensGeometry.FLOATING ?
                geometry.layout(getWidth(), getHeight(), safeLeft, safeTop, safeRight, safeBottom, width, preferredHeight, ui.dp(8)) :
                SplitViewport.filledPanel(getWidth(), getHeight(), safeLeft, safeTop, safeRight, safeBottom,
                        preferredHeight, ui.dp(48), ui.dp(160), bookWidth, positionMode);
    }
    private float boundedSize(float value, float maximum) {
        maximum = Math.min(maximum, ui.dp(LensSizePreferences.MAX_DP));
        return Math.max(Math.min(ui.dp(LensSizePreferences.MIN_DP), maximum), Math.min(maximum, value));
    }
    private void saveSize() { LensSizePreferences.save(preferences, preferredWidth / density(), preferredHeight / density(), followPageWidth, positionMode); }

    private void layoutLens() {
        if (getWidth() <= 0 || getHeight() <= 0 || closed) return;
        float[] area = lensArea();
        int width = Math.max(1, Math.round(area[2])), height = Math.max(1, Math.round(area[3]));
        LayoutParams params = (LayoutParams)lens.getLayoutParams();
        if (params.width != width || params.height != height) { params.width = width; params.height = height; lens.setLayoutParams(params); }
        lens.setX(area[0]); lens.setY(area[1]);
        boolean fixed = positionMode != LensGeometry.FLOATING;
        float maxX = Math.max(safeLeft, getWidth() - safeRight - ui.dp(48));
        float maxY = Math.max(safeTop, getHeight() - safeBottom - ui.dp(48));
        toolbar.setVisibility(fixed ? VISIBLE : GONE); resize.setVisibility(fixed ? GONE : VISIBLE);
        fixedResize.setVisibility(fixed && width >= ui.dp(144) ? VISIBLE : GONE);
        if (fixed) {
            float toolbarY = SplitViewport.toolbarTop(area, positionMode, ui.dp(48));
            LayoutParams bar = (LayoutParams)toolbar.getLayoutParams();
            if (bar.width != width) { bar.width = width; toolbar.setLayoutParams(bar); }
            toolbar.setX(area[0]); toolbar.setY(toolbarY);
            settings.setX(area[0]); settings.setY(toolbarY);
            dismiss.setX(area[0] + width - ui.dp(48)); dismiss.setY(toolbarY);
            fixedResize.setX(area[0] + (width - ui.dp(48)) / 2f); fixedResize.setY(toolbarY);
        } else {
            settings.setX(Math.max(safeLeft, Math.min(maxX, area[0] - ui.dp(12))));
            settings.setY(Math.max(safeTop, Math.min(maxY, area[1] - ui.dp(12))));
            dismiss.setX(Math.max(safeLeft, Math.min(maxX, area[0] + width - ui.dp(36))));
            dismiss.setY(Math.max(safeTop, Math.min(maxY, area[1] - ui.dp(12))));
            resize.setX(Math.max(safeLeft, Math.min(maxX, area[0] + width - ui.dp(36))));
            resize.setY(Math.max(safeTop, Math.min(maxY, area[1] + height - ui.dp(36))));
        }
        targetArea.setVisibility(fixed ? VISIBLE : GONE);
        if (fixed) {
            float zoom = fixedScale(width);
            geometry.containTarget(SplitViewport.sourceWidth(bookWidth), height / zoom);
            float[] target = LensGeometry.targetArea(geometry.targetX(), geometry.targetY(), width, height, zoom, ui.dp(48));
            LayoutParams targetParams = (LayoutParams)targetArea.getLayoutParams();
            int targetWidth = Math.max(1, Math.round(target[2])), targetHeight = Math.max(1, Math.round(target[3]));
            if (targetParams.width != targetWidth || targetParams.height != targetHeight) {
                targetParams.width = targetWidth; targetParams.height = targetHeight; targetArea.setLayoutParams(targetParams);
            }
            targetArea.setX(target[0]); targetArea.setY(target[1]); targetArea.setSample(target[4], target[5]);
        }
        marker.setX(geometry.targetX() - ui.dp(9)); marker.setY(geometry.targetY() - ui.dp(9));
        boolean offset = Math.abs(geometry.targetX() - (area[0] + width / 2f)) > ui.dp(1) ||
                Math.abs(geometry.targetY() - (area[1] + height / 2f)) > ui.dp(1);
        marker.setVisibility(!fixed && offset ? VISIBLE : INVISIBLE);
        String description = fixed ? "固定放大区，拖动书页虚线框或放大画面定位。" :
                "浮动放大镜，可拖动到想看的位置，松手后保留。";
        if (!TextUtils.equals(lens.getContentDescription(), description)) lens.setContentDescription(description);
    }

    /** Sliders provide precise, keyboard- and screen-reader-accessible sizing. */
    private void showSizeDialog() {
        if (closed || getWidth() <= 0 || getHeight() <= 0 || (sizeDialog != null && sizeDialog.isShowing())) return;
        float oldWidth = preferredWidth, oldHeight = preferredHeight;
        boolean oldFollowPageWidth = followPageWidth; int oldMode = positionMode;
        float[] bounds = available(), area = lensArea();
        int maxWidth = Math.max(1, Math.min(Math.round(LensSizePreferences.MAX_DP), Math.round(bounds[0] / density())));
        int maxHeight = Math.max(1, Math.min(Math.round(LensSizePreferences.MAX_DP), Math.round(bounds[1] / density())));
        int fixedMaxHeight = Math.max(1, Math.min(maxHeight, (int)(maxFixedHeight() / density())));
        int minWidth = Math.min(Math.round(LensSizePreferences.MIN_DP), maxWidth), minHeight = Math.min(Math.round(LensSizePreferences.MIN_DP), fixedMaxHeight);
        LinearLayout content = new LinearLayout(getContext()); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(8));
        ScrollView scroll = new ScrollView(getContext()); scroll.setVerticalScrollBarEnabled(false); scroll.addView(content);
        TextView hint = ui.text("固定分区将书页半屏宽的内容铺满屏幕，约放大 2 倍；拖动虚线框定位，调整高度可改变显示范围。", 14, false); content.addView(hint);
        ui.section(content, "显示方式");
        ReaderUi.Choices modes = ui.choices(new String[] {"悬浮", "顶部固定", "底部固定"}, positionMode); content.addView(modes);
        LinearLayout widthOptions = new LinearLayout(getContext()); widthOptions.setOrientation(LinearLayout.VERTICAL); content.addView(widthOptions);
        widthOptions.setVisibility(positionMode == LensGeometry.FLOATING ? VISIBLE : GONE);
        CheckBox pageWidth = new CheckBox(getContext()); pageWidth.setText("宽度跟随单页区域"); pageWidth.setTextSize(15); pageWidth.setTextColor(ui.ink);
        pageWidth.setButtonTintList(android.content.res.ColorStateList.valueOf(ui.primary)); pageWidth.setMinHeight(ui.dp(48)); pageWidth.setChecked(followPageWidth); widthOptions.addView(pageWidth);
        widthOptions.addView(ui.text("双页为屏幕可用宽度的一半，单页为全宽。", 13, false));
        float floatingWidth = followPageWidth ? SplitViewport.pageWidth(bookWidth, snapshot.single) : preferredWidth;
        SeekBar widthBar = sizeSlider(widthOptions, "宽度", minWidth, maxWidth, Math.round(floatingWidth / density()), true);
        widthBar.setEnabled(!followPageWidth);
        SeekBar heightBar = sizeSlider(content, "高度", minHeight, positionMode == LensGeometry.FLOATING ? maxHeight : fixedMaxHeight, Math.round(area[3] / density()), false);
        modes.setOnCheckedChangeListener((group, id) -> {
            positionMode = modes.selected();
            widthOptions.setVisibility(positionMode == LensGeometry.FLOATING ? VISIBLE : GONE);
            heightBar.setMax((positionMode == LensGeometry.FLOATING ? maxHeight : fixedMaxHeight) - minHeight);
            layoutLens(); lens.invalidate();
        });
        pageWidth.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) preferredWidth = boundedSize(SplitViewport.pageWidth(bookWidth, snapshot.single), available()[0]);
            followPageWidth = checked; widthBar.setEnabled(!checked);
            if (!checked) widthBar.setProgress(Math.max(0, Math.min(widthBar.getMax(), Math.round(preferredWidth / density()) - minWidth)));
            layoutLens(); lens.invalidate();
        });
        final boolean[] applied = {false};
        AlertDialog dialog = new AlertDialog.Builder(getContext()).setTitle("放大镜设置").setView(scroll)
                .setNegativeButton("取消", null).setNeutralButton("重置", null).setPositiveButton("应用", null).create();
        sizeDialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (!applied[0] && !closed) {
                preferredWidth = oldWidth; preferredHeight = oldHeight; followPageWidth = oldFollowPageWidth; positionMode = oldMode;
                layoutLens(); lens.invalidate();
            }
            if (sizeDialog == dialog) sizeDialog = null;
        });
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 440);
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                pageWidth.setChecked(true);
                widthBar.setProgress(Math.max(0, Math.min(widthBar.getMax(), Math.round(SplitViewport.pageWidth(bookWidth, snapshot.single) / density()) - minWidth)));
                heightBar.setProgress(Math.max(0, Math.min(heightBar.getMax(), Math.round(LensSizePreferences.DEFAULT_HEIGHT_DP) - minHeight)));
                preferredWidth = ui.dp(LensSizePreferences.DEFAULT_WIDTH_DP); preferredHeight = ui.dp(LensSizePreferences.DEFAULT_HEIGHT_DP);
                layoutLens(); lens.invalidate();
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> { applied[0] = true; saveSize(); dialog.dismiss(); commitSplit(); });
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

    /** Dashed corners identify exactly the part of the page shown in the fixed window. */
    private final class AimArea extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path corners = new Path();
        private final LensGesture gesture;
        private final int moveLeft = R.id.lens_target_left, moveRight = R.id.lens_target_right;
        private final int moveUp = R.id.lens_target_up, moveDown = R.id.lens_target_down;
        private float sampleWidth, sampleHeight;
        AimArea(Context context) {
            super(context); setFocusable(true); setClickable(true);
            setContentDescription("放大区域，拖动虚线四角内的书页可移动位置。");
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setPathEffect(new DashPathEffect(new float[] {ui.dp(5), ui.dp(3)}, 0));
            gesture = new LensGesture(this, new LensGesture.Target() {
                @Override public void drag(float dx, float dy) { aim(geometry.targetX() + dx, geometry.targetY() + dy); }
                @Override public void click() { performClick(); }
            });
            setAccessibilityDelegate(new AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(moveLeft, "向左移动放大区域"));
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(moveRight, "向右移动放大区域"));
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(moveUp, "向上移动放大区域"));
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(moveDown, "向下移动放大区域"));
                }
                @Override public boolean performAccessibilityAction(View host, int action, Bundle arguments) {
                    float dx = action == moveLeft ? -ui.dp(24) : action == moveRight ? ui.dp(24) : 0;
                    float dy = action == moveUp ? -ui.dp(24) : action == moveDown ? ui.dp(24) : 0;
                    if (dx != 0 || dy != 0) { aim(geometry.targetX() + dx, geometry.targetY() + dy); return true; }
                    return super.performAccessibilityAction(host, action, arguments);
                }
            });
        }
        void setSample(float width, float height) {
            if (sampleWidth != width || sampleHeight != height) { sampleWidth = width; sampleHeight = height; invalidate(); }
        }
        @Override public boolean onTouchEvent(MotionEvent event) { return positionMode != LensGeometry.FLOATING && gesture.touch(event); }
        @Override public boolean performClick() { super.performClick(); return true; }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (sampleWidth <= 0 || sampleHeight <= 0) return;
            float left = (getWidth() - sampleWidth) / 2, top = (getHeight() - sampleHeight) / 2;
            float right = left + sampleWidth, bottom = top + sampleHeight;
            float arm = Math.min(ui.dp(15), Math.min(sampleWidth, sampleHeight) / 3);
            corners.reset();
            corners.moveTo(left + arm, top); corners.lineTo(left, top); corners.lineTo(left, top + arm);
            corners.moveTo(right - arm, top); corners.lineTo(right, top); corners.lineTo(right, top + arm);
            corners.moveTo(left, bottom - arm); corners.lineTo(left, bottom); corners.lineTo(left + arm, bottom);
            corners.moveTo(right, bottom - arm); corners.lineTo(right, bottom); corners.lineTo(right - arm, bottom);
            paint.setColor(ui.surface); paint.setStrokeWidth(ui.dp(4)); canvas.drawPath(corners, paint);
            paint.setColor(ui.primary); paint.setStrokeWidth(ui.dp(2)); canvas.drawPath(corners, paint);
        }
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
            setContentDescription("浮动放大镜，可拖动到想看的位置；松手后保留。");
            gesture = new LensGesture(this, new LensGesture.Target() {
                @Override public void drag(float dx, float dy) { aim(geometry.targetX() + dx, geometry.targetY() + dy); }
                @Override public void click() { performClick(); }
            });
        }
        void dispose() { disposed = true; }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (positionMode == LensGeometry.FLOATING && event.getActionMasked() == MotionEvent.ACTION_DOWN &&
                    !LensGeometry.contains(event.getX(), event.getY(), getWidth(), getHeight(), ui.dp(14))) return false;
            return gesture.touch(event);
        }
        @Override public boolean performClick() { super.performClick(); return true; }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (disposed || getWidth() == 0 || getHeight() == 0) return;
            float x = getWidth() / 2f, y = getHeight() / 2f;
            boolean fixed = positionMode != LensGeometry.FLOATING;
            float inset = Math.min(ui.dp(2), Math.min(x, y) / 2f);
            outline.set(inset, inset, getWidth() - inset, getHeight() - inset);
            float radius = Math.min(ui.dp(14), Math.min(outline.width(), outline.height()) / 2f);
            canvas.save();
            if (fixed) canvas.clipRect(0, 0, getWidth(), getHeight());
            else { clip.reset(); clip.addRoundRect(outline, radius, radius, Path.Direction.CW); canvas.clipPath(clip); }
            canvas.drawColor(ui.ground);
            float scale = fixed ? fixedScale(getWidth()) : FLOATING_ZOOM;
            canvas.save(); canvas.translate(x, y); canvas.scale(scale, scale);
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
            if (!fixed) {
                paint.setShader(null); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(ui.dp(2)); paint.setColor(ui.primary); canvas.drawRoundRect(outline, radius, radius, paint);
                paint.setAlpha(150); float shortGap = ui.dp(5), arm = ui.dp(10);
                canvas.drawLine(x - arm, y, x - shortGap, y, paint); canvas.drawLine(x + shortGap, y, x + arm, y, paint);
                canvas.drawLine(x, y - arm, x, y - shortGap, paint); canvas.drawLine(x, y + shortGap, x, y + arm, paint);
                paint.setAlpha(255); paint.setStyle(Paint.Style.FILL);
            }
        }
        private void drawPage(Canvas canvas, int page, RectF destination) {
            Bitmap image = pages.page(page);
            paint.setShader(null); paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); paint.setAlpha(page < 0 && image == null ? 85 : 255);
            if (image == null) canvas.drawRect(destination, paint); else canvas.drawBitmap(image, null, destination, paint);
            paint.setAlpha(255);
        }
    }
}
