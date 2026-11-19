// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;

/** Exercises real pointer bookkeeping using deterministic host platform substitutes. */
public final class PanZoomGestureTests {
    private static int checks;
    private static void yes(boolean value) { checks++; if (!value) throw new AssertionError("gesture check " + checks); }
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
        System.out.println("PASS " + checks + " pan, pinch and pointer-handoff checks");
    }
}
