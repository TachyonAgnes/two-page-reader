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
    public static void main(String[] args) {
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
        View glass = new View(); final float[] zoom = {2.5f}, offset = {0,0}; final int[] glassClicks = {0};
        LensGesture lens = new LensGesture(glass, 24, new LensGesture.Target() {
            public void drag(float x, float y) { offset[0] += x; offset[1] += y; }
            public void zoom(float factor) { zoom[0] = LensGesture.magnify(zoom[0], factor); }
            public void click() { glassClicks[0]++; }
        });
        lens.touch(event(0,0,new int[]{7},new float[]{100},new float[]{100},1));
        lens.touch(event(2,0,new int[]{7},new float[]{110},new float[]{105},1));
        near(offset[0],10); near(offset[1],5);
        lens.touch(event(5,1,new int[]{7,9},new float[]{110,190},new float[]{105,105},1));
        lens.touch(event(2,0,new int[]{7,9},new float[]{100,200},new float[]{105,105},1)); near(zoom[0],3.125f);
        lens.touch(event(2,0,new int[]{7,9},new float[]{120,180},new float[]{105,105},1)); near(zoom[0],1.875f);
        lens.touch(event(2,0,new int[]{7,9},new float[]{140,160},new float[]{105,105},1)); near(zoom[0],1);
        lens.touch(event(2,0,new int[]{7,9},new float[]{141,159},new float[]{105,105},1)); near(zoom[0],1);
        lens.touch(event(2,0,new int[]{7,9},new float[]{140,160},new float[]{105,105},1)); near(zoom[0],1 + 2f/24);
        lens.touch(event(2,0,new int[]{7,9},new float[]{145,155},new float[]{105,105},1)); near(zoom[0],1);
        lens.touch(event(2,0,new int[]{7,9},new float[]{140,160},new float[]{105,105},1)); near(zoom[0],1 + 10f/24);
        near(offset[0],10); near(offset[1],5); // Pinching never drags the lens.
        lens.touch(event(6,0,new int[]{7,9},new float[]{140,160},new float[]{105,105},1));
        lens.touch(event(2,0,new int[]{9},new float[]{163},new float[]{109},1)); near(offset[0],13); near(offset[1],9);
        lens.touch(event(1,0,new int[]{9},new float[]{165},new float[]{110},1)); near(offset[0],15); near(offset[1],10); yes(glassClicks[0]==1);
        near(LensGesture.magnify(2, Float.NaN),2); near(LensGesture.magnify(4, 4),5); near(LensGesture.magnify(5, .99f),4.95f);
        lens.touch(event(0,0,new int[]{11},new float[]{10},new float[]{20},1));
        lens.touch(event(5,1,new int[]{11,22},new float[]{10,50},new float[]{20,20},1));
        lens.touch(event(5,2,new int[]{11,22,33},new float[]{10,50,80},new float[]{20,20,20},1));
        lens.touch(event(6,0,new int[]{11,22,33},new float[]{10,50,80},new float[]{20,20,20},1));
        float beforeHandoff = zoom[0];
        lens.touch(event(2,0,new int[]{22,33},new float[]{50,80},new float[]{20,20},1)); near(zoom[0],beforeHandoff);
        lens.touch(event(6,1,new int[]{22,33},new float[]{50,80},new float[]{20,20},1));
        lens.touch(event(2,0,new int[]{22},new float[]{55},new float[]{22},1)); near(offset[0],20); near(offset[1],12);
        lens.touch(event(3,0,new int[]{22},new float[]{55},new float[]{22},1));
        lens.touch(event(2,0,new int[]{22},new float[]{100},new float[]{100},1)); near(offset[0],20); yes(glassClicks[0]==1);
        zoom[0] = 2.5f;
        lens.touch(event(0,0,new int[]{5},new float[]{0},new float[]{0},1));
        lens.touch(event(5,1,new int[]{5,6},new float[]{0,40},new float[]{0,0},1));
        lens.touch(event(2,0,new int[]{5,6},new float[]{0,200},new float[]{0,0},1)); near(zoom[0],5);
        lens.touch(event(2,0,new int[]{5,6},new float[]{0,210},new float[]{0,0},1)); near(zoom[0],5);
        lens.touch(event(2,0,new int[]{5,6},new float[]{0,200},new float[]{0,0},1)); near(zoom[0],5 * 200f/210);
        lens.touch(event(6,1,new int[]{5,6},new float[]{0,190},new float[]{0,0},1)); near(zoom[0],5 * 190f/210);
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
        final float[] fixedZoom = {2};
        LensGesture targetGesture = new LensGesture(targetView, 24, new LensGesture.Target() {
            public void drag(float x, float y) { fixed.aim(fixed.targetX() + x, fixed.targetY() + y); }
            public void zoom(float factor) { fixedZoom[0] = LensGesture.magnify(fixedZoom[0], factor); }
            public void click() { }
        });
        float[] anchored = fixed.fixedLayout(1000, 1600, 0, 0, 0, 0, 500, 180, 8, true);
        targetGesture.touch(event(0,0,new int[]{1},new float[]{300},new float[]{800},1));
        targetGesture.touch(event(2,0,new int[]{1},new float[]{360},new float[]{850},1));
        near(fixed.targetX(),360); near(fixed.targetY(),850);
        float[] stillAnchored = fixed.fixedLayout(1000, 1600, 0, 0, 0, 0, 500, 180, 8, true);
        near(stillAnchored[0],anchored[0]); near(stillAnchored[1],anchored[1]);
        targetGesture.touch(event(5,1,new int[]{1,2},new float[]{360,410},new float[]{850,850},1));
        targetGesture.touch(event(2,0,new int[]{1,2},new float[]{350,420},new float[]{850,850},1)); near(fixedZoom[0],2.8f);
        float[] target = LensGeometry.targetArea(fixed.targetX(), fixed.targetY(), 500, 180, fixedZoom[0], 48);
        near(target[4],500 / 2.8f); near(target[5],180 / 2.8f);
        targetGesture.touch(event(3,0,new int[]{1,2},new float[]{350,420},new float[]{850,850},1));
        System.out.println("PASS " + checks + " pan, pinch, resizing and pointer-handoff checks");
    }
}
