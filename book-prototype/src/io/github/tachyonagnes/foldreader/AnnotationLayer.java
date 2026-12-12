// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Shared book/lens annotation surface. All public coordinates are reader-root coordinates. */
final class AnnotationLayer extends View {
    static final class Region {
        final List<RectF> touched, visible;
        final ReflowDetail reflow;
        Region(List<RectF> touched, List<RectF> visible, ReflowDetail reflow) { this.touched = touched; this.visible = visible; this.reflow = reflow; }
    }
    interface Selection { void select(Map<Integer, Region> pages); }
    private final BookView book; private final Supplier<SpreadState> state; private final Selection selection;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Map<Integer, PdfDetail> details = Collections.emptyMap();
    private Map<Integer, ReflowDetail> reflowDetails = Collections.emptyMap();
    private List<AnnotationStore.Mark> marks = Collections.emptyList();
    private boolean marking, dragging; private float startX, startY, endX, endY, tolerance;
    private RectF visible = new RectF();
    AnnotationLayer(Context context, BookView book, Supplier<SpreadState> state, Selection selection) {
        super(context); this.book = book; this.state = state; this.selection = selection;
        setWillNotDraw(false); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void setDetails(Map<Integer, PdfDetail> value) { details = value == null ? Collections.emptyMap() : value; reflowDetails = Collections.emptyMap(); invalidate(); }
    void setReflowDetails(Map<Integer, ReflowDetail> value) { reflowDetails = value; details = Collections.emptyMap(); invalidate(); }
    void setMarks(List<AnnotationStore.Mark> value) { marks = value; invalidate(); }
    void setMarking(boolean value) { marking = value; dragging = false; setClickable(value); invalidate(); }
    boolean marking() { return marking; }
    private RectF leaf(boolean right) {
        SpreadState s = state.get();
        if (s == null) return new RectF();
        float[] size = book.displayedLeaf(book.getWidth(), book.getHeight(), s.isSinglePage(), book.pageRatio());
        float middle = book.getLeft() + book.getWidth() / 2f;
        float left = s.isSinglePage() ? middle - size[0] / 2f : right ? middle : middle - size[0];
        float top = book.getTop() + (book.getHeight() - size[1]) / 2f;
        return new RectF(left, top, left + size[0], top + size[1]);
    }
    /** Locate the first visible line through the same crop and section transforms as its underline. */
    RectF excerptAnchor(AnnotationStore.Mark mark, int page) {
        SpreadState s = state.get();
        if (s == null || page < 0 || page != s.leftPage() && page != s.rightPage()) return null;
        RectF leaf = leaf(!s.isSinglePage() && page == s.rightPage());
        RectF viewport = new RectF(book.getLeft(), book.getTop(), book.getRight(), book.getBottom());
        ReflowDetail text = reflowDetails.get(page);
        PdfDetail detail = details.get(page);
        if (mark.reflow && text != null) {
            for (RectF rect : text.markRects(mark.ranges, leaf)) if (rect.intersect(viewport)) return rect;
        } else if (!mark.reflow && mark.page == page && detail != null) {
            for (RectF line : mark.lines) for (RectF rect : detail.leafRects(line, leaf))
                if (rect.intersect(viewport)) return rect;
        }
        return leaf.intersect(viewport) ? leaf : null;
    }
    private void drawPage(Canvas canvas, int page, RectF leaf) {
        PdfDetail detail = details.get(page); ReflowDetail text = reflowDetails.get(page);
        if (detail == null && text == null) return;
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Math.max(1.5f, getResources().getDisplayMetrics().density * 1.7f));
        paint.setColor(Color.rgb(191, 119, 27));
        for (AnnotationStore.Mark mark : marks) {
            if (mark.reflow && text != null) {
                for (RectF r : text.markRects(mark.ranges, leaf)) canvas.drawLine(r.left, r.bottom, r.right, r.bottom, paint);
            } else if (!mark.reflow && mark.page == page && detail != null) {
                for (RectF line : mark.lines) for (RectF r : detail.leafRects(line, leaf))
                    canvas.drawLine(r.left, r.bottom, r.right, r.bottom, paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }
    void drawMarks(Canvas canvas) {
        SpreadState s = state.get(); if (s == null || s.turning) return;
        drawPage(canvas, s.leftPage(), leaf(false));
        if (!s.isSinglePage()) drawPage(canvas, s.rightPage(), leaf(true));
    }
    void drawSelection(Canvas canvas) {
        if (!dragging) return;
        RectF r = dragRect(); paint.setStyle(Paint.Style.FILL); paint.setColor(0x33335e49); canvas.drawRect(r, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(getResources().getDisplayMetrics().density); paint.setColor(0xff335e49); canvas.drawRect(r, paint);
        paint.setStyle(Paint.Style.FILL);
    }
    @Override protected void onDraw(Canvas canvas) { super.onDraw(canvas); drawMarks(canvas); drawSelection(canvas); }
    private RectF dragRect() {
        RectF r = new RectF(Math.min(startX, endX) - tolerance, Math.min(startY, endY) - tolerance,
                Math.max(startX, endX) + tolerance, Math.max(startY, endY) + tolerance);
        if (!r.intersect(visible)) r.setEmpty(); return r;
    }
    boolean input(MotionEvent event, float x, float y, RectF scope, float slop) {
        if (!marking) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!scope.contains(x, y)) return false;
                visible = new RectF(scope); tolerance = slop; startX = endX = x; startY = endY = y; dragging = true; invalidate(); return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging) return false;
                endX = Math.max(visible.left, Math.min(visible.right, x)); endY = Math.max(visible.top, Math.min(visible.bottom, y)); invalidate(); return true;
            case MotionEvent.ACTION_UP:
                if (!dragging) return false;
                endX = Math.max(visible.left, Math.min(visible.right, x)); endY = Math.max(visible.top, Math.min(visible.bottom, y));
                RectF touch = dragRect(); dragging = false; invalidate();
                SpreadState s = state.get(); Map<Integer, Region> pages = new HashMap<>();
                if (s != null && !touch.isEmpty()) {
                    addRegion(pages, s.leftPage(), leaf(false), touch, visible);
                    if (!s.isSinglePage()) addRegion(pages, s.rightPage(), leaf(true), touch, visible);
                }
                if (!pages.isEmpty()) selection.select(pages);
                return true;
            case MotionEvent.ACTION_CANCEL: dragging = false; invalidate(); return true;
            default: return true;
        }
    }
    private void addRegion(Map<Integer, Region> result, int page, RectF leaf, RectF touch, RectF visible) {
        PdfDetail detail = details.get(page); ReflowDetail text = reflowDetails.get(page);
        if (page < 0 || detail == null && text == null) return;
        List<RectF> touched = detail != null ? detail.pageRegions(touch, leaf) : text.pageRegions(touch, leaf);
        List<RectF> scope = detail != null ? detail.pageRegions(visible, leaf) : text.pageRegions(visible, leaf);
        if (!touched.isEmpty() && !scope.isEmpty()) result.put(page, new Region(touched, scope, text));
    }
    @Override public boolean onTouchEvent(MotionEvent event) {
        return input(event, event.getX(), event.getY(), new RectF(book.getLeft(), book.getTop(), book.getRight(), book.getBottom()),
                getResources().getDisplayMetrics().density * 5f);
    }
}
