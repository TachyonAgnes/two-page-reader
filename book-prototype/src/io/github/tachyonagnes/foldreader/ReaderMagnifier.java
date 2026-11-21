// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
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
    private final ReaderFeedback feedback;
    private final BookView book;
    private final java.util.function.DoubleSupplier contentRatio;
    private final LensGeometry geometry;
    private final LensView lens;
    private final FixedDisplay display;
    private final AimArea targetArea;
    private final View marker;
    private final FixedSplitControls splitControls;
    private final ImageButton dismiss, resize, settings;
    private PageSnapshot<Map<Integer, Bitmap>> snapshot;
    private MagnifierTarget source;
    private int turnDirection, turnLeft, turnRight;
    private int selectedSide; // -1 left, +1 right, 0 for freely positioned sampling.
    private boolean atReadingEdge;
    private boolean previousSideLayout;
    private float readingStart, readingEnd;
    private final MagnifierTiles<Bitmap> tiles;
    private int leftPaper, rightPaper;
    private int bookLeft, bookTop, bookWidth, bookHeight, safeLeft, safeTop, safeRight, safeBottom;
    private int bookCutoutTop, bookCutoutBottom;
    private boolean closed;
    private static final float ZOOM = SplitViewport.fixedZoom();
    private float freeZoom = ZOOM, activeZoom = ZOOM;
    private float preferredWidth, preferredHeight, resizeWidth, resizeHeight, resizePreferredWidth, resizePreferredHeight;
    private int positionMode;
    private int committedMode;
    private float committedHeight;
    private int heightProfile;
    private boolean followPageWidth, resizeFollowPageWidth;
    private boolean splitResizing;
    private float splitStartHeight, splitSavedHeight;
    private AlertDialog sizeDialog;

    ReaderMagnifier(Context context, SharedPreferences preferences, PageSnapshot<Map<Integer, Bitmap>> snapshot,
                    int bookLeft, int bookTop, int bookWidth, int bookHeight,
                    int safeLeft, int safeTop, int safeRight, int safeBottom, int bookCutoutTop, int bookCutoutBottom,
                    float targetX, float targetY, Runnable onClose, Runnable onSplitChanged, ReaderFeedback feedback, BookView book,
                    java.util.function.DoubleSupplier contentRatio, int rootWidth, int rootHeight, MagnifierTiles.Loader<Bitmap> loader) {
        super(context); ui = new ReaderUi(context); this.preferences = preferences; this.snapshot = snapshot; this.onSplitChanged = onSplitChanged;
        this.feedback = feedback;
        this.book = book; this.contentRatio = contentRatio;
        preferredWidth = LensSizePreferences.width(preferences) * density(); preferredHeight = LensSizePreferences.height(preferences) * density();
        followPageWidth = LensSizePreferences.pageWidth(preferences); positionMode = LensSizePreferences.mode(preferences);
        heightProfile = SplitViewport.screenProfile(rootWidth, rootHeight);
        if (positionMode != LensGeometry.FLOATING) preferredHeight = heightForProfile(heightProfile, rootWidth, rootHeight, bookCutoutTop, bookCutoutBottom);
        committedMode = positionMode; committedHeight = preferredHeight;
        tiles = new MagnifierTiles<>(loader, Bitmap::recycle, this::invalidateImage);
        this.bookLeft = bookLeft; this.bookTop = bookTop; this.bookWidth = bookWidth; this.bookHeight = bookHeight;
        this.safeLeft = safeLeft; this.safeTop = safeTop; this.safeRight = safeRight; this.safeBottom = safeBottom;
        this.bookCutoutTop = bookCutoutTop; this.bookCutoutBottom = bookCutoutBottom;
        geometry = new LensGeometry(bookLeft, bookTop, bookWidth, bookHeight); geometry.aim(targetX, targetY);
        setClipChildren(false); setClipToPadding(false); setClickable(false); setSaveEnabled(false); setSaveFromParentEnabled(false); setMotionEventSplittingEnabled(false);
        targetArea = new AimArea(context);
        addView(targetArea, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        lens = new LensView(context); addView(lens, new LayoutParams(1, 1, Gravity.TOP | Gravity.LEFT));
        display = new FixedDisplay(context); addView(display, new LayoutParams(LayoutParams.MATCH_PARENT, 1, Gravity.TOP | Gravity.LEFT));
        marker = new AimMarker(context, ui.primary); marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(marker, new LayoutParams(ui.dp(18), ui.dp(18), Gravity.TOP | Gravity.LEFT));
        settings = ui.icon("settings", "放大镜设置：显示方式和尺寸"); settings.setBackground(ui.toggleBackground(true));
        addView(settings, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT)); settings.setOnClickListener(view -> showSizeDialog());
        dismiss = ui.icon("close", "关闭放大镜"); dismiss.setBackground(ui.toggleBackground(true));
        addView(dismiss, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT)); dismiss.setOnClickListener(view -> onClose.run());
        resize = ui.icon("resize", "放大镜设置；拖动手柄调整大小，点按选择模式和尺寸"); resize.setBackground(ui.toggleBackground(true));
        addView(resize, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        resize.setOnClickListener(view -> showSizeDialog());
        splitControls = new FixedSplitControls(ui, this, preferences, onClose);
        addView(splitControls, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.TOP | Gravity.LEFT));
        updatePaper();
        LensResizeGesture.Target resizeTarget = new LensResizeGesture.Target() {
            @Override public void begin() {
                float[] area = lensArea(); resizeWidth = area[2]; resizeHeight = area[3];
                resizePreferredWidth = preferredWidth; resizePreferredHeight = preferredHeight;
                resizeFollowPageWidth = followPageWidth;
            }
            @Override public void resize(float dx, float dy) {
                float[] available = available();
                if (Math.abs(dx) >= ui.dp(2)) {
                    preferredWidth = boundedWidth(resizeWidth + 2 * dx, available[0]); followPageWidth = false;
                } else { preferredWidth = resizePreferredWidth; followPageWidth = resizeFollowPageWidth; }
                preferredHeight = Math.abs(dy) < ui.dp(2) ? resizePreferredHeight : boundedSize(resizeHeight + 2 * dy, available[1]);
                layoutLens();
            }
            @Override public void finish(boolean commit) {
                if (commit) { saveSize(); commitSplit(); }
                else { preferredWidth = resizePreferredWidth; preferredHeight = resizePreferredHeight; followPageWidth = resizeFollowPageWidth; layoutLens(); }
            }
            @Override public void click() { resize.performClick(); }
        };
        LensResizeGesture resizing = new LensResizeGesture(resize, ViewConfiguration.get(context).getScaledTouchSlop(), resizeTarget);
        resize.setOnTouchListener((view, event) -> resizing.touch(event));
    }
    void switchSplitEdge() {
        splitControls.stopReading();
        positionMode = positionMode == LensGeometry.TOP ? LensGeometry.BOTTOM : LensGeometry.TOP;
        layoutLens(); saveSize(); commitSplit();
    }
    void selectSourceSide(boolean right) {
        if (source == null || closed) return;
        if (!snapshot.single && (snapshot.left < 0 || snapshot.right < 0)) right = snapshot.right >= 0;
        float[] content = singleSpreadContent();
        float sideLeft = content == null ? bookLeft : content[0], sideWidth = content == null ? bookWidth : content[2] - content[0];
        if (source.atSide(right, sideLeft, sideWidth)) return;
        MagnifierTarget previous = source;
        turnDirection = 0; selectedSide = right ? 1 : -1; atReadingEdge = true;
        layoutLens();
        feedback.magnifierMoved(this, (float)Math.hypot(source.left - previous.left, source.top - previous.top) * activeZoom);
    }
    boolean freeTrackball() {
        int mode = LensSizePreferences.trackballMode(preferences, currentScreenProfile());
        return mode == LensSizePreferences.TRACKBALL_FREE ||
                mode == LensSizePreferences.TRACKBALL_AUTO && snapshot.single;
    }
    int currentScreenProfile() {
        View root = book.getParent() instanceof View ? (View)book.getParent() : null;
        int w = root != null ? root.getWidth() : getWidth(), h = root != null ? root.getHeight() : getHeight();
        return SplitViewport.screenProfile(w, h);
    }
    int trackballMoveSpeed() { return LensSizePreferences.trackballSpeed(preferences); }
    float trackballDeadZone() { return 2f + LensSizePreferences.trackballDeadZone(preferences) / 10f; }
    boolean canTurnFromSide(int direction) {
        if (closed || source == null || !book.canTurn(direction)) return false;
        float[] content = singleSpreadContent();
        return source.atTurnSide(direction, snapshot.single, snapshot.left, snapshot.right,
                content == null ? bookLeft : content[0], content == null ? bookWidth : content[2] - content[0]);
    }
    void turnFromTrackball(int direction) { if (!closed) book.turn(direction); }
    void trackballModeChanged() {
        splitControls.stopReading(); selectedSide = 0; atReadingEdge = false; turnDirection = 0;
        layoutLens();
    }
    void trackballSizeChanged() { splitControls.resizeGrip(); }
    void positionTrackball() { splitControls.startGripPlacement(); }
    private void zoomFixed(float factor, float focusX, float focusY) {
        if (!freeTrackball() || source == null || !Float.isFinite(factor) || factor <= 0) return;
        float nextZoom = SplitViewport.freeZoom(activeZoom * factor, display.getWidth(), display.getHeight(), bookWidth, bookHeight);
        if (sideLayout(getWidth(), getHeight()))
            nextZoom = Math.max(nextZoom, Math.max(display.getWidth() / Math.max(1f, bookWidth / 2f), display.getHeight() / (float)Math.max(1, bookHeight)));
        if (Math.abs(nextZoom - activeZoom) < .001f) return;
        MagnifierTarget previous = source;
        float x = source.left + focusX / activeZoom;
        float y = source.top + focusY / activeZoom;
        freeZoom = nextZoom; selectedSide = 0; atReadingEdge = false; turnDirection = 0;
        geometry.aim(x - focusX / nextZoom + display.getWidth() / (2 * nextZoom),
                y - focusY / nextZoom + display.getHeight() / (2 * nextZoom));
        layoutLens();
        feedback.magnifierMoved(this, (float)Math.hypot(source.centerX() - previous.centerX(), source.centerY() - previous.centerY()) * activeZoom);
    }
    boolean scrollSourceFree(float dx, float dy) {
        if (source == null || closed || positionMode == LensGeometry.FLOATING) return false;
        MagnifierTarget next = new MagnifierTarget(source.left + dx / activeZoom, source.top + dy / activeZoom,
                source.width, source.height);
        next = next.insideReadingArea(bookLeft, bookTop, bookWidth, bookHeight, sideLayout(getWidth(), getHeight()), true);
        if (next.left == source.left && next.top == source.top) return false;
        float distance = (float)Math.hypot(next.left - source.left, next.top - source.top) * activeZoom;
        source = next; turnDirection = 0; selectedSide = 0; atReadingEdge = false;
        geometry.aim(source.centerX(), source.centerY());
        targetArea.setTranslationX(source.left - (targetArea.getLayoutParams().width - source.width) / 2f);
        targetArea.setTranslationY(source.top - (targetArea.getLayoutParams().height - source.height) / 2f);
        display.invalidate(); feedback.magnifierMoved(this, distance); return true;
    }
    boolean scrollSource(float displayDistance) {
        if (source == null || closed || positionMode == LensGeometry.FLOATING || displayDistance == 0) return false;
        float wanted = source.top + displayDistance / activeZoom;
        // A short body can fit entirely in one sample. Keep either edge reachable in that case.
        float top = displayDistance > 0 ? Math.max(source.top, Math.min(wanted, Math.max(readingStart, readingEnd)))
                : Math.min(source.top, Math.max(wanted, Math.min(readingStart, readingEnd)));
        if (top == source.top) return false;
        float[] content = singleSpreadContent();
        float sideLeft = content == null ? bookLeft : content[0], sideWidth = content == null ? bookWidth : content[2] - content[0];
        if (source.atSide(false, sideLeft, sideWidth)) selectedSide = -1;
        else if (source.atSide(true, sideLeft, sideWidth)) selectedSide = 1;
        turnDirection = 0; atReadingEdge = false;
        float distance = Math.abs(top - source.top) * activeZoom;
        source = new MagnifierTarget(source.left, top, source.width, source.height);
        geometry.aim(source.centerX(), source.centerY());
        targetArea.setTranslationY(top - (targetArea.getLayoutParams().height - source.height) / 2f);
        display.invalidate(); feedback.magnifierMoved(this, distance); return true;
    }
    boolean resizingSplit() { return splitResizing; }
    void beginSplitResize() {
        splitSavedHeight = preferredHeight; splitStartHeight = lensArea()[3]; splitResizing = true;
    }
    void resizeSplit(float deltaY) {
        if (closed || !splitResizing) return;
        float height = boundedSize(Math.round(splitStartHeight + SplitViewport.resizeHeightDelta(positionMode, deltaY)), maxFixedHeight());
        if (height == preferredHeight) return;
        preferredHeight = height; layoutLens(); onSplitChanged.run();
    }
    void endSplitResize(boolean apply) {
        if (closed || !splitResizing) return;
        splitResizing = false;
        if (apply) { LensSizePreferences.saveProfileHeight(preferences, heightProfile, preferredHeight / density()); saveSize(); } else preferredHeight = splitSavedHeight;
        layoutLens(); commitSplit();
    }
    void aim(float x, float y) {
        if (closed) return;
        MagnifierTarget previous = source;
        turnDirection = 0; selectedSide = 0; atReadingEdge = false; geometry.aim(x, y); layoutLens();
        if (previous != null && source != null && (previous.left != source.left || previous.top != source.top))
            feedback.magnifierMoved(this, (float)Math.hypot(source.left - previous.left, source.top - previous.top) * activeZoom);
    }
    /** Apply the turn to the matching snapshot, including its own rendered body bounds. */
    void pageTurned(int direction, int leftPage, int rightPage) {
        splitControls.stopReading(); atReadingEdge = false;
        selectedSide = 0; turnDirection = freeTrackball() ? 0 : direction; turnLeft = leftPage; turnRight = rightPage;
    }
    void updateGeometry(int left, int top, int width, int height, int safeLeft, int safeTop, int safeRight, int safeBottom,
                        int bookCutoutTop, int bookCutoutBottom) {
        if (closed || width < 1 || height < 1) return;
        if (sizeDialog != null && sizeDialog.isShowing() &&
                (left != bookLeft || top != bookTop || width != bookWidth || height != bookHeight ||
                 safeLeft != this.safeLeft || safeTop != this.safeTop || safeRight != this.safeRight || safeBottom != this.safeBottom)) sizeDialog.dismiss();
        geometry.setBookFrame(left, top, width, height); bookLeft = left; bookTop = top; bookWidth = width; bookHeight = height;
        this.safeLeft = safeLeft; this.safeTop = safeTop; this.safeRight = safeRight; this.safeBottom = safeBottom;
        this.bookCutoutTop = bookCutoutTop; this.bookCutoutBottom = bookCutoutBottom;
        layoutLens();
    }
    /** Takes ownership of the replacement snapshot. */
    boolean replaceSnapshot(PageSnapshot<Map<Integer, Bitmap>> value, MagnifierTiles.Loader<Bitmap> loader) {
        if (closed) { value.close(); return false; }
        if (value.left != turnLeft || value.right != turnRight) turnDirection = 0;
        if (value.left != snapshot.left || value.right != snapshot.right) splitControls.stopReading();
        PageSnapshot<Map<Integer, Bitmap>> old = snapshot;
        tiles.use(loader);
        snapshot = value; updatePaper(); layoutLens(); old.close(); return true;
    }
    private void updatePaper() {
        // Sample the book's displayed bitmaps after filtering, once per snapshot, outside the scrolling loop.
        Bitmap left = snapshot.pages().get(snapshot.left), right = snapshot.single ? left : snapshot.pages().get(snapshot.right);
        if (left == null) left = right;
        if (right == null) right = left;
        int leftColor = paperColor(left);
        int rightColor = right == left ? leftColor : paperColor(right);
        splitControls.setPaper(leftColor, rightColor);
        int blank = snapshot.pages().containsKey(-1) ? snapshot.pages().get(-1).getPixel(0, 0) : 0x55ffffff;
        leftPaper = snapshot.left < 0 ? blank : leftColor;
        rightPaper = snapshot.right < 0 ? blank : rightColor;
    }
    private int paperColor(Bitmap bitmap) {
        return bitmap == null ? ui.surface : PdfSectionPainter.sampleBackground(bitmap, new Rect(0, 0, bitmap.getWidth(), bitmap.getHeight()));
    }
    @Override public void close() { if (!closed) { closed = true; splitControls.stopReading(); if (sizeDialog != null) sizeDialog.dismiss(); tiles.close(); snapshot.close(); } }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        // A view restored directly into fixed mode must measure its display and marker on the first pass.
        if (!closed) configureChildren(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
        super.onMeasure(widthSpec, heightSpec);
    }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (oldw > 0 && (w != oldw || h != oldh)) splitControls.stopReading();
        int profile = SplitViewport.screenProfile(w, h);
        if (oldw > 0 && profile != heightProfile) {
            heightProfile = profile;
            if (positionMode != LensGeometry.FLOATING) {
                preferredHeight = heightForProfile(profile, w, h, bookCutoutTop, bookCutoutBottom);
                committedHeight = preferredHeight;
            }
        }
        if ((w != oldw || h != oldh) && oldw > 0 && oldh > 0 && sizeDialog != null && sizeDialog.isShowing()) sizeDialog.dismiss();
        if (!closed && onSplitChanged != null) post(() -> { if (!closed) onSplitChanged.run(); });
    }
    @Override public boolean onTouchEvent(MotionEvent event) { return false; }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (!closed && positionMode != LensGeometry.FLOATING && event.getActionMasked() == MotionEvent.ACTION_DOWN &&
                display.getVisibility() == VISIBLE && LensGeometry.reserveTopSystemGesture(event.getX(), event.getY(),
                display.getX(), display.getY(), display.getWidth(), display.getHeight(), safeTop, density())) return false;
        return super.dispatchTouchEvent(event);
    }

    private float density() { return getResources().getDisplayMetrics().density; }
    private float heightForProfile(int profile, int width, int height, int top, int bottom) {
        if (LensSizePreferences.hasProfileHeight(preferences, profile)) return LensSizePreferences.profileHeight(preferences, profile) * density();
        float fallback = LensSizePreferences.DEFAULT_HEIGHT_DP * density();
        if (SplitViewport.sideBySide(width, height, snapshot.single, positionMode)) return fallback;
        return SplitViewport.initialPanelHeight(width, height, top, bottom, ui.dp(FixedSplitControls.DIVIDER_DP),
                snapshot.single, (float)contentRatio.getAsDouble(), ui.dp(160), fallback);
    }
    private float[] available() { return LensGeometry.available(getWidth(), getHeight(), safeLeft, safeTop, safeRight, safeBottom, ui.dp(8)); }
    private float maxFixedHeight() {
        return maxFixedHeight(getWidth(), getHeight());
    }
    private float maxFixedHeight(int width, int height) {
        int divider = ui.dp(FixedSplitControls.DIVIDER_DP);
        return SplitViewport.maxFilledPanelHeight(height, safeTop, safeBottom, divider, ui.dp(160), ZOOM);
    }
    boolean canShowFixed(int width, int height, int mode) {
        return mode == LensGeometry.FLOATING || SplitViewport.sideBySide(width, height, snapshot.single, mode) ||
                maxFixedHeight(width, height) >= ui.dp(48);
    }
    boolean currentFixedFits(int width, int height) { return canShowFixed(width, height, committedMode); }
    void contentRatioChanged() {
        if (closed) return;
        layoutLens(); if (onSplitChanged != null) onSplitChanged.run();
    }
    int[] bookMargins(int rootWidth, int rootHeight, int baseTop, int baseBottom) {
        if (closed || rootHeight <= 0 || committedMode == LensGeometry.FLOATING) return new int[] {baseTop, baseBottom};
        int divider = ui.dp(FixedSplitControls.DIVIDER_DP);
        float height = Math.min(splitResizing ? preferredHeight : committedHeight, maxFixedHeight(rootWidth, rootHeight));
        return SplitViewport.bookMargins(rootHeight, baseTop, baseBottom, committedMode, height, divider);
    }
    boolean usesScreenWidth() { return !closed && committedMode != LensGeometry.FLOATING; }
    boolean sideLayout(int width, int height) {
        return !closed && positionMode != LensGeometry.FLOATING && SplitViewport.sideBySide(width, height, snapshot.single, committedMode);
    }
    private void commitSplit() {
        committedMode = positionMode; committedHeight = preferredHeight;
        if (!closed && onSplitChanged != null) onSplitChanged.run();
    }
    private float[] lensArea() {
        return lensArea(getWidth(), getHeight());
    }
    private float[] lensArea(int rootWidth, int rootHeight) {
        float width = LensGeometry.floatingWidth(bookWidth, followPageWidth, preferredWidth);
        if (sideLayout(rootWidth, rootHeight)) {
            int left = safeLeft;
            int right = Math.max(left + 1, bookLeft - ui.dp(FixedSplitControls.DIVIDER_DP));
            return new float[] {left, 0, right - left, rootHeight};
        }
        return positionMode == LensGeometry.FLOATING ?
                geometry.layout(rootWidth, rootHeight, safeLeft, safeTop, safeRight, safeBottom, width, preferredHeight, ui.dp(8)) :
                SplitViewport.filledPanel(rootWidth, rootHeight, safeTop, safeBottom,
                        Math.min(preferredHeight, maxFixedHeight(rootWidth, rootHeight)), ui.dp(FixedSplitControls.DIVIDER_DP), ui.dp(160), positionMode);
    }
    private float boundedSize(float value, float maximum) {
        maximum = Math.min(maximum, ui.dp(LensSizePreferences.MAX_DP));
        return Math.max(Math.min(ui.dp(LensSizePreferences.MIN_DP), maximum), Math.min(maximum, value));
    }
    private float boundedWidth(float value, float maximum) {
        maximum = Math.min(maximum, ui.dp(LensSizePreferences.MAX_WIDTH_DP));
        return Math.max(Math.min(ui.dp(LensSizePreferences.MIN_DP), maximum), Math.min(value, maximum));
    }
    private void saveSize() { LensSizePreferences.save(preferences, preferredWidth / density(), preferredHeight / density(), followPageWidth, positionMode); }

    private void layoutLens() {
        if (getWidth() <= 0 || getHeight() <= 0 || closed) return;
        if (configureChildren(getWidth(), getHeight())) requestLayout();
        invalidateImage();
    }
    private void invalidateImage() {
        if (positionMode == LensGeometry.FLOATING) lens.invalidate(); else display.invalidate();
    }
    private float[] singleSpreadContent() {
        if (positionMode == LensGeometry.FLOATING || !snapshot.single || freeTrackball()) return null;
        float[] leaf = PageLayout.leaf(bookWidth, bookHeight, true, snapshot.ratio);
        return MagnifierTarget.singleContentBounds(bookLeft, bookTop, bookWidth, bookHeight, leaf[0], leaf[1], snapshot.leftBody);
    }
    private static boolean sizeChild(View child, int width, int height) {
        LayoutParams params = (LayoutParams)child.getLayoutParams();
        if (params.width == width && params.height == height) return false;
        params.width = width; params.height = height;
        child.setLayoutParams(params);
        return true;
    }
    private boolean configureChildren(int rootWidth, int rootHeight) {
        if (rootWidth <= 0 || rootHeight <= 0) return false;
        float[] area = lensArea(rootWidth, rootHeight);
        int width = Math.max(1, Math.round(area[2])), height = Math.max(1, Math.round(area[3]));
        boolean fixed = positionMode != LensGeometry.FLOATING;
        boolean side = sideLayout(rootWidth, rootHeight);
        float[] leaf = PageLayout.leaf(bookWidth, bookHeight, snapshot.single, snapshot.ratio);
        float[] singleContent = fixed && snapshot.single && !freeTrackball() ?
                MagnifierTarget.singleContentBounds(bookLeft, bookTop, bookWidth, bookHeight, leaf[0], leaf[1], snapshot.leftBody) : null;
        if (side && !previousSideLayout && !freeTrackball()) {
            turnLeft = snapshot.left; turnRight = snapshot.right; turnDirection = 1;
            selectedSide = 0; atReadingEdge = false;
        }
        previousSideLayout = side;
        activeZoom = singleContent != null ? SplitViewport.singlePageZoom(width, singleContent[2] - singleContent[0]) :
                side ? Math.max(freeTrackball() ? freeZoom : ZOOM,
                Math.max(width / Math.max(1f, bookWidth / 2f), height / (float)Math.max(1, bookHeight))) :
                fixed && freeTrackball() ? SplitViewport.freeZoom(freeZoom, width, height, bookWidth, bookHeight) :
                fixed ? SplitViewport.minimumZoom(height, bookHeight, ZOOM) : ZOOM;
        float sourceWidth = width / activeZoom, sourceHeight = height / activeZoom;
        boolean anchored = !freeTrackball() && turnDirection != 0 && (turnLeft >= 0 || turnRight >= 0) && snapshot.left == turnLeft && snapshot.right == turnRight;
        if (anchored && singleContent != null) {
            source = MagnifierTarget.singleSide(singleContent, turnDirection < 0, turnDirection > 0,
                    sourceWidth, sourceHeight, bookTop, bookHeight);
        } else if (anchored) {
            float anchorWidth = fixed ? SplitViewport.pageWidth(bookWidth, snapshot.single) : leaf[0];
            boolean left = MagnifierTarget.usesLeft(turnDirection, snapshot.single, turnLeft, turnRight);
            source = MagnifierTarget.afterTurn(turnDirection, snapshot.single, turnLeft, turnRight,
                    bookLeft, bookTop, bookWidth, bookHeight, anchorWidth, leaf[1], sourceWidth, sourceHeight,
                    left ? snapshot.leftBody : snapshot.rightBody);
        } else if (singleContent != null) {
            boolean right = selectedSide != 0 ? selectedSide > 0 : geometry.targetX() > (singleContent[0] + singleContent[2]) / 2f;
            float x = right ? singleContent[2] - sourceWidth / 2f : singleContent[0] + sourceWidth / 2f;
            source = MagnifierTarget.atCenter(x, geometry.targetY(), sourceWidth, sourceHeight).inside(bookLeft, bookTop, bookWidth, bookHeight);
        } else {
            float x = geometry.targetX();
            if (fixed && selectedSide != 0) {
                boolean right = selectedSide > 0;
                if (!snapshot.single && (snapshot.left < 0 || snapshot.right < 0)) right = snapshot.right >= 0;
                x = bookLeft + (right ? bookWidth - sourceWidth / 2f : sourceWidth / 2f);
            }
            source = MagnifierTarget.atCenter(x, geometry.targetY(), sourceWidth, sourceHeight);
            if (fixed) source = source.insideReadingArea(bookLeft, bookTop, bookWidth, bookHeight, side, freeTrackball());
        }
        if (fixed) {
            boolean right = !snapshot.single && snapshot.right >= 0 && (snapshot.left < 0 || source.centerX() >= bookLeft + bookWidth / 2f);
            PageBody body = right ? snapshot.rightBody : snapshot.leftBody;
            readingStart = singleContent != null ? MagnifierTarget.singleSide(singleContent, false, true, sourceWidth, sourceHeight, bookTop, bookHeight).top :
                    MagnifierTarget.bodyEdge(true, bookTop, bookHeight, leaf[1], sourceHeight, body);
            readingEnd = singleContent != null ? MagnifierTarget.singleSide(singleContent, true, false, sourceWidth, sourceHeight, bookTop, bookHeight).top :
                    MagnifierTarget.bodyEdge(false, bookTop, bookHeight, leaf[1], sourceHeight, body);
            if (atReadingEdge) source = new MagnifierTarget(source.left, selectedSide > 0 ? readingStart : readingEnd, sourceWidth, sourceHeight);
        }
        geometry.aim(source.centerX(), source.centerY());
        if (!fixed && anchored) area = lensArea(rootWidth, rootHeight);
        lens.setVisibility(fixed ? GONE : VISIBLE);
        display.setVisibility(fixed ? VISIBLE : GONE);
        View output = fixed ? display : lens;
        boolean resized = sizeChild(output, fixed && !side ? LayoutParams.MATCH_PARENT : width, height);
        output.setTranslationX(area[0]); output.setTranslationY(area[1]);
        float maxX = Math.max(safeLeft, rootWidth - safeRight - ui.dp(48));
        float maxY = Math.max(safeTop, rootHeight - safeBottom - ui.dp(48));
        splitControls.setVisibility(fixed ? VISIBLE : GONE);
        settings.setVisibility(fixed ? GONE : VISIBLE); dismiss.setVisibility(fixed ? GONE : VISIBLE);
        resize.setVisibility(fixed ? GONE : VISIBLE);
        if (fixed) {
            int divider = ui.dp(FixedSplitControls.DIVIDER_DP);
            if (side) splitControls.setSideDivider(bookLeft - divider, safeLeft, safeTop, safeRight, safeBottom);
            else {
                float edge = SplitViewport.dividerTop(area, positionMode, divider);
                splitControls.setDivider(edge, positionMode == LensGeometry.TOP, safeLeft, safeTop, safeRight, safeBottom);
            }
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
            int hitWidth = Math.max(ui.dp(48), (int)Math.ceil(source.width)), hitHeight = Math.max(ui.dp(48), (int)Math.ceil(source.height));
            resized |= sizeChild(targetArea, hitWidth, hitHeight);
            targetArea.setTranslationX(source.left - (hitWidth - source.width) / 2f);
            targetArea.setTranslationY(source.top - (hitHeight - source.height) / 2f);
            targetArea.setSample(source.width, source.height);
        }
        marker.setX(geometry.targetX() - ui.dp(9)); marker.setY(geometry.targetY() - ui.dp(9));
        boolean offset = Math.abs(geometry.targetX() - (area[0] + width / 2f)) > ui.dp(1) ||
                Math.abs(geometry.targetY() - (area[1] + height / 2f)) > ui.dp(1);
        marker.setVisibility(!fixed && offset ? VISIBLE : INVISIBLE);
        return resized;
    }

    /** Sliders provide precise, keyboard- and screen-reader-accessible sizing. */
    private void showSizeDialog() {
        if (closed || getWidth() <= 0 || getHeight() <= 0 || (sizeDialog != null && sizeDialog.isShowing())) return;
        float oldWidth = preferredWidth, oldHeight = preferredHeight;
        boolean oldFollowPageWidth = followPageWidth; int oldMode = positionMode;
        float[] bounds = available(), area = lensArea();
        int maxWidth = Math.max(1, Math.min(Math.round(LensSizePreferences.MAX_WIDTH_DP), Math.round(bounds[0] / density())));
        int maxHeight = Math.max(1, Math.min(Math.round(LensSizePreferences.MAX_DP), Math.round(bounds[1] / density())));
        int fixedMaxHeight = Math.max(1, Math.min(maxHeight, (int)(maxFixedHeight() / density())));
        int minWidth = Math.min(Math.round(LensSizePreferences.MIN_DP), maxWidth), minHeight = Math.min(Math.round(LensSizePreferences.MIN_DP), fixedMaxHeight);
        LinearLayout content = new LinearLayout(getContext()); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(8));
        ScrollView scroll = new ScrollView(getContext()); scroll.setVerticalScrollBarEnabled(false); scroll.addView(content);
        TextView hint = ui.text("按住手柄轻推可持续移动。双页模式下向左或右拨动并松手切换书页，双击手柄后可拖到顺手的位置。", 14, false); content.addView(hint);
        ui.section(content, "显示方式");
        ReaderUi.Choices modes = ui.choices(new String[] {"悬浮", "顶部固定", "底部固定"}, positionMode); content.addView(modes);
        LinearLayout widthOptions = new LinearLayout(getContext()); widthOptions.setOrientation(LinearLayout.VERTICAL); content.addView(widthOptions);
        widthOptions.setVisibility(positionMode == LensGeometry.FLOATING ? VISIBLE : GONE);
        CheckBox pageWidth = new CheckBox(getContext()); pageWidth.setText("宽度跟随屏幕"); pageWidth.setTextSize(15); pageWidth.setTextColor(ui.ink);
        pageWidth.setButtonTintList(android.content.res.ColorStateList.valueOf(ui.primary)); pageWidth.setMinHeight(ui.dp(48)); pageWidth.setChecked(followPageWidth); widthOptions.addView(pageWidth);
        widthOptions.addView(ui.text("悬浮放大镜可使用屏幕的可用宽度。", 13, false));
        float floatingWidth = followPageWidth ? bookWidth : preferredWidth;
        SeekBar widthBar = sizeSlider(widthOptions, "宽度", minWidth, maxWidth, Math.round(floatingWidth / density()), true);
        widthBar.setEnabled(!followPageWidth);
        SeekBar heightBar = sizeSlider(content, "高度", minHeight, positionMode == LensGeometry.FLOATING ? maxHeight : fixedMaxHeight, Math.round(area[3] / density()), false);
        final boolean[] changingMode = {false};
        modes.setOnCheckedChangeListener((group, id) -> {
            if (changingMode[0]) return;
            int requested = modes.selected();
            if (!canShowFixed(getWidth(), getHeight(), requested)) {
                changingMode[0] = true; modes.select(positionMode); changingMode[0] = false;
                android.widget.Toast.makeText(getContext(), "空间不足以保持书页宽度，请先裁边或使用悬浮放大镜", android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            boolean openingFixed = positionMode == LensGeometry.FLOATING && requested != LensGeometry.FLOATING;
            positionMode = requested;
            widthOptions.setVisibility(positionMode == LensGeometry.FLOATING ? VISIBLE : GONE);
            heightBar.setMax((positionMode == LensGeometry.FLOATING ? maxHeight : fixedMaxHeight) - minHeight);
            if (openingFixed) {
                preferredHeight = heightForProfile(heightProfile, getWidth(), getHeight(), bookCutoutTop, bookCutoutBottom);
                heightBar.setProgress(Math.max(0, Math.min(heightBar.getMax(), Math.round(preferredHeight / density()) - minHeight)));
            }
            layoutLens();
        });
        pageWidth.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) preferredWidth = boundedWidth(bookWidth, available()[0]);
            followPageWidth = checked; widthBar.setEnabled(!checked);
            if (!checked) widthBar.setProgress(Math.max(0, Math.min(widthBar.getMax(), Math.round(preferredWidth / density()) - minWidth)));
            layoutLens();
        });
        final boolean[] applied = {false};
        AlertDialog dialog = new AlertDialog.Builder(getContext()).setTitle("放大镜设置").setView(scroll)
                .setNegativeButton("取消", null).setNeutralButton("重置", null).setPositiveButton("应用", null).create();
        sizeDialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (!applied[0] && !closed) {
                preferredWidth = oldWidth; preferredHeight = oldHeight; followPageWidth = oldFollowPageWidth; positionMode = oldMode;
                layoutLens();
            }
            if (sizeDialog == dialog) sizeDialog = null;
        });
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 440);
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                pageWidth.setChecked(true);
                widthBar.setProgress(Math.max(0, Math.min(widthBar.getMax(), Math.round(bookWidth / density()) - minWidth)));
                heightBar.setProgress(Math.max(0, Math.min(heightBar.getMax(), Math.round(LensSizePreferences.DEFAULT_HEIGHT_DP) - minHeight)));
                preferredWidth = ui.dp(LensSizePreferences.DEFAULT_WIDTH_DP); preferredHeight = ui.dp(LensSizePreferences.DEFAULT_HEIGHT_DP);
                layoutLens();
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                applied[0] = true;
                if (positionMode != LensGeometry.FLOATING && preferredHeight != oldHeight)
                    LensSizePreferences.saveProfileHeight(preferences, heightProfile, preferredHeight / density());
                saveSize(); dialog.dismiss(); commitSplit();
            });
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
                layoutLens();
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
        private final AimTouch touch;
        private final int moveLeft = R.id.lens_target_left, moveRight = R.id.lens_target_right;
        private final int moveUp = R.id.lens_target_up, moveDown = R.id.lens_target_down;
        private float sampleWidth, sampleHeight;
        AimArea(Context context) {
            super(context); setFocusable(true); setClickable(true);
            setContentDescription("放大区域，按住后拖动可移动，直接滑动可翻页。");
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setPathEffect(new DashPathEffect(new float[] {ui.dp(5), ui.dp(3)}, 0));
            gesture = dragToAim(this);
            touch = new AimTouch(ViewConfiguration.get(context).getScaledTouchSlop(), new AimTouch.Receiver() {
                @Override public void book(MotionEvent event) {
                    int[] location = new int[2]; book.getLocationOnScreen(location);
                    MotionEvent local = MotionEvent.obtain(event);
                    local.offsetLocation(event.getRawX() - event.getX() - location[0], event.getRawY() - event.getY() - location[1]);
                    book.dispatchTouchEvent(local); local.recycle();
                }
                @Override public void aim(MotionEvent event) { gesture.touch(event); }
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
        @Override public boolean onTouchEvent(MotionEvent event) { return positionMode != LensGeometry.FLOATING && touch.touch(event); }
        @Override public boolean performClick() { super.performClick(); return true; }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (sampleWidth <= 0 || sampleHeight <= 0) return;
            float inset = Math.min(ui.dp(2), Math.min(sampleWidth, sampleHeight) / 4);
            float left = (getWidth() - sampleWidth) / 2 + inset, top = (getHeight() - sampleHeight) / 2 + inset;
            float right = left + sampleWidth - 2 * inset, bottom = top + sampleHeight - 2 * inset;
            float arm = Math.min(ui.dp(15), Math.min(right - left, bottom - top) / 3);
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
    private LensGesture dragToAim(View handle) {
        return new LensGesture(handle, new LensGesture.Target() {
            @Override public void drag(float dx, float dy) {
                if (dx != 0 || dy != 0) aim(geometry.targetX() + dx, geometry.targetY() + dy);
            }
            @Override public void click() { handle.performClick(); }
        });
    }
    private void drawSource(Canvas canvas, Paint paint, int width, int height) {
        MagnifierPainter.draw(canvas, paint, ui.ground, width, height, activeZoom, source.left - bookLeft, source.top - bookTop,
                bookWidth, bookHeight, snapshot.single, snapshot.ratio, snapshot.left, snapshot.right, leftPaper, rightPaper, tiles);
    }
    /** The entire fixed band is the output surface. Its origin maps to the marked rectangle's top-left. */
    private final class FixedDisplay extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final LensGesture gesture = dragToAim(this);
        private final PanZoomGesture freeGesture;
        private final TapCandidate tap;
        FixedDisplay(Context context) {
            super(context); setFocusable(true);
            tap = new TapCandidate(ViewConfiguration.get(context).getScaledTouchSlop());
            freeGesture = new PanZoomGesture(this, context, new PanZoomGesture.Target() {
                @Override public void pan(float dx, float dy) {
                    if (dx != 0 || dy != 0) aim(geometry.targetX() + dx, geometry.targetY() + dy);
                }
                @Override public void zoom(float factor, float x, float y) { zoomFixed(factor, x, y); }
            });
            setContentDescription("固定放大区，显示书页虚线框内的内容，自由模式下可双指缩放。");
        }
        @Override protected void onDraw(Canvas canvas) {
            if (closed || source == null) return;
            canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            drawSource(canvas, paint, getWidth(), getHeight());
            canvas.restore();
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                tap.down(event.getRawX(), event.getRawY(), sideLayout(ReaderMagnifier.this.getWidth(), ReaderMagnifier.this.getHeight()));
            } else if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_CANCEL) tap.cancel();
            else if (action == MotionEvent.ACTION_MOVE) tap.move(event.getRawX(), event.getRawY());
            boolean handled = freeTrackball() ? freeGesture.touch(event) : gesture.touch(event);
            if (action == MotionEvent.ACTION_UP) {
                int[] location = new int[2]; ReaderMagnifier.this.getLocationOnScreen(location);
                if (tap.up(event.getRawX(), event.getRawY()) && SplitViewport.centerTap(tap.startX() - location[0], ReaderMagnifier.this.getWidth())) book.performClick();
            }
            return handled;
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }
    private final class LensView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path clip = new Path();
        private final RectF outline = new RectF();
        private final LensGesture gesture;
        LensView(Context context) {
            super(context); setFocusable(true);
            setContentDescription("浮动放大镜，可拖动到想看的位置；松手后保留。");
            gesture = dragToAim(this);
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN &&
                    !LensGeometry.contains(event.getX(), event.getY(), getWidth(), getHeight(), ui.dp(14))) return false;
            return gesture.touch(event);
        }
        @Override public boolean performClick() { super.performClick(); return true; }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (closed || source == null || getWidth() == 0 || getHeight() == 0) return;
            float x = getWidth() / 2f, y = getHeight() / 2f;
            float inset = Math.min(ui.dp(2), Math.min(x, y) / 2f);
            outline.set(inset, inset, getWidth() - inset, getHeight() - inset);
            float radius = Math.min(ui.dp(14), Math.min(outline.width(), outline.height()) / 2f);
            canvas.save();
            clip.reset(); clip.addRoundRect(outline, radius, radius, Path.Direction.CW); canvas.clipPath(clip);
            drawSource(canvas, paint, getWidth(), getHeight());
            canvas.restore();
            paint.setShader(null); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(ui.dp(2)); paint.setColor(ui.primary); canvas.drawRoundRect(outline, radius, radius, paint);
            paint.setAlpha(150); float shortGap = ui.dp(5), arm = ui.dp(10);
            canvas.drawLine(x - arm, y, x - shortGap, y, paint); canvas.drawLine(x + shortGap, y, x + arm, y, paint);
            canvas.drawLine(x, y - arm, x, y - shortGap, paint); canvas.drawLine(x, y + shortGap, x, y + arm, paint);
            paint.setAlpha(255); paint.setStyle(Paint.Style.FILL);
        }
    }
}
