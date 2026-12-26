// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.graphics.drawable.InsetDrawable;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import io.github.tachyonagnes.foldreader.prototype.R;

/** An edge-mounted divider grip and an independently positioned reading trackball. */
final class FixedSplitControls extends FrameLayout {
    // The dock is paper with a hairline down its middle. Keep its visible controls off the text.
    static final int DOCK_DP = 32;
    private final ReaderUi ui;
    private final ReaderMagnifier reader;
    private final SharedPreferences preferences;
    private final MagnifierHandle divider;
    private final Grip navigator;
    private final LinearLayout toolbar;
    private final ImageButton dockMark;
    private final Button excerpts;
    private int safeLeft, safeTop, safeRight, safeBottom;
    private float seamTop, gripX, gripY;
    private boolean sideDivider;
    private boolean loadedGrip;
    private int screenProfile;
    private boolean atTop;
    private int leftPaper, rightPaper;
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path edge = new Path(), corners = new Path();

    FixedSplitControls(ReaderUi ui, ReaderMagnifier reader, SharedPreferences preferences, Runnable close, Runnable openExcerpts, OnClickListener toggleMark) {
        super(ui.context); this.ui = ui; this.reader = reader; this.preferences = preferences;
        setWillNotDraw(false); setClickable(false);
        divider = new MagnifierHandle(ui, reader, false); navigator = new Grip();
        divider.setDocked();
        dockMark = ui.lensIcon("mark", Language.text("标记文字"), DOCK_DP, 19);
        dockMark.setOnClickListener(toggleMark);
        ImageButton closeButton = ui.icon("close", Language.text("关闭放大区"));
        closeButton.setOnClickListener(view -> close.run());
        closeButton.setBackground(new InsetDrawable(ui.interactive(android.graphics.Color.TRANSPARENT, 14), ui.dp(9)));
        closeButton.setPadding(ui.dp(11), ui.dp(11), ui.dp(11), ui.dp(11));
        excerpts = ui.lensExcerpts(openExcerpts);
        excerpts.setBackground(new InsetDrawable(ui.interactive(android.graphics.Color.TRANSPARENT, 14), ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8)));
        excerpts.setTextSize(12);
        toolbar = new LinearLayout(ui.context);
        toolbar.addView(excerpts); toolbar.addView(divider); toolbar.addView(closeButton);
        configureToolbar(false);
        addView(toolbar); addView(dockMark); addView(navigator);
        navigator.setContentDescription(Language.text("阅读圆柄，按住轻推持续移动，向外拨动并松手翻页，双页模式向内拨动并松手切换书页，双击后拖动可移位"));
    }
    private void configureToolbar(boolean side) {
        sideDivider = side;
        divider.setSide(side);
        toolbar.setOrientation(side ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        int inset = ui.dp((48 - DOCK_DP) / 2f);
        android.graphics.drawable.GradientDrawable pill = ui.shape(ui.tonal, DOCK_DP / 2);
        pill.setStroke(Math.max(1, ui.dp(.6f)), ui.rule);
        toolbar.setBackground(side ? new InsetDrawable(pill, inset, 0, inset, 0) : new InsetDrawable(pill, 0, inset, 0, inset));
        toolbar.setPadding(0, 0, 0, 0);
        for (int i = 0; i < toolbar.getChildCount(); i++) {
            toolbar.getChildAt(i).setLayoutParams(side ? new LinearLayout.LayoutParams(-1, 0, 1)
                    : new LinearLayout.LayoutParams(i == 0 ? 0 : ui.dp(48), -1, i == 0 ? 1 : 0));
        }
        excerpts.setText(side ? "" : Language.text("摘录"));
        ui.setInlineIcon(excerpts, "notes", 18);
    }
    void setMarking(boolean active) { ui.styleMark(dockMark, active, DOCK_DP); }
    void setPaper(int left, int right) { leftPaper = left; rightPaper = right; invalidate(); }
    void stopReading() { navigator.trackball.stop(); }
    void resizeGrip() { navigator.trackball.stop(); requestLayout(); navigator.invalidate(); }
    void startGripPlacement() { navigator.trackball.stop(); navigator.trackball.togglePlacement(); }
    void setDivider(float y, boolean top, int left, int insetTop, int right, int bottom) {
        if (!sideDivider && seamTop == y && atTop == top && left == safeLeft && insetTop == safeTop && right == safeRight && bottom == safeBottom) return;
        if (sideDivider) configureToolbar(false);
        seamTop = y; atTop = top; safeLeft = left; safeTop = insetTop; safeRight = right; safeBottom = bottom;
        positionGrips(); invalidate();
    }
    void setSideDivider(float x, int left, int insetTop, int right, int bottom) {
        if (sideDivider && seamTop == x && left == safeLeft && insetTop == safeTop && right == safeRight && bottom == safeBottom) return;
        if (!sideDivider) configureToolbar(true);
        seamTop = x; safeLeft = left; safeTop = insetTop; safeRight = right; safeBottom = bottom;
        positionGrips(); invalidate();
    }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        int hit = Math.max(1, Math.min(ui.dp(Math.max(48, LensSizePreferences.trackballSize(preferences) + 8)), Math.min(width, height)));
        int spec = MeasureSpec.makeMeasureSpec(hit, MeasureSpec.EXACTLY);
        navigator.measure(spec, spec);
        int length = sideDivider ? height - safeTop - safeBottom : width - safeLeft - safeRight;
        int cell = Math.max(1, Math.min(ui.dp(48), length / 4));
        int square = MeasureSpec.makeMeasureSpec(cell, MeasureSpec.EXACTLY);
        dockMark.measure(square, square);
        int labelWidth = (int)Math.ceil(android.text.Layout.getDesiredWidth(excerpts.getText(), excerpts.getPaint())) + ui.dp(18);
        int target = Math.min(Math.max(ui.dp(69), labelWidth), Math.max(cell, length - 3 * cell));
        int along = MeasureSpec.makeMeasureSpec(sideDivider ? 3 * cell : 2 * cell + target, MeasureSpec.EXACTLY);
        toolbar.measure(sideDivider ? square : along, sideDivider ? along : square);
        setMeasuredDimension(width, height);
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        toolbar.layout(0, 0, toolbar.getMeasuredWidth(), toolbar.getMeasuredHeight());
        dockMark.layout(0, 0, dockMark.getMeasuredWidth(), dockMark.getMeasuredHeight());
        navigator.layout(0, 0, navigator.getMeasuredWidth(), navigator.getMeasuredHeight());
        positionGrips();
    }
    private void positionGrips() {
        if (getWidth() < 1 || navigator.getWidth() < 1) return;
        int profile = SplitViewport.screenProfile(getWidth(), getHeight());
        if (!loadedGrip || profile != screenProfile) {
            screenProfile = profile; loadedGrip = true;
            gripX = LensSizePreferences.profileGripFraction(preferences, profile, true);
            gripY = LensSizePreferences.profileGripFraction(preferences, profile, false);
        }
        if (navigator.trackball.isPlacing()) positionDivider();
        else moveGrip(safeLeft + gripX * rangeX(), safeTop + gripY * rangeY());
    }
    private int rangeX() { return Math.max(0, getWidth() - safeLeft - safeRight - navigator.getWidth()); }
    private int rangeY() { return Math.max(0, getHeight() - safeTop - safeBottom - navigator.getHeight()); }
    void moveGrip(float x, float y) {
        navigator.setTranslationX(Math.max(safeLeft, Math.min(safeLeft + rangeX(), x)));
        navigator.setTranslationY(Math.max(safeTop, Math.min(safeTop + rangeY(), y)));
        positionDivider();
    }
    private void positionDivider() {
        // Project onto the seam, so top, bottom and landscape side tools share the same hit constraints.
        int cell = dockMark.getWidth();
        if (cell <= 0) return;
        float seam = seamTop + ui.dp(DOCK_DP) / 2f;
        float across = seam - cell / 2f;
        int start = sideDivider ? safeTop : safeLeft;
        int end = sideDivider ? getHeight() - safeBottom : getWidth() - safeRight;
        int bar = sideDivider ? toolbar.getHeight() : toolbar.getWidth();
        float ball = sideDivider ? navigator.getTranslationY() : navigator.getTranslationX();
        float crossBall = sideDivider ? navigator.getTranslationX() : navigator.getTranslationY();
        int size = navigator.getWidth();
        boolean obstructed = across < crossBall + size && across + cell > crossBall;
        int center = sideDivider ? getHeight() / 2 : getWidth() / 2;
        int handle = sideDivider ? divider.getTop() : divider.getLeft();
        float left = Math.max(start, Math.min(end - bar, center - handle - cell / 2f));
        float gap = ui.dp(4);
        if (obstructed && left < ball + size && left + bar > ball) {
            left = ball - bar - gap >= start ? ball - bar - gap : Math.min(end - bar, ball + size + gap);
        }
        float mark = start + Math.min(ui.dp(8), Math.max(0, left - start - cell));
        if (mark + cell > left || (obstructed && mark < ball + size && mark + cell > ball)) {
            if (end - cell >= left + bar) mark = end - cell;
            else if (left >= start + cell) mark = start;
            else { mark = start; left = mark + cell; }
        }
        across = Math.max(sideDivider ? safeLeft : safeTop, Math.min(across,
                (sideDivider ? getWidth() - safeRight : getHeight() - safeBottom) - cell));
        dockMark.setTranslationX(sideDivider ? across : mark);
        dockMark.setTranslationY(sideDivider ? mark : across);
        toolbar.setTranslationX(sideDivider ? across : left);
        toolbar.setTranslationY(sideDivider ? left : across);
    }
    void saveGrip() {
        if (rangeX() > 0) gripX = (navigator.getTranslationX() - safeLeft) / rangeX();
        if (rangeY() > 0) gripY = (navigator.getTranslationY() - safeTop) / rangeY();
        LensSizePreferences.saveProfileGrip(preferences, screenProfile, gripX, gripY);
    }
    void restoreGrip() { positionGrips(); }
    @Override protected void onDraw(Canvas canvas) {
        int width = getWidth(), thickness = ui.dp(DOCK_DP);
        if (sideDivider) {
            edgePaint.setStyle(Paint.Style.FILL);
            edgePaint.setColor(leftPaper);
            canvas.drawRect(seamTop, 0, seamTop + thickness, getHeight(), edgePaint);
            edgePaint.setColor((ui.outline & 0x00ffffff) | 0x99000000);
            edgePaint.setStrokeWidth(Math.max(1, ui.dp(1)));
            canvas.drawLine(seamTop + thickness / 2f, 0, seamTop + thickness / 2f, getHeight(), edgePaint);
            return;
        }
        float radius = Math.min(ui.dp(12), width / 2f);
        canvas.save();
        canvas.translate(0, seamTop + (atTop ? 0 : thickness));
        if (atTop) canvas.scale(1, -1);
        edge.reset(); edge.moveTo(0, radius);
        edge.arcTo(0, 0, 2 * radius, 2 * radius, 180, 90, false);
        edge.lineTo(width - radius, 0);
        edge.arcTo(width - 2 * radius, 0, width, 2 * radius, 270, 90, false);
        corners.set(edge); corners.lineTo(width, -thickness); corners.lineTo(0, -thickness); corners.close();
        edgePaint.setStyle(Paint.Style.FILL);
        drawPaper(canvas, 0, width / 2f, thickness, leftPaper);
        drawPaper(canvas, width / 2f, width, thickness, rightPaper);
        edgePaint.setColor((ui.outline & 0x00ffffff) | 0x99000000);
        edgePaint.setStrokeWidth(Math.max(1, ui.dp(1)));
        canvas.drawLine(0, -thickness / 2f, width, -thickness / 2f, edgePaint);
        canvas.restore();
    }
    private void drawPaper(Canvas canvas, float left, float right, float thickness, int paper) {
        canvas.save();
        canvas.clipRect(left, -thickness, right, getHeight() / 2f);
        edgePaint.setColor(paper);
        canvas.drawPath(corners, edgePaint);
        canvas.restore();
    }

    private final class Grip extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ReadingTrackball trackball;
        Grip() {
            super(ui.context); setFocusable(true);
            trackball = new ReadingTrackball(this, reader, FixedSplitControls.this);
        }
        @Override protected void onDetachedFromWindow() { trackball.stop(); super.onDetachedFromWindow(); }
        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused); if (!focused) trackball.stop();
        }
        @Override public boolean onTouchEvent(MotionEvent event) { return trackball.touch(event); }
        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            float x = getWidth() / 2f, y = getHeight() / 2f;
            float radius = Math.min(ui.dp(LensSizePreferences.trackballSize(preferences) / 2f), Math.max(1, x - ui.dp(2)));
            if (isPressed() || isFocused()) {
                paint.setColor((ui.primary & 0x00ffffff) | 0x35000000);
                canvas.drawCircle(x, y, radius + ui.dp(4), paint);
            }
            paint.setColor((ui.tonal & 0xffffff) | 0xa0000000); canvas.drawCircle(x, y, radius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, ui.dp(1)));
            paint.setColor((ui.primary & 0xffffff) | 0x99000000);
            canvas.drawCircle(x, y, radius, paint);
            for (int i = 0; i < 4; i++) {
                canvas.drawLine(x, y - radius * .9f, x, y - radius * .72f, paint);
                canvas.rotate(90, x, y);
            }
            paint.setColor((ui.primary & 0xffffff) | 0x55000000);
            canvas.drawCircle(x, y, radius * .58f, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ui.primary);
            if (trackball.isPlacing()) {
                float arm = ui.dp(6); paint.setStrokeWidth(ui.dp(2));
                canvas.drawLine(x - arm, y, x + arm, y, paint); canvas.drawLine(x, y - arm, x, y + arm, paint);
            } else canvas.drawCircle(x + trackball.knobX(), y + trackball.knobY(), ui.dp(3.7f), paint);
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.reading_grip_place,
                    trackball.isPlacing() ? Language.text("固定阅读圆柄") : Language.text("移动阅读圆柄")));
            if (trackball.isPlacing()) {
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_up, Language.text("上移圆柄")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_down, Language.text("下移圆柄")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_left, Language.text("左移圆柄")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_right, Language.text("右移圆柄"))); return;
            }
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_up, Language.text("向上阅读")));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_down, Language.text("向下阅读")));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_left, reader.freeTrackball() ? Language.text("向左移动") : Language.text("跳到左页正文末尾")));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.lens_target_right, reader.freeTrackball() ? Language.text("向右移动") : Language.text("跳到右页正文开头")));
        }
        private boolean step(int action) {
            if (action == R.id.reading_grip_place) { trackball.togglePlacement(); return true; }
            if (trackball.isPlacing()) {
                int dx = action == R.id.lens_target_left ? -1 : action == R.id.lens_target_right ? 1 : 0;
                int dy = action == R.id.lens_target_up ? -1 : action == R.id.lens_target_down ? 1 : 0;
                if (dx == 0 && dy == 0) return false;
                moveGrip(getTranslationX() + dx * ui.dp(24), getTranslationY() + dy * ui.dp(24)); return true;
            }
            if (action == R.id.lens_target_left || action == R.id.lens_target_right) {
                boolean right = action == R.id.lens_target_right;
                if (reader.freeTrackball()) reader.scrollSourceFree(ui.dp(right ? 32 : -32), 0);
                else reader.selectSourceSide(right);
                return true;
            }
            if (action != R.id.lens_target_up && action != R.id.lens_target_down) return false;
            int dy = ui.dp(action == R.id.lens_target_up ? -32 : 32);
            if (reader.freeTrackball()) reader.scrollSourceFree(0, dy);
            else reader.scrollSource(dy);
            return true;
        }
        @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
            return step(action) || super.performAccessibilityAction(action, arguments);
        }
        @Override public boolean onKeyDown(int key, KeyEvent event) {
            if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER) {
                if (event.getRepeatCount() == 0) trackball.togglePlacement(); return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_UP) return step(R.id.lens_target_up);
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) return step(R.id.lens_target_down);
            if (key == KeyEvent.KEYCODE_DPAD_LEFT) return step(R.id.lens_target_left);
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT) return step(R.id.lens_target_right);
            return super.onKeyDown(key, event);
        }
    }
}
