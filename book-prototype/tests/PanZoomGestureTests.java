// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;

/** Exercises real pointer bookkeeping using deterministic host platform substitutes. */
public final class PanZoomGestureTests {
    private static int checks;
    private static void yes(boolean value) { checks++; if (!value) throw new AssertionError("gesture check " + checks); }
    private static void near(float actual, float expected) { yes(Math.abs(actual - expected) < .001f); }
    private static MotionEvent event(int action, int index, int[] ids, float[] xs, float[] ys, float factor) {
        return new MotionEvent(action,index,ids,xs,ys,factor);
    }
    private static MotionEvent timed(int action, float x, float y, long time) {
        MotionEvent value = event(action, 0, new int[] {1}, new float[] {x}, new float[] {y}, 1);
        value.eventTime = time; return value;
    }
    private static void manualPaperMovement() {
        PageBody cropped = new PageBody(0, 1, .2f, .8f, .1f, .9f);
        // A centered single leaf has fitted margins. Every intermediate X inside the page is valid.
        for (int dx = -240; dx <= 240; dx += 10) {
            MagnifierTarget target = MagnifierTarget.atCenter(600 + dx, 400, 300, 100)
                    .insidePages(0, 0, 1200, 800, 1000, 700, true, 2, -1, cropped, PageBody.FULL);
            near(target.left, Math.max(300, Math.min(600, 450 + dx))); near(target.top, 350);
        }
        // Outside the spine, clamp vertically to the visible leaf. Across the spine, both leaves contribute.
        PageBody separated = new PageBody(.2f, .8f, .1f, .9f, .2f, .8f);
        for (int x = 150; x <= 820; x += 10) {
            MagnifierTarget target = MagnifierTarget.atCenter(x, 0, 200, 100)
                    .insidePages(0, 0, 1000, 800, 500, 700, false, 4, 5, cropped, separated);
            near(target.left, Math.max(100, x - 100));
            near(target.top, x <= 400 ? 120 : 50);
        }
        MagnifierTarget footer = new MagnifierTarget(610, 1000, 200, 100)
                .insidePages(0, 0, 1000, 800, 500, 700, false, 4, 5, cropped, separated);
        near(footer.bottom(), 750);
        MagnifierTarget cover = new MagnifierTarget(40, 0, 250, 100)
                .insidePages(0, 0, 1000, 800, 500, 700, false, -1, 0, PageBody.FULL, cropped);
        near(cover.left, 600); near(cover.top, 120);
        MagnifierTarget last = new MagnifierTarget(700, 900, 250, 100)
                .insidePages(0, 0, 1000, 800, 500, 700, false, 7, -1, cropped, PageBody.FULL);
        near(last.right(), 400); near(last.bottom(), 680);
        MagnifierTarget wide = new MagnifierTarget(-800, 900, 800, 100)
                .insidePages(0, 0, 1200, 800, 1000, 700, true, 2, -1, cropped, PageBody.FULL);
        near(wide.left, 100); near(wide.right(), 900);
    }
    public static void main(String[] args) {
        manualPaperMovement();
        StringBuilder routes = new StringBuilder();
        AimTouch targetTouch = new AimTouch(8, new AimTouch.Receiver() {
            public void book(MotionEvent e) { routes.append("b").append(e.getActionMasked()); }
            public void aim(MotionEvent e) { routes.append("a").append(e.getActionMasked()); }
        });
        targetTouch.touch(timed(0, 100, 100, 1000));
        targetTouch.touch(timed(2, 60, 100, 1099));
        targetTouch.touch(timed(1, 20, 100, 1180));
        yes(routes.toString().equals("b0b2b1"));
        routes.setLength(0);
        targetTouch.touch(timed(0, 100, 100, 2000));
        targetTouch.touch(timed(2, 100, 100, 2099));
        targetTouch.touch(timed(2, 80, 100, 2100));
        targetTouch.touch(timed(1, 70, 100, 2250));
        yes(routes.toString().equals("b0b2b3a0a2a1"));
        routes.setLength(0);
        targetTouch.touch(timed(0, 100, 100, 3000));
        targetTouch.touch(timed(2, 70, 100, 3099));
        targetTouch.touch(timed(2, 50, 100, 3300));
        targetTouch.touch(timed(1, 30, 100, 3400));
        yes(routes.toString().equals("b0b2b2b1"));
        // Release position and dead zone determine direction, without a time or velocity input.
        yes(TrackballMotion.horizontalDirection(40, 25, 3) == 1);
        yes(TrackballMotion.horizontalDirection(-40, 25, 3) == -1);
        yes(TrackballMotion.horizontalDirection(40, -25, 3) == 1);
        yes(TrackballMotion.horizontalDirection(20, 16, 3) == 1);
        yes(TrackballMotion.horizontalDirection(20, 17, 3) == 0);
        yes(TrackballMotion.horizontalDirection(0, 0, 3) == 0);
        yes(TrackballMotion.horizontalDirection(3, 0, 3) == 0);
        yes(TrackballMotion.horizontalDirection(3.01f, 0, 3) == 1);
        yes(TrackballMotion.horizontalDirection(-3.01f, 0, 3) == -1);
        yes(TrackballMotion.horizontalDirection(2.01f, 0, 2) == 1);
        yes(TrackballMotion.horizontalDirection(3, 4, 5) == 0);
        yes(TrackballMotion.horizontalDirection(0, 30, 3) == 0);
        yes(TrackballMotion.horizontalDirection(Float.NaN, 0, 3) == 0);
        yes(TrackballMotion.smoothSpeed(8, 50) > 0 && TrackballMotion.smoothSpeed(-8, 50) < 0);
        yes(TrackballMotion.smoothSpeed(20, 50) > TrackballMotion.smoothSpeed(8, 50));
        near(TrackballMotion.smoothSpeed(8, 0), TrackballMotion.smoothSpeed(8, 50) / 3);
        near(TrackballMotion.smoothSpeed(8, 100), TrackballMotion.smoothSpeed(8, 50) * (5f / 3));
        // A radial dead zone suppresses small diagonal drift and exits continuously.
        near(TrackballMotion.deadZoneScale(2, 2, 3), 0);
        near(TrackballMotion.deadZoneScale(3, 0, 3), 0);
        yes(TrackballMotion.deadZoneScale(3.01f, 0, 3) > 0);
        yes(TrackballMotion.smoothSpeed(.01f, 50) > 0 && TrackballMotion.smoothSpeed(.01f, 50) < 0.1f);
        near(TrackballMotion.smoothSpeed(0, 50), 0);
        yes(TrackballMotion.smoothSpeed(5, 50) > TrackballMotion.smoothSpeed(1, 50));
        near(TrackballMotion.smoothSpeed(-5, 50), -TrackballMotion.smoothSpeed(5, 50));
        near(TrackballMotion.deadZoneScale(6, 8, 5), .5f);
        yes(TrackballMotion.horizontalDirection(4, 0, 5) == 0);
        yes(TrackballMotion.horizontalDirection(6, 0, 5) == 1);
        yes(TrackballMotion.horizontalDirection(-6, 0, 5) == -1);
        MagnifierTarget leftLeaf = new MagnifierTarget(0, 300, 500, 100);
        yes(leftLeaf.atSide(false, 0, 1000) && !leftLeaf.atSide(true, 0, 1000));
        MagnifierTarget rightLeaf = new MagnifierTarget(500, 200, 500, 100);
        for (float y : new float[] {0, 350, 850}) {
            MagnifierTarget leftPage = new MagnifierTarget(0, y, 500, 100);
            MagnifierTarget rightPage = new MagnifierTarget(500, y, 500, 100);
            yes(leftPage.atTurnSide(-1, false, 0, 1, 0, 1000));
            yes(!leftPage.atTurnSide(1, false, 0, 1, 0, 1000));
            yes(rightPage.atTurnSide(1, false, 0, 1, 0, 1000));
            yes(!rightPage.atTurnSide(-1, false, 0, 1, 0, 1000));
        }
        yes(new MagnifierTarget(100, 300, 200, 100).atTurnSide(-1, false, 0, 1, 0, 1000));
        yes(new MagnifierTarget(700, 300, 200, 100).atTurnSide(1, false, 0, 1, 0, 1000));
        yes(!new MagnifierTarget(0, 300, 500, 100).atTurnSide(-1, false, -1, 0, 0, 1000));
        yes(!new MagnifierTarget(500, 300, 500, 100).atTurnSide(1, false, 0, -1, 0, 1000));
        yes(new MagnifierTarget(0, 300, 500, 100).atTurnSide(-1, true, 0, -1, 0, 1000));
        yes(new MagnifierTarget(500, 300, 500, 100).atTurnSide(1, true, 0, -1, 0, 1000));
        yes(new MagnifierTarget(0, 300, 1000, 100).atTurnSide(-1, true, 0, -1, 0, 1000));
        yes(new MagnifierTarget(0, 300, 1000, 100).atTurnSide(1, true, 0, -1, 0, 1000));
        yes(rightLeaf.atSide(true, 0, 1000) && !rightLeaf.atSide(false, 0, 1000));
        near(SplitViewport.freeZoom(2, 1000, 300, 1000, 1200), 2);
        near(SplitViewport.freeZoom(.5f, 1000, 300, 1000, 1200), 1);
        near(SplitViewport.freeZoom(5, 1000, 300, 1000, 1200), 4);
        near(SplitViewport.freeZoom(Float.NaN, 1000, 300, 1000, 1200), 2);
        near(SplitViewport.freeZoom(1, 1000, 750, 1000, 500), 1.5f);
        near(LensGeometry.floatingWidth(1000, true, 300), 1000);
        near(LensGeometry.floatingWidth(1000, false, 300), 300);
        yes(LensGeometry.reserveTopSystemGesture(500, 5, 0, 0, 1000, 300, 36, 1.5f));
        yes(!LensGeometry.reserveTopSystemGesture(500, 80, 0, 0, 1000, 300, 36, 1.5f));
        yes(!LensGeometry.reserveTopSystemGesture(500, 5, 0, 1200, 1000, 300, 36, 1.5f));
        yes(LensGeometry.reserveTopSystemGesture(100, 5, 0, 0, 300, 1000, 36, 1.5f));
        yes(!LensGeometry.reserveTopSystemGesture(500, 5, 0, 0, 300, 1000, 36, 1.5f));
        yes(SplitViewport.sideBySide(2400, 1080, false, LensGeometry.TOP));
        yes(SplitViewport.screenProfile(1080, 2400) == 0);
        yes(SplitViewport.screenProfile(2400, 1080) == 1);
        yes(SplitViewport.screenProfile(1800, 2000) == 2);
        yes(SplitViewport.screenProfile(2000, 1800) == 3);
        near(SplitViewport.maxFilledPanelHeight(1200, 0, 0, 4, 160, 2), 1036);
        near(SplitViewport.initialPanelHeight(1200, 1200, 0, 0, 4, false, .75f, 160, 180), 396);
        near(SplitViewport.initialPanelHeight(720, 900, 0, 0, 4, true, .75f, 160, 180), 180);
        near(SplitViewport.minimumZoom(900, 400, 2), 2.25f);
        yes(SplitViewport.centerTap(1200, 2400));
        yes(!SplitViewport.centerTap(1800, 2400));
        yes(SplitViewport.centerTap(100 + 1100, 2400));
        yes(!SplitViewport.centerTap(20, 0));
        TapCandidate menuTap = new TapCandidate(8);
        menuTap.down(1200, 500, true); yes(menuTap.up(1203, 503));
        menuTap.down(1200, 500, true); menuTap.move(1210, 500); yes(!menuTap.up(1200, 500));
        menuTap.down(1200, 500, true); menuTap.cancel(); yes(!menuTap.up(1200, 500));
        menuTap.down(1200, 500, false); yes(!menuTap.up(1200, 500));
        MagnifierTarget across = new MagnifierTarget(420, 50, 200, 100).insideReadingArea(100, 0, 1000, 500, 0);
        near(across.left, 420); near(across.right(), 620);
        int leftSide = MagnifierTarget.spreadSide(2, 3, 0, 350, 600);
        int rightSide = MagnifierTarget.spreadSide(2, 3, 0, 850, 600);
        MagnifierTarget centeredGlass = MagnifierTarget.atCenter(600, 250, 500, 100);
        int openingSide = MagnifierTarget.spreadSide(2, 3, leftSide, centeredGlass.centerX(), 600);
        MagnifierTarget constrained = centeredGlass.insideReadingArea(100, 0, 1000, 500, openingSide);
        near(constrained.left, 100); near(constrained.right(), 600);
        openingSide = MagnifierTarget.spreadSide(2, 3, rightSide, centeredGlass.centerX(), 600);
        constrained = centeredGlass.insideReadingArea(100, 0, 1000, 500, openingSide);
        near(constrained.left, 600); near(constrained.right(), 1100);
        yes(MagnifierTarget.spreadSide(-1, 3, -1, 350, 600) == 1);
        yes(MagnifierTarget.spreadSide(2, -1, 1, 850, 600) == -1);
        across = new MagnifierTarget(1000, -30, 200, 100).insideReadingArea(100, 0, 1000, 500, 0);
        near(across.left, 900); near(across.top, 0);
        PageBody section = new PageBody(.2f, .8f, .25f, .75f, .2f, .8f);
        float[] clipped = MagnifierTarget.singleContentBounds(0, 0, 200, 90, 200, 140, section);
        near(clipped[0], 50); near(clipped[1], 3); near(clipped[2], 150); near(clipped[3], 87);
        near(MagnifierTarget.bodyEdge(true, 0, 90, 140, 10, section), 3);
        near(MagnifierTarget.bodyEdge(false, 0, 90, 140, 10, section), 77);
        yes(!SplitViewport.sideBySide(1240, 1124, false, LensGeometry.TOP));
        yes(!SplitViewport.sideBySide(2400, 1080, true, LensGeometry.TOP));
        yes(!SplitViewport.sideBySide(2400, 1080, false, LensGeometry.FLOATING));
        yes(SplitViewport.sideBookLeft(2400, 1080, 240, 4, .7f) == 888);
        yes(SplitViewport.sideBookLeft(2400, 1080, 240, 4, 1.2f) == 244);
        near(SplitViewport.pageRatio(0, false, .72f), .72f);
        near(SplitViewport.pageRatio(.6f, false, .72f), .6f);
        near(SplitViewport.pageRatio(.6f, true, .72f), .72f);
        near(SplitViewport.widthPreservingPanelLimit(1200, 1200, 0, 0, 4, false, .75f), 396);
        near(SplitViewport.widthPreservingPanelLimit(720, 1280, 0, 0, 4, true, .75f), 316);
        near(SplitViewport.widthPreservingPanelLimit(720, 900, 0, 0, 4, true, .75f), 0);
        yes(Float.isInfinite(SplitViewport.widthPreservingPanelLimit(720, 900, 0, 0, 4, true, 0)));
        float[] retained = PageLayout.retainedLeaf(1240, false, 620, .62f);
        near(retained[0], 620); near(retained[1], 1000);
        retained = PageLayout.retainedLeaf(800, false, 620, .62f);
        near(retained[0], 400); near(retained[1], 400 / .62f);
        View view = new View(); final boolean[] locked = {false}; view.parent = value -> locked[0] = value;
        final float[] pan = {0,0}, scale = {0,0,0}; final int[] scaleCount = {0};
        PanZoomGesture gesture = new PanZoomGesture(view, new Context(), new PanZoomGesture.Target() {
            public void pan(float x, float y) { pan[0]+=x; pan[1]+=y; }
            public void zoom(float factor, float x, float y) { scale[0]=factor; scale[1]=x; scale[2]=y; scaleCount[0]++; }
        });
        gesture.touch(event(0,0,new int[]{7},new float[]{10},new float[]{20},1)); yes(locked[0]);
        gesture.touch(event(2,0,new int[]{7},new float[]{15},new float[]{26},1)); yes(pan[0]==5 && pan[1]==6);
        gesture.touch(event(5,1,new int[]{7,9},new float[]{15,45},new float[]{26,46},1));
        gesture.touch(event(2,0,new int[]{7,9},new float[]{16,46},new float[]{27,47},1.5f));
        yes(scaleCount[0]==1 && scale[0]==1.5f && scale[1]==31 && scale[2]==37); yes(pan[0]==5 && pan[1]==6);
        gesture.touch(event(6,0,new int[]{7,9},new float[]{16,46},new float[]{27,47},1));
        gesture.touch(event(2,0,new int[]{9},new float[]{49},new float[]{51},1)); yes(pan[0]==8 && pan[1]==10);
        gesture.touch(event(1,0,new int[]{9},new float[]{49},new float[]{51},1));
        gesture.touch(event(2,0,new int[]{9},new float[]{100},new float[]{100},1)); yes(pan[0]==8 && pan[1]==10);
        View corner = new View(); final boolean[] visible = {false}; final float[] aim = {0,0}; final int[] finishes = {0};
        MagnifierPull pull = new MagnifierPull(corner, 8, new MagnifierPull.Target() {
            public boolean begin(float x, float y) { visible[0]=true; return true; }
            public void move(float x, float y) { aim[0]=x; aim[1]=y; }
            public void finish() { finishes[0]++; }
        });
        pull.touch(event(0,0,new int[]{1},new float[]{980},new float[]{20},1)); yes(corner.pressed && !visible[0]);
        pull.touch(event(2,0,new int[]{1},new float[]{800},new float[]{200},1)); yes(visible[0] && !corner.pressed);
        pull.touch(event(1,0,new int[]{1},new float[]{500},new float[]{400},1));
        yes(visible[0] && aim[0]==500 && aim[1]==400 && finishes[0]==1 && corner.clicks==0);
        pull.touch(event(0,0,new int[]{1},new float[]{980},new float[]{20},1));
        pull.touch(event(1,0,new int[]{1},new float[]{980},new float[]{20},1)); yes(corner.clicks==1);
        visible[0] = false;
        pull.touch(event(0,0,new int[]{1},new float[]{980},new float[]{20},1));
        pull.touch(event(1,0,new int[]{1},new float[]{410},new float[]{300},1));
        yes(visible[0] && aim[0]==410 && aim[1]==300 && finishes[0]==2 && corner.clicks==1);
        pull.touch(event(0,0,new int[]{1},new float[]{980},new float[]{20},1));
        pull.touch(event(2,0,new int[]{1},new float[]{800},new float[]{100},1));
        pull.touch(event(3,0,new int[]{1},new float[]{800},new float[]{100},1));
        yes(visible[0] && !corner.pressed && finishes[0]==3 && corner.clicks==1);
        corner.longClickable = true;
        pull.touch(event(0,0,new int[]{1},new float[]{980},new float[]{20},1)); yes(corner.pendingHold != null);
        corner.pendingHold.run();
        pull.touch(event(1,0,new int[]{1},new float[]{980},new float[]{20},1)); yes(corner.holds == 1 && corner.clicks == 1);
        pull.touch(event(0,0,new int[]{1},new float[]{980},new float[]{20},1));
        pull.touch(event(2,0,new int[]{1},new float[]{810},new float[]{160},1)); yes(corner.pendingHold == null);
        pull.touch(event(3,0,new int[]{1},new float[]{810},new float[]{160},1));
        View glass = new View(); final float[] offset = {0,0}; final int[] glassClicks = {0};
        float[] span = {0,0,0}, fingerDrag = {0,0};
        final int[] gestures = {0,0,0,0};
        LensGesture physical = new LensGesture(glass, new LensGesture.Target() {
            public void drag(float dx,float dy) { fingerDrag[0] += dx; fingerDrag[1] += dy; }
            public void click() { gestures[3]++; }
        }, new LensGesture.Pinch() {
            public void start(float x,float y) { gestures[0]++; }
            public void change(float factor,float x,float y) { span[0]=factor; span[1]=x; span[2]=y; }
            public void finish(boolean commit) { gestures[commit ? 1 : 2]++; }
        });
        physical.touch(event(0,0,new int[]{13},new float[]{50},new float[]{80},1));
        physical.touch(event(5,1,new int[]{13,42},new float[]{50,150},new float[]{80,80},1));
        physical.touch(event(2,0,new int[]{42,13},new float[]{180,30},new float[]{85,85},1));
        near(span[0],1.5f); near(span[1],105); near(span[2],85);
        physical.touch(event(2,0,new int[]{13,42},new float[]{70,120},new float[]{90,90},1));
        near(span[0],.5f); near(span[1],95);
        physical.touch(event(6,0,new int[]{13,42},new float[]{70,120},new float[]{90,90},1));
        physical.touch(event(2,0,new int[]{42},new float[]{123},new float[]{96},1));
        near(fingerDrag[0],3); near(fingerDrag[1],6);
        physical.touch(event(1,0,new int[]{42},new float[]{123},new float[]{96},1));
        yes(gestures[0]==1 && gestures[1]==1 && gestures[3]==0);
        physical.touch(event(0,0,new int[]{1},new float[]{50},new float[]{40},1));
        physical.touch(event(5,1,new int[]{1,2},new float[]{50,100},new float[]{40,40},1));
        physical.touch(event(3,0,new int[]{1,2},new float[]{30,140},new float[]{45,45},1));
        yes(gestures[2]==1 && gestures[1]==1);
        LensGesture lens = new LensGesture(glass, new LensGesture.Target() {
            public void drag(float x, float y) { offset[0] += x; offset[1] += y; }
            public void click() { glassClicks[0]++; }
        });
        lens.touch(event(0,0,new int[]{7},new float[]{100},new float[]{100},1));
        lens.touch(event(2,0,new int[]{7},new float[]{110},new float[]{105},1));
        near(offset[0],10); near(offset[1],5);
        lens.touch(event(5,1,new int[]{7,9},new float[]{110,190},new float[]{105,105},1));
        lens.touch(event(2,0,new int[]{7,9},new float[]{100,200},new float[]{105,105},1));
        lens.touch(event(2,0,new int[]{7,9},new float[]{140,160},new float[]{105,105},1));
        near(offset[0],10); near(offset[1],5); // Extra fingers do not move the lens or alter its scale.
        lens.touch(event(6,0,new int[]{7,9},new float[]{140,160},new float[]{105,105},1));
        lens.touch(event(2,0,new int[]{9},new float[]{163},new float[]{109},1)); near(offset[0],13); near(offset[1],9);
        lens.touch(event(1,0,new int[]{9},new float[]{165},new float[]{110},1)); near(offset[0],15); near(offset[1],10); yes(glassClicks[0]==1);
        lens.touch(event(0,0,new int[]{11},new float[]{10},new float[]{20},1));
        lens.touch(event(5,1,new int[]{11,22},new float[]{10,50},new float[]{20,20},1));
        lens.touch(event(5,2,new int[]{11,22,33},new float[]{10,50,80},new float[]{20,20,20},1));
        lens.touch(event(6,0,new int[]{11,22,33},new float[]{10,50,80},new float[]{20,20,20},1));
        lens.touch(event(2,0,new int[]{22,33},new float[]{50,80},new float[]{20,20},1)); near(offset[0],15);
        lens.touch(event(6,1,new int[]{22,33},new float[]{50,80},new float[]{20,20},1));
        lens.touch(event(2,0,new int[]{22},new float[]{55},new float[]{22},1)); near(offset[0],20); near(offset[1],12);
        lens.touch(event(3,0,new int[]{22},new float[]{55},new float[]{22},1));
        lens.touch(event(2,0,new int[]{22},new float[]{100},new float[]{100},1)); near(offset[0],20); yes(glassClicks[0]==1);
        View resizeView = new View(); final float[] resizeDelta = {0, 0}; final int[] resizeCalls = {0, 0, 0}; final boolean[] committed = {false};
        LensResizeGesture resize = new LensResizeGesture(resizeView, 8, new LensResizeGesture.Target() {
            public void begin() { resizeCalls[0]++; }
            public void resize(float x, float y) { resizeDelta[0] = x; resizeDelta[1] = y; resizeCalls[1]++; }
            public void finish(boolean commit) { committed[0] = commit; }
            public void click() { resizeCalls[2]++; }
        });
        resize.touch(event(0,0,new int[]{1},new float[]{100},new float[]{100},1));
        resize.touch(event(1,0,new int[]{1},new float[]{103},new float[]{101},1));
        yes(resizeCalls[0] == 1 && resizeCalls[1] == 0 && resizeCalls[2] == 1 && !committed[0]);
        resize.touch(event(0,0,new int[]{2},new float[]{100},new float[]{100},1));
        resize.touch(event(2,0,new int[]{2},new float[]{120},new float[]{100},1)); near(resizeDelta[0],20); near(resizeDelta[1],0);
        resize.touch(event(1,0,new int[]{2},new float[]{125},new float[]{115},1));
        yes(committed[0] && resizeCalls[2] == 1); near(resizeDelta[0],25); near(resizeDelta[1],15);
        resize.touch(event(0,0,new int[]{3},new float[]{100},new float[]{100},1));
        resize.touch(event(2,0,new int[]{3},new float[]{100},new float[]{80},1)); near(resizeDelta[0],0); near(resizeDelta[1],-20);
        resize.touch(event(3,0,new int[]{3},new float[]{100},new float[]{80},1)); yes(!committed[0] && resizeCalls[2] == 1);
        resize.touch(event(0,0,new int[]{4},new float[]{50},new float[]{50},1));
        resize.touch(event(5,1,new int[]{4,5},new float[]{50,90},new float[]{50,90},1));
        resize.touch(event(6,0,new int[]{4,5},new float[]{62,90},new float[]{50,90},1));
        yes(committed[0]); near(resizeDelta[0],12); near(resizeDelta[1],0);
        resize.touch(event(1,0,new int[]{5},new float[]{90},new float[]{90},1)); yes(resizeCalls[2] == 1);
        View targetView = new View(); LensGeometry fixed = new LensGeometry(0, 0, 1000, 1600); fixed.aim(300, 800);
        LensGesture targetGesture = new LensGesture(targetView, new LensGesture.Target() {
            public void drag(float x, float y) {
                MagnifierTarget sample = MagnifierTarget.atCenter(fixed.targetX() + x, fixed.targetY() + y, 500, 90).inside(0, 0, 1000, 1600);
                fixed.aim(sample.centerX(), sample.centerY());
            }
            public void click() { }
        });
        float[] anchored = SplitViewport.filledPanel(1000, 1600, 0, 0, 180, 48, 160, LensGeometry.TOP);
        targetGesture.touch(event(0,0,new int[]{1},new float[]{300},new float[]{800},1));
        targetGesture.touch(event(2,0,new int[]{1},new float[]{360},new float[]{850},1));
        near(fixed.targetX(),360); near(fixed.targetY(),850);
        float[] stillAnchored = SplitViewport.filledPanel(1000, 1600, 0, 0, 180, 48, 160, LensGeometry.TOP);
        near(stillAnchored[0],anchored[0]); near(stillAnchored[1],anchored[1]);
        targetGesture.touch(event(5,1,new int[]{1,2},new float[]{360,410},new float[]{850,850},1));
        targetGesture.touch(event(2,0,new int[]{1,2},new float[]{350,420},new float[]{850,850},1)); near(fixed.targetX(),360);
        near(SplitViewport.sourceWidth(1000),500); near(180 / SplitViewport.fixedZoom(),90);
        targetGesture.touch(event(3,0,new int[]{1,2},new float[]{350,420},new float[]{850,850},1));
        targetGesture.touch(event(0,0,new int[]{1},new float[]{360},new float[]{850},1));
        targetGesture.touch(event(2,0,new int[]{1},new float[]{-2000},new float[]{-2000},1));
        near(fixed.targetX(),250); near(fixed.targetY(),45);
        targetGesture.touch(event(2,0,new int[]{1},new float[]{5000},new float[]{5000},1));
        near(fixed.targetX(),750); near(fixed.targetY(),1555);
        targetGesture.touch(event(1,0,new int[]{1},new float[]{5000},new float[]{5000},1));
        System.out.println("PASS " + checks + " pan, fixed-magnifier, resizing and pointer-handoff checks");
    }
}
