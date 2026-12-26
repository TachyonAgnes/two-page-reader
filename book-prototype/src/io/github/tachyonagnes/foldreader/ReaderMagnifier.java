// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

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
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.PopupMenu;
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
    private final FixedSplitControls splitControls;
    private final ImageButton dismiss;
    private final ImageButton markButton;
    private final android.widget.Button excerpts;
    private final AnnotationLayer annotations;
    private final MagnifierHandle floatingHandle, cornerHandle;
    private PageSnapshot<Map<Integer, Bitmap>> snapshot;
    private MagnifierTarget source;
    private MagnifierTarget fixedSinglePaper;
    private int turnDirection, turnLeft, turnRight;
    private int selectedSide; // -1 left, +1 right, 0 to use the current position.
    private enum ReadingEdge { NONE, START, END }
    private ReadingEdge readingEdge = ReadingEdge.NONE;
    private boolean manuallyAimed;
    private float readingStart, readingEnd;
    private final MagnifierTiles<Bitmap> tiles;
    private int leftPaper, rightPaper;
    private int bookLeft, bookTop, bookWidth, bookHeight, safeLeft, safeTop, safeRight, safeBottom;
    private int bookCutoutTop, bookCutoutBottom;
    private boolean closed;
    private static final float ZOOM = SplitViewport.fixedZoom();
    private float freeZoom = ZOOM, floatingZoom, activeZoom = ZOOM;
    private float pinchStartZoom, pinchSavedZoom;
    private int pinchSavedTurnDirection;
    private float preferredWidth, preferredHeight, savedWidth, savedHeight;
    private float sideFraction, savedSideFraction, startSideLeft, startPanelHeight;
    private int sideAutoLeft, sideMaxLeft;
    private LensGeometry.ResizeAnchor resizeAnchor;
    private int positionMode;
    private int heightProfile;
    private boolean followPageWidth, savedFollowWidth, resizeActive, sizeChanged;
    private PopupMenu modeMenu;

    ReaderMagnifier(Context context, SharedPreferences preferences, PageSnapshot<Map<Integer, Bitmap>> snapshot,
                    int bookLeft, int bookTop, int bookWidth, int bookHeight,
                    int safeLeft, int safeTop, int safeRight, int safeBottom, int bookCutoutTop, int bookCutoutBottom,
                    float targetX, float targetY, Runnable onClose, Runnable onSplitChanged, ReaderFeedback feedback, BookView book,
                    java.util.function.DoubleSupplier contentRatio, int rootWidth, int rootHeight, MagnifierTiles.Loader<Bitmap> loader,
                    AnnotationLayer annotations, Runnable toggleMarking, Runnable openExcerpts) {
        super(context); ui = new ReaderUi(context); this.preferences = preferences; this.snapshot = snapshot; this.onSplitChanged = onSplitChanged;
        this.feedback = feedback;
        this.book = book; this.contentRatio = contentRatio; this.annotations = annotations;
        preferredWidth = LensSizePreferences.width(preferences) * density(); preferredHeight = LensSizePreferences.height(preferences) * density();
        floatingZoom = LensSizePreferences.floatingZoom(preferences);
        followPageWidth = LensSizePreferences.pageWidth(preferences); positionMode = LensSizePreferences.mode(preferences);
        heightProfile = SplitViewport.screenProfile(rootWidth, rootHeight);
        if (positionMode != LensGeometry.FLOATING) preferredHeight = heightForProfile(heightProfile, rootWidth, rootHeight, bookCutoutTop, bookCutoutBottom);
        sideFraction = LensSizePreferences.sideFraction(preferences);
        tiles = new MagnifierTiles<>(loader, Bitmap::recycle, this::invalidateImage);
        this.bookLeft = bookLeft; this.bookTop = bookTop; this.bookWidth = bookWidth; this.bookHeight = bookHeight;
        this.safeLeft = safeLeft; this.safeTop = safeTop; this.safeRight = safeRight; this.safeBottom = safeBottom;
        this.bookCutoutTop = bookCutoutTop; this.bookCutoutBottom = bookCutoutBottom;
        geometry = new LensGeometry(bookLeft, bookTop, bookWidth, bookHeight);
        // Preserve the opening page if the floating glass is centered to fit the screen.
        if (!snapshot.single && !freeTrackball()) selectedSide = spreadSide(0, targetX);
        if (positionMode == LensGeometry.FLOATING) {
            float[] space = LensGeometry.available(rootWidth, rootHeight, safeLeft, safeTop, safeRight, safeBottom, ui.dp(8));
            float width = Math.min(space[0], LensGeometry.floatingWidth(bookWidth, followPageWidth, preferredWidth));
            float height = Math.min(space[1], preferredHeight);
            targetX = Math.max(safeLeft + space[2] + width / 2,
                    Math.min(targetX, rootWidth - safeRight - space[2] - width / 2));
            targetY = Math.max(safeTop + space[2] + height / 2,
                    Math.min(targetY, rootHeight - safeBottom - space[2] - height / 2));
        }
        geometry.aim(targetX, targetY);
        setClipChildren(false); setClipToPadding(false); setClickable(false); setSaveEnabled(false); setSaveFromParentEnabled(false); setMotionEventSplittingEnabled(false);
        targetArea = new AimArea(context);
        addView(targetArea, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        lens = new LensView(context); addView(lens, new LayoutParams(1, 1, Gravity.TOP | Gravity.LEFT));
        display = new FixedDisplay(context); addView(display, new LayoutParams(LayoutParams.MATCH_PARENT, 1, Gravity.TOP | Gravity.LEFT));
        floatingHandle = new MagnifierHandle(ui, this, false);
        cornerHandle = new MagnifierHandle(ui, this, true);
        dismiss = ui.lensIcon("close", Language.text("关闭放大镜"), MagnifierHandle.HEIGHT_DP, 12);
        dismiss.setOnClickListener(view -> onClose.run());
        for (View control : new View[] {floatingHandle, cornerHandle, dismiss})
            addView(control, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        excerpts = ui.lensExcerpts(openExcerpts);
        addView(excerpts, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        OnClickListener toggleMark = view -> { toggleMarking.run(); markingChanged(); };
        splitControls = new FixedSplitControls(ui, this, preferences, onClose, openExcerpts, toggleMark);
        addView(splitControls, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.TOP | Gravity.LEFT));
        markButton = ui.lensIcon("mark", Language.text("标记文字"), MagnifierHandle.HEIGHT_DP, 16);
        markButton.setOnClickListener(toggleMark);
        markingChanged();
        addView(markButton, new LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP | Gravity.LEFT));
        updatePaper();
    }
    void markingChanged() {
        boolean active = annotations.marking();
        ui.styleMark(markButton, active, MagnifierHandle.HEIGHT_DP);
        splitControls.setMarking(active);
        invalidateImage();
    }
    void showModeMenu(View anchor) {
        if (closed || modeMenu != null) return;
        splitControls.stopReading();
        modeMenu = ui.magnifierModes(anchor, positionMode, this::chooseMode);
        modeMenu.setOnDismissListener(menu -> modeMenu = null);
        modeMenu.show();
    }
    private void chooseMode(int mode) {
        if (closed || mode == positionMode) return;
        if (!canShowFixed(getWidth(), getHeight(), mode)) {
            android.widget.Toast.makeText(getContext(), Language.text("空间不足，请选择悬浮放大镜"), android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        endResize(false);
        int previous = positionMode;
        positionMode = mode;
        if (mode == LensGeometry.FLOATING) preferredHeight = LensSizePreferences.height(preferences) * density();
        else if (previous == LensGeometry.FLOATING)
            preferredHeight = heightForProfile(heightProfile, getWidth(), getHeight(), bookCutoutTop, bookCutoutBottom);
        LensSizePreferences.saveMode(preferences, mode);
        onSplitChanged.run();
    }
    /** A tap opens at the first line of the focused leaf. Pulling the lens targets the finger instead. */
    void startAtBodyTop() {
        if (!usesScreenWidth() || freeTrackball()) return;
        if (snapshot.single) selectedSide = -1;
        readingEdge = ReadingEdge.START;
        layoutLens();
    }
    void selectSourceSide(boolean right) {
        if (source == null || closed) return;
        if (!snapshot.single && (snapshot.left < 0 || snapshot.right < 0)) right = snapshot.right >= 0;
        float[] content = singleSpreadContent();
        float sideLeft = content == null ? bookLeft : content[0], sideWidth = content == null ? bookWidth : content[2] - content[0];
        if (!source.atSide(right, sideLeft, sideWidth)) {
            MagnifierTarget previous = source;
            manuallyAimed = false; turnDirection = 0; selectedSide = right ? 1 : -1;
            readingEdge = right ? ReadingEdge.START : ReadingEdge.END;
            layoutLens();
            feedback.magnifierMoved(this, (float)Math.hypot(source.left - previous.left, source.top - previous.top) * activeZoom);
        }
        rememberMagnifiedPage();
    }
    private void rememberMagnifiedPage() {
        if (source == null || snapshot.single) return;
        float center = source.centerX(), spine = bookLeft + bookWidth / 2f;
        if (center != spine) book.focusMagnifiedPage(snapshot, center < spine ? snapshot.left : snapshot.right);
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
        splitControls.stopReading(); selectedSide = 0; readingEdge = ReadingEdge.NONE; turnDirection = 0;
        layoutLens();
    }
    void trackballSizeChanged() { splitControls.resizeGrip(); }
    void positionTrackball() { splitControls.startGripPlacement(); }
    private void zoomFixed(float factor, float focusX, float focusY) {
        if (!freeTrackball() || source == null || !Float.isFinite(factor) || factor <= 0) return;
        float nextZoom = SplitViewport.freeZoom(activeZoom * factor, display.getWidth(), display.getHeight(), bookWidth, bookHeight);
        if (sideLayout(getWidth(), getHeight()))
            nextZoom = Math.max(nextZoom, Math.max(display.getWidth() / Math.max(1f, bookWidth / 2f), display.getHeight() / (float)Math.max(1, bookHeight)));
        nextZoom = fitSinglePaperZoom(nextZoom, display.getWidth(), display.getHeight());
        if (Math.abs(nextZoom - activeZoom) < .001f) return;
        MagnifierTarget previous = source;
        float x = source.left + focusX / activeZoom;
        float y = source.top + focusY / activeZoom;
        freeZoom = nextZoom; selectedSide = 0; readingEdge = ReadingEdge.NONE; turnDirection = 0;
        geometry.aim(x - focusX / nextZoom + display.getWidth() / (2 * nextZoom),
                y - focusY / nextZoom + display.getHeight() / (2 * nextZoom));
        layoutLens();
        rememberMagnifiedPage();
        feedback.magnifierMoved(this, (float)Math.hypot(source.centerX() - previous.centerX(), source.centerY() - previous.centerY()) * activeZoom);
    }
    boolean scrollSourceFree(float dx, float dy) {
        if (source == null || closed || positionMode == LensGeometry.FLOATING) return false;
        MagnifierTarget next = new MagnifierTarget(source.left + dx / activeZoom, source.top + dy / activeZoom,
                source.width, source.height);
        if (fixedSinglePaper != null) next = next.inside(fixedSinglePaper);
        else if (manuallyAimed) {
            float[] leaf = displayedLeaf();
            next = insidePages(next, leaf);
        } else next = next.inside(bookLeft, bookTop, bookWidth, bookHeight);
        if (next.left == source.left && next.top == source.top) return false;
        float distance = (float)Math.hypot(next.left - source.left, next.top - source.top) * activeZoom;
        source = next; turnDirection = 0; selectedSide = 0; readingEdge = ReadingEdge.NONE;
        geometry.aim(source.centerX(), source.centerY());
        targetArea.setTranslationX(source.left - (targetArea.getLayoutParams().width - source.width) / 2f);
        targetArea.setTranslationY(source.top - (targetArea.getLayoutParams().height - source.height) / 2f);
        rememberMagnifiedPage();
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
        turnDirection = 0; readingEdge = ReadingEdge.NONE;
        float distance = Math.abs(top - source.top) * activeZoom;
        source = new MagnifierTarget(source.left, top, source.width, source.height);
        geometry.aim(source.centerX(), source.centerY());
        targetArea.setTranslationY(top - (targetArea.getLayoutParams().height - source.height) / 2f);
        rememberMagnifiedPage();
        display.invalidate(); feedback.magnifierMoved(this, distance); return true;
    }
    boolean resizingSplit() { return resizeActive && sizeChanged && usesScreenWidth(); }
    void beginResize() {
        if (closed || getWidth() == 0) return;
        resizeActive = true; sizeChanged = false; float[] area = lensArea();
        savedWidth = preferredWidth; savedHeight = preferredHeight; savedFollowWidth = followPageWidth;
        savedSideFraction = sideFraction; startSideLeft = bookLeft; startPanelHeight = area[3];
        resizeAnchor = positionMode == LensGeometry.FLOATING ? new LensGeometry.ResizeAnchor(area) : null;
    }
    void resize(float dx, float dy, boolean corner) {
        if (!resizeActive || closed) return;
        if (resizeAnchor != null) {
            float[] space = available();
            float w = resizeAnchor.width, h = resizeAnchor.height;
            if (corner && Math.abs(dx) >= ui.dp(2)) {
                float max = Math.min(space[0], 2 * (Math.min(bookLeft + bookWidth, getWidth()) - resizeAnchor.left));
                w = boundedWidth(w + dx, max);
                preferredWidth = w; followPageWidth = w >= space[0] - .5f;
            } else { preferredWidth = savedWidth; followPageWidth = savedFollowWidth; }
            if (Math.abs(dy) >= ui.dp(2)) {
                float max = Math.min(space[1], 2 * (Math.min(bookTop + bookHeight, getHeight()) - resizeAnchor.top));
                h = boundedSize(h + dy, max);
                preferredHeight = h;
            } else preferredHeight = savedHeight;
            if (!sizeChanged && w == resizeAnchor.width && h == resizeAnchor.height) return;
            sizeChanged = true; turnDirection = 0; readingEdge = ReadingEdge.NONE;
            resizeAnchor.apply(geometry, w, h);
        } else if (sideLayout(getWidth(), getHeight())) {
            float next = SplitViewport.sideFraction(startSideLeft + dx, sideAutoLeft, sideMaxLeft);
            if (next == sideFraction) return;
            sizeChanged = true; sideFraction = next;
        } else {
            float next = boundedSize(startPanelHeight + SplitViewport.resizeHeightDelta(positionMode, dy), maxFixedHeight());
            if (next == preferredHeight || (!sizeChanged && dy == 0)) return;
            sizeChanged = true; preferredHeight = next;
        }
        if (resizeAnchor == null) onSplitChanged.run(); else layoutLens();
    }
    private void pinchFloating(float factor) {
        if (closed || positionMode != LensGeometry.FLOATING || !Float.isFinite(factor) || factor <= 0) return;
        float zoom = SplitViewport.freeZoom(pinchStartZoom * factor, lens.getWidth(), lens.getHeight(), bookWidth, bookHeight);
        if (Math.abs(zoom - activeZoom) < .001f) return;
        floatingZoom = zoom; turnDirection = 0;
        layoutLens();
    }
    void endResize(boolean commit) {
        if (!resizeActive) return;
        resizeActive = false;
        boolean floating = resizeAnchor != null;
        if (sizeChanged) {
            if (!commit) {
                preferredWidth = savedWidth; preferredHeight = savedHeight; followPageWidth = savedFollowWidth;
                sideFraction = savedSideFraction;
                if (floating) resizeAnchor.restore(geometry);
            } else if (floating) LensSizePreferences.saveFloatingSize(preferences, preferredWidth / density(), preferredHeight / density(), followPageWidth);
            else if (sideLayout(getWidth(), getHeight())) LensSizePreferences.saveSideFraction(preferences, sideFraction);
            else LensSizePreferences.saveProfileHeight(preferences, heightProfile, preferredHeight / density());
            if (floating) layoutLens(); else onSplitChanged.run();
        }
        sizeChanged = false; resizeAnchor = null;
    }
    void aim(float x, float y) {
        if (closed) return;
        MagnifierTarget previous = source;
        manuallyAimed = true; selectedSide = 0;
        positionAim(x, y);
        if (previous != null && source != null && (previous.left != source.left || previous.top != source.top)) {
            rememberMagnifiedPage();
            feedback.magnifierMoved(this, (float)Math.hypot(source.left - previous.left, source.top - previous.top) * activeZoom);
        }
    }
    void aimAtExcerpt(int page, float x, float y) {
        if (closed || page < 0 || page != snapshot.left && page != snapshot.right) return;
        splitControls.stopReading();
        boolean pairedSpread = !snapshot.single && !freeTrackball();
        selectedSide = pairedSpread ? (page == snapshot.right ? 1 : -1) : 0;
        manuallyAimed = !pairedSpread;
        positionAim(x, y);
    }
    private void positionAim(float x, float y) {
        turnDirection = 0; readingEdge = ReadingEdge.NONE; geometry.aim(x, y); layoutLens();
    }
    /** Apply the turn to the matching snapshot, including its own rendered body bounds. */
    void pageTurned(int direction, int leftPage, int rightPage) {
        splitControls.stopReading(); readingEdge = ReadingEdge.NONE;
        selectedSide = 0; turnDirection = freeTrackball() ? 0 : direction; turnLeft = leftPage; turnRight = rightPage;
        if (turnDirection != 0) manuallyAimed = false;
    }
    void updateGeometry(int left, int top, int width, int height, int safeLeft, int safeTop, int safeRight, int safeBottom,
                        int bookCutoutTop, int bookCutoutBottom) {
        if (closed || width < 1 || height < 1) return;
        geometry.setBookFrame(left, top, width, height); bookLeft = left; bookTop = top; bookWidth = width; bookHeight = height;
        this.safeLeft = safeLeft; this.safeTop = safeTop; this.safeRight = safeRight; this.safeBottom = safeBottom;
        this.bookCutoutTop = bookCutoutTop; this.bookCutoutBottom = bookCutoutBottom;
        layoutLens();
    }
    /** Takes ownership of the replacement snapshot. */
    boolean replaceSnapshot(PageSnapshot<Map<Integer, Bitmap>> value, MagnifierTiles.Loader<Bitmap> loader) {
        if (closed) { value.close(); return false; }
        if (value.left != turnLeft || value.right != turnRight) turnDirection = 0;
        boolean spreadChanged = value.left != snapshot.left || value.right != snapshot.right;
        if (spreadChanged) splitControls.stopReading();
        PageSnapshot<Map<Integer, Bitmap>> old = snapshot;
        tiles.use(loader);
        snapshot = value; updatePaper(); layoutLens(); old.close();
        if (spreadChanged && turnDirection != 0) rememberMagnifiedPage();
        return true;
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
    @Override public void close() { if (!closed) { closed = true; splitControls.stopReading(); if (modeMenu != null) modeMenu.dismiss(); tiles.close(); snapshot.close(); } }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        // A view restored directly into fixed mode must measure its display and marker on the first pass.
        if (!closed) configureChildren(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
        super.onMeasure(widthSpec, heightSpec);
    }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (oldw > 0 && (w != oldw || h != oldh)) {
            splitControls.stopReading(); endResize(false);
            if (modeMenu != null) modeMenu.dismiss();
        }
        int profile = SplitViewport.screenProfile(w, h);
        if (oldw > 0 && profile != heightProfile) {
            heightProfile = profile;
            if (positionMode != LensGeometry.FLOATING) {
                preferredHeight = heightForProfile(profile, w, h, bookCutoutTop, bookCutoutBottom);
            }
        }
        if (!closed && onSplitChanged != null) post(() -> { if (!closed) onSplitChanged.run(); });
    }
    @Override public boolean onTouchEvent(MotionEvent event) { return false; }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        View surface = positionMode == LensGeometry.FLOATING ? lens : display;
        if (!closed && event.getActionMasked() == MotionEvent.ACTION_DOWN && surface.getVisibility() == VISIBLE &&
                LensGeometry.reserveTopSystemGesture(event.getX(), event.getY(), surface.getX(), surface.getY(),
                        surface.getWidth(), surface.getHeight(), safeTop, density())) return false;
        return super.dispatchTouchEvent(event);
    }

    private float density() { return getResources().getDisplayMetrics().density; }
    private float heightForProfile(int profile, int width, int height, int top, int bottom) {
        if (LensSizePreferences.hasProfileHeight(preferences, profile)) return LensSizePreferences.profileHeight(preferences, profile) * density();
        float fallback = LensSizePreferences.DEFAULT_HEIGHT_DP * density();
        if (SplitViewport.sideBySide(width, height, snapshot.single, positionMode)) return fallback;
        return SplitViewport.initialPanelHeight(width, height, top, bottom, ui.dp(FixedSplitControls.DOCK_DP),
                snapshot.single, (float)contentRatio.getAsDouble(), ui.dp(160), fallback);
    }
    private float[] available() { return LensGeometry.available(getWidth(), getHeight(), safeLeft, safeTop, safeRight, safeBottom, ui.dp(8)); }
    private float maxFixedHeight() {
        return maxFixedHeight(getWidth(), getHeight());
    }
    private float maxFixedHeight(int width, int height) {
        int divider = ui.dp(FixedSplitControls.DOCK_DP);
        return SplitViewport.maxFilledPanelHeight(height, safeTop, safeBottom, divider, ui.dp(160), ZOOM);
    }
    boolean canShowFixed(int width, int height, int mode) {
        return mode == LensGeometry.FLOATING || SplitViewport.sideBySide(width, height, snapshot.single, mode) ||
                maxFixedHeight(width, height) >= ui.dp(48);
    }
    boolean currentFixedFits(int width, int height) { return canShowFixed(width, height, positionMode); }
    void contentRatioChanged() {
        if (closed) return;
        layoutLens(); if (onSplitChanged != null) onSplitChanged.run();
    }
    int[] bookMargins(int rootWidth, int rootHeight, int baseTop, int baseBottom) {
        if (closed || rootHeight <= 0 || positionMode == LensGeometry.FLOATING) return new int[] {baseTop, baseBottom};
        int divider = ui.dp(FixedSplitControls.DOCK_DP);
        float height = Math.min(preferredHeight, maxFixedHeight(rootWidth, rootHeight));
        return SplitViewport.bookMargins(rootHeight, baseTop, baseBottom, positionMode, height, divider);
    }
    boolean usesScreenWidth() { return !closed && positionMode != LensGeometry.FLOATING; }
    boolean sideLayout(int width, int height) {
        return !closed && SplitViewport.sideBySide(width, height, snapshot.single, positionMode);
    }
    int sideBookLeft(int automatic, int limit) {
        sideAutoLeft = automatic; sideMaxLeft = Math.max(automatic, limit);
        return automatic + Math.round(sideFraction * (sideMaxLeft - automatic));
    }
    private float[] lensArea() {
        return lensArea(getWidth(), getHeight());
    }
    private float[] lensArea(int rootWidth, int rootHeight) {
        float width = LensGeometry.floatingWidth(bookWidth, followPageWidth, preferredWidth);
        if (sideLayout(rootWidth, rootHeight)) {
            int left = safeLeft;
            int right = Math.max(left + 1, bookLeft - ui.dp(FixedSplitControls.DOCK_DP));
            return new float[] {left, 0, right - left, rootHeight};
        }
        return positionMode == LensGeometry.FLOATING ?
                geometry.layout(rootWidth, rootHeight, safeLeft, safeTop, safeRight, safeBottom, width, preferredHeight, ui.dp(8)) :
                SplitViewport.filledPanel(rootWidth, rootHeight, safeTop, safeBottom,
                        Math.min(preferredHeight, maxFixedHeight(rootWidth, rootHeight)), ui.dp(FixedSplitControls.DOCK_DP), ui.dp(160), positionMode);
    }
    private float boundedSize(float value, float maximum) {
        maximum = Math.min(maximum, ui.dp(LensSizePreferences.MAX_DP));
        return Math.max(Math.min(ui.dp(LensSizePreferences.MIN_DP), maximum), Math.min(maximum, value));
    }
    private float boundedWidth(float value, float maximum) {
        maximum = Math.min(maximum, ui.dp(LensSizePreferences.MAX_WIDTH_DP));
        return Math.max(Math.min(ui.dp(LensSizePreferences.MIN_DP), maximum), Math.min(value, maximum));
    }
    private void layoutLens() {
        if (getWidth() <= 0 || getHeight() <= 0 || closed) return;
        if (configureChildren(getWidth(), getHeight())) requestLayout();
        invalidateImage();
    }
    private void invalidateImage() {
        if (positionMode == LensGeometry.FLOATING) lens.invalidate(); else display.invalidate();
    }
    void invalidateAnnotations() { invalidateImage(); }
    private float[] singleSpreadContent() {
        if (positionMode == LensGeometry.FLOATING || !snapshot.single || freeTrackball()) return null;
        float[] leaf = displayedLeaf();
        return MagnifierTarget.singleContentBounds(bookLeft, bookTop, bookWidth, bookHeight, leaf[0], leaf[1], snapshot.leftBody);
    }
    private float[] displayedLeaf() {
        return book.displayedLeaf(bookWidth, bookHeight, snapshot.single, snapshot.ratio);
    }
    private int spreadSide(int preferred, float targetX) {
        return MagnifierTarget.spreadSide(snapshot.left, snapshot.right, preferred, targetX, bookLeft + bookWidth / 2f);
    }
    private MagnifierTarget insidePages(MagnifierTarget target, float[] leaf) {
        return target.insidePages(bookLeft, bookTop, bookWidth, bookHeight, leaf[0], leaf[1], snapshot.single,
                snapshot.left, snapshot.right, snapshot.leftBody, snapshot.rightBody);
    }
    private float fitSinglePaperZoom(float zoom, float width, float height) {
        return fixedSinglePaper == null ? zoom : fixedSinglePaper.minimumZoom(zoom, width, height);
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
        boolean free = freeTrackball();
        float[] leaf = displayedLeaf();
        fixedSinglePaper = fixed && snapshot.single ?
                MagnifierTarget.visibleSinglePaper(bookLeft, bookTop, bookWidth, bookHeight, leaf[0], leaf[1], snapshot.leftBody) : null;
        float[] singleContent = fixed && snapshot.single && !free ?
                MagnifierTarget.singleContentBounds(bookLeft, bookTop, bookWidth, bookHeight, leaf[0], leaf[1], snapshot.leftBody) : null;
        activeZoom = singleContent != null ? SplitViewport.minimumZoom(height, bookHeight, SplitViewport.singlePageZoom(width, singleContent[2] - singleContent[0])) :
                side ? Math.max(free ? freeZoom : ZOOM,
                Math.max(width / Math.max(1f, bookWidth / 2f), height / (float)Math.max(1, bookHeight))) :
                fixed && free ? SplitViewport.freeZoom(freeZoom, width, height, bookWidth, bookHeight) :
                fixed ? SplitViewport.minimumZoom(height, bookHeight, ZOOM) :
                SplitViewport.freeZoom(floatingZoom, width, height, bookWidth, bookHeight);
        activeZoom = fitSinglePaperZoom(activeZoom, width, height);
        float sourceWidth = width / activeZoom, sourceHeight = height / activeZoom;
        boolean anchored = !free && turnDirection != 0 && (turnLeft >= 0 || turnRight >= 0) && snapshot.left == turnLeft && snapshot.right == turnRight;
        if (anchored && singleContent != null) {
            source = MagnifierTarget.singleSide(singleContent, turnDirection < 0, turnDirection > 0,
                    sourceWidth, sourceHeight, bookTop, bookHeight);
        } else if (anchored) {
            float anchorWidth = fixed ? SplitViewport.pageWidth(bookWidth, snapshot.single) : leaf[0];
            boolean left = MagnifierTarget.usesLeft(turnDirection, snapshot.single, turnLeft, turnRight);
            source = MagnifierTarget.afterTurn(turnDirection, snapshot.single, turnLeft, turnRight,
                    bookLeft, bookTop, bookWidth, bookHeight, anchorWidth, leaf[1], sourceWidth, sourceHeight,
                    left ? snapshot.leftBody : snapshot.rightBody);
        } else if (fixed && manuallyAimed) {
            source = MagnifierTarget.atCenter(geometry.targetX(), geometry.targetY(), sourceWidth, sourceHeight);
            if (fixedSinglePaper == null) source = insidePages(source, leaf);
        } else if (singleContent != null) {
            boolean right = selectedSide != 0 ? selectedSide > 0 : geometry.targetX() > (singleContent[0] + singleContent[2]) / 2f;
            float x = right ? singleContent[2] - sourceWidth / 2f : singleContent[0] + sourceWidth / 2f;
            source = MagnifierTarget.atCenter(x, geometry.targetY(), sourceWidth, sourceHeight).inside(bookLeft, bookTop, bookWidth, bookHeight);
        } else {
            float x = geometry.targetX();
            int slot = fixed && !snapshot.single && !free ? spreadSide(selectedSide, x) : 0;
            if (slot != 0 && readingEdge != ReadingEdge.NONE) {
                x = bookLeft + (slot > 0 ? bookWidth - sourceWidth / 2f : sourceWidth / 2f);
            } else if (fixed && slot == 0 && selectedSide != 0) {
                boolean right = selectedSide > 0;
                if (!snapshot.single && (snapshot.left < 0 || snapshot.right < 0)) right = snapshot.right >= 0;
                x = bookLeft + (right ? bookWidth - sourceWidth / 2f : sourceWidth / 2f);
            }
            source = MagnifierTarget.atCenter(x, geometry.targetY(), sourceWidth, sourceHeight);
            if (fixed) source = source.insideReadingArea(bookLeft, bookTop, bookWidth, bookHeight, slot);
        }
        if (fixed) {
            boolean right = !snapshot.single && snapshot.right >= 0 && (snapshot.left < 0 || source.centerX() >= bookLeft + bookWidth / 2f);
            PageBody body = right ? snapshot.rightBody : snapshot.leftBody;
            readingStart = singleContent != null ? MagnifierTarget.singleSide(singleContent, false, true, sourceWidth, sourceHeight, bookTop, bookHeight).top :
                    MagnifierTarget.bodyEdge(true, bookTop, bookHeight, leaf[1], sourceHeight, body);
            readingEnd = singleContent != null ? MagnifierTarget.singleSide(singleContent, true, false, sourceWidth, sourceHeight, bookTop, bookHeight).top :
                    MagnifierTarget.bodyEdge(false, bookTop, bookHeight, leaf[1], sourceHeight, body);
            if (fixedSinglePaper != null) {
                float minTop = fixedSinglePaper.top, maxTop = fixedSinglePaper.bottom() - sourceHeight;
                readingStart = Math.max(minTop, Math.min(readingStart, maxTop));
                readingEnd = Math.max(minTop, Math.min(readingEnd, maxTop));
            }
            if (!free && readingEdge != ReadingEdge.NONE) {
                float top = readingEdge == ReadingEdge.START ? readingStart : readingEnd;
                source = new MagnifierTarget(source.left, top, sourceWidth, sourceHeight);
            }
            if (fixedSinglePaper != null) source = source.inside(fixedSinglePaper);
        }
        if (!fixed) {
            if (anchored) {
                geometry.aim(source.centerX(), source.centerY());
                area = lensArea(rootWidth, rootHeight);
            }
            // Use the glass that will actually be drawn, after rounding and all safe-area constraints.
            source = MagnifierTarget.atCenter(area[0] + width / 2f, area[1] + height / 2f, sourceWidth, sourceHeight);
        }
        geometry.aim(source.centerX(), source.centerY());
        lens.setVisibility(fixed ? GONE : VISIBLE);
        if (!fixed) lens.setMagnification(activeZoom);
        display.setVisibility(fixed ? VISIBLE : GONE);
        View output = fixed ? display : lens;
        boolean resized = sizeChild(output, fixed && !side ? LayoutParams.MATCH_PARENT : width, height);
        output.setTranslationX(area[0]); output.setTranslationY(area[1]);
        float maxX = Math.max(safeLeft, rootWidth - safeRight - ui.dp(48));
        float maxY = Math.max(safeTop, rootHeight - safeBottom - ui.dp(48));
        markButton.setVisibility(fixed ? GONE : VISIBLE);
        splitControls.setVisibility(fixed ? VISIBLE : GONE);
        floatingHandle.setVisibility(fixed ? GONE : VISIBLE); dismiss.setVisibility(fixed ? GONE : VISIBLE);
        cornerHandle.setVisibility(fixed ? GONE : VISIBLE);
        excerpts.setVisibility(fixed ? GONE : VISIBLE);
        if (fixed) {
            int divider = ui.dp(FixedSplitControls.DOCK_DP);
            if (side) splitControls.setSideDivider(bookLeft - divider, safeLeft, safeTop, safeRight, safeBottom);
            else {
                float edge = SplitViewport.dividerTop(area, positionMode, divider);
                splitControls.setDivider(edge, positionMode == LensGeometry.TOP, safeLeft, safeTop, safeRight, safeBottom);
            }
        } else {
            int hit = ui.dp(48);
            float visibleLeft = Math.max(safeLeft, area[0]), visibleTop = Math.max(safeTop, area[1]);
            float visibleRight = Math.min(rootWidth - safeRight, area[0] + width);
            float visibleBottom = Math.min(rootHeight - safeBottom, area[1] + height);
            float rightX = Math.max(safeLeft, Math.min(maxX, visibleRight - ui.dp(30)));
            float cornerY = Math.max(safeTop, Math.min(maxY, visibleBottom - ui.dp(34)));
            float bottomY = Math.max(safeTop, Math.min(maxY, visibleBottom - hit / 2f));
            float middleX = Math.max(safeLeft, Math.min(maxX, (visibleLeft + visibleRight - hit) / 2f));
            if (Math.abs(middleX - rightX) < hit && Math.abs(bottomY - cornerY) < hit) {
                if (rightX - hit >= safeLeft) middleX = rightX - hit;
                else if (rightX + hit <= maxX) middleX = rightX + hit;
            }
            floatingHandle.setX(middleX); floatingHandle.setY(bottomY);
            cornerHandle.setX(rightX); cornerHandle.setY(cornerY);
            cornerHandle.setCornerAnchor(visibleRight - rightX, visibleBottom - cornerY);
            float closeY = Math.max(safeTop, Math.min(maxY, visibleTop - ui.dp(18)));
            if (Math.abs(closeY - cornerY) < hit) {
                if (cornerY - hit >= safeTop) closeY = cornerY - hit;
                else if (cornerY + hit <= maxY) closeY = cornerY + hit;
            }
            float barLeft = Math.max(safeLeft, Math.min(maxX - 2 * hit, rightX - 2 * hit));
            markButton.setX(barLeft); markButton.setY(closeY);
            excerpts.setX(barLeft + hit); excerpts.setY(closeY);
            dismiss.setX(barLeft + 2 * hit); dismiss.setY(closeY);
        }
        targetArea.setVisibility(fixed ? VISIBLE : GONE);
        if (fixed) {
            int hitWidth = Math.max(ui.dp(48), (int)Math.ceil(source.width)), hitHeight = Math.max(ui.dp(48), (int)Math.ceil(source.height));
            resized |= sizeChild(targetArea, hitWidth, hitHeight);
            targetArea.setTranslationX(source.left - (hitWidth - source.width) / 2f);
            targetArea.setTranslationY(source.top - (hitHeight - source.height) / 2f);
            targetArea.setSample(source.width, source.height);
        }
        return resized;
    }

    private final class AimArea extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path corners = new Path();
        private final AimTouch touch;
        private final int moveLeft = R.id.lens_target_left, moveRight = R.id.lens_target_right;
        private final int moveUp = R.id.lens_target_up, moveDown = R.id.lens_target_down;
        private float sampleWidth, sampleHeight;
        AimArea(Context context) {
            super(context); setFocusable(true); setClickable(true);
            setContentDescription(Language.text("放大区域，按住后拖动可移动，直接滑动可翻页。"));
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setPathEffect(new DashPathEffect(new float[] {ui.dp(5), ui.dp(3)}, 0));
            touch = markerTouch(this);
            setAccessibilityDelegate(new AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(moveLeft, Language.text("向左移动放大区域")));
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(moveRight, Language.text("向右移动放大区域")));
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(moveUp, Language.text("向上移动放大区域")));
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(moveDown, Language.text("向下移动放大区域")));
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
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (annotations.marking()) {
                if (source == null) return false;
                RectF scope = new RectF(source.left, source.top, source.left + source.width, source.top + source.height);
                boolean handled = annotations.input(event, getX() + event.getX(), getY() + event.getY(), scope, ui.dp(5));
                if (handled) invalidateImage();
                return handled;
            }
            return positionMode != LensGeometry.FLOATING && touch.touch(event);
        }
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
    private AimTouch markerTouch(View handle) {
        LensGesture gesture = dragToAim(handle);
        return new AimTouch(ViewConfiguration.get(getContext()).getScaledTouchSlop(), new AimTouch.Receiver() {
            @Override public void book(MotionEvent event) {
                int[] location = new int[2]; book.getLocationOnScreen(location);
                MotionEvent local = MotionEvent.obtain(event);
                local.offsetLocation(event.getRawX() - event.getX() - location[0], event.getRawY() - event.getY() - location[1]);
                book.dispatchTouchEvent(local); local.recycle();
            }
            @Override public void aim(MotionEvent event) { gesture.touch(event); }
        });
    }
    private LensGesture dragToAim(View handle) {
        return dragToAim(handle, null);
    }
    private LensGesture dragToAim(View handle, LensGesture.Pinch pinch) {
        return new LensGesture(handle, new LensGesture.Target() {
            @Override public void drag(float dx, float dy) {
                if (dx != 0 || dy != 0) aim(geometry.targetX() + dx, geometry.targetY() + dy);
            }
            @Override public void click() { handle.performClick(); }
        }, pinch);
    }
    private void drawSource(Canvas canvas, Paint paint, int width, int height) {
        float[] leaf = displayedLeaf();
        MagnifierPainter.draw(canvas, paint, ui.ground, width, height, activeZoom, source.left - bookLeft, source.top - bookTop,
                bookWidth, bookHeight, leaf[0], leaf[1], snapshot.single, snapshot.left, snapshot.right, leftPaper, rightPaper, tiles);
        canvas.save(); canvas.scale(activeZoom, activeZoom); canvas.translate(-source.left, -source.top);
        annotations.drawMarks(canvas); annotations.drawSelection(canvas); canvas.restore();
    }
    private boolean markTouch(View output, MotionEvent event) {
        if (source == null) return false;
        float localLeft = Math.max(0, -output.getX()), localTop = Math.max(0, -output.getY());
        float localRight = Math.min(output.getWidth(), getWidth() - output.getX());
        float localBottom = Math.min(output.getHeight(), getHeight() - output.getY());
        RectF visible = new RectF(source.left + localLeft / activeZoom, source.top + localTop / activeZoom,
                source.left + localRight / activeZoom, source.top + localBottom / activeZoom);
        boolean handled = annotations.input(event, source.left + event.getX() / activeZoom,
                source.top + event.getY() / activeZoom, visible, ui.dp(5) / activeZoom);
        invalidateImage(); return handled;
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
            setContentDescription(Language.text("固定放大区，显示书页虚线框内的内容，自由模式下可双指缩放。"));
        }
        @Override protected void onDraw(Canvas canvas) {
            if (closed || source == null) return;
            canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            drawSource(canvas, paint, getWidth(), getHeight());
            canvas.restore();
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (annotations.marking()) return markTouch(this, event);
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
        private int accessibleZoom = -1;
        LensView(Context context) {
            super(context); setFocusable(true);
            setMagnification(floatingZoom);
            gesture = dragToAim(this, new LensGesture.Pinch() {
                @Override public void start(float x, float y) {
                    pinchStartZoom = activeZoom; pinchSavedZoom = floatingZoom;
                    pinchSavedTurnDirection = turnDirection;
                }
                @Override public void change(float factor, float x, float y) { pinchFloating(factor); }
                @Override public void finish(boolean commit) {
                    if (commit) {
                        if (floatingZoom != pinchSavedZoom) LensSizePreferences.saveFloatingZoom(preferences, floatingZoom);
                    } else {
                        floatingZoom = pinchSavedZoom; turnDirection = pinchSavedTurnDirection; layoutLens();
                    }
                }
            });
        }
        void setMagnification(float zoom) {
            int value = Math.round(zoom * 10);
            if (value == accessibleZoom) return;
            accessibleZoom = value;
            setContentDescription(Language.text("浮动放大镜，当前 ") + value / 10 + "." + value % 10 +
                    Language.text(" 倍。单指移动镜片，双指调整放大倍数。"));
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN &&
                    !LensGeometry.contains(event.getX(), event.getY(), getWidth(), getHeight(), ui.dp(14))) return false;
            if (annotations.marking()) return markTouch(this, event);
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
