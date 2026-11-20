// SPDX-License-Identifier: GPL-3.0-or-later
package com.eschao.android.widget.pageflip;

import io.github.tachyonagnes.foldreader.CurlFrameSpec;
import io.github.tachyonagnes.foldreader.SpreadState;
import java.lang.reflect.Field;
import java.nio.FloatBuffer;

/** Runs the actual vendored mesh builder; test doubles only replace Android/GL platform calls.
 * This validates geometry and buffer bounds, not shader output, EGL lifecycle or device performance.
 */
public final class CurlGeometryTests {
    private static int poses;
    public static void main(String[] args) throws Exception {
        projectionTests();
        singlePageTests();
        for (int[] size : new int[][] {{300, 1000}, {900, 2400}, {1800, 1200}, {2400, 300}, {80, 240}, {8, 4}}) {
            PageFlip curl = new PageFlip(null); curl.useDoublePages(); curl.onSurfaceChanged(size[0], size[1]);
            if (curl.getSecondPage() == null) throw new AssertionError("Portrait dual page missing");
            for (int direction : new int[] {-1, 1}) for (float grip : new float[] {0, .2f, .499f, .5f, .501f, .8f, 1}) {
                SpreadState state = new SpreadState(12, false); state.jumpTo(4); state.begin(direction);
                curl.selectTurnPage(direction);
                if (curl.getFirstPage().isLeftPage() != (direction < 0)) throw new AssertionError("Wrong physical leaf");
                for (int step = 0; step <= 1000; step++) {
                    state.setProgress(step / 1000f);
                    CurlFrameSpec pose = new CurlFrameSpec(state, grip, 0);
                    try {
                        boolean built = curl.buildControlledFold(pose.offsetX(size[0] / 2f), pose.offsetY(size[0] / 2f, size[1]));
                        if (built) {
                            checkVertices(curl, "mFoldBackVertexes"); checkVertices(curl, "mFoldFrontVertexes");
                            checkShadow(curl, "mFoldEdgesShadow"); checkShadow(curl, "mFoldBaseShadow");
                        } else if (size[0] >= 80 && step > 100 && step < 900) throw new AssertionError("Interior fold absent");
                        poses++;
                    } catch (Throwable failure) {
                        throw new AssertionError("size=" + size[0] + "x" + size[1] + " dir=" + direction + " grip=" + grip + " p=" + pose.progress, failure);
                    }
                }
            }
            // Page recreation and borrowed IDs must not delete the cache's texture names.
            curl.getFirstPage().setSharedTextures(101, 102, 103); curl.getSecondPage().setSharedTextures(104, 105, 106);
            android.opengl.GLES20.deletedNames.clear(); curl.onSurfaceChanged(size[1], size[0]);
            for (int id : android.opengl.GLES20.deletedNames) if (id >= 101 && id <= 106) throw new AssertionError("Deleted borrowed texture");
        }
        System.out.println("PASS " + poses + " actual-engine curl poses; finite mesh/UV/shadow buffers and borrowed texture lifetime");
    }
    private static void singlePageTests() throws Exception {
        for (int[] size : new int[][] {{300, 1000}, {900, 2400}, {1800, 1200}, {80, 240}}) {
            PageFlip curl = new PageFlip(null); curl.onSurfaceChanged(size[0], size[1]);
            if (curl.getSecondPage() != null) throw new AssertionError("Unexpected second leaf in single page mode");
            for (int direction : new int[] {-1, 1}) for (float grip : new float[] {0, .2f, .5f, .8f, 1}) {
                SpreadState state = new SpreadState(12, false); state.setSinglePage(true); state.jumpTo(4); state.begin(direction);
                for (int step = 1; step < 100; step++) {
                    state.setProgress(step / 100f); CurlFrameSpec pose = new CurlFrameSpec(state, grip, 0);
                    boolean built = curl.buildControlledFold(pose.offsetX(size[0]), pose.offsetY(size[0], size[1]));
                    if (built) {
                        checkVertices(curl, "mFoldBackVertexes"); checkVertices(curl, "mFoldFrontVertexes");
                        checkShadow(curl, "mFoldEdgesShadow"); checkShadow(curl, "mFoldBaseShadow");
                    } else if (step > 10 && step < 90) throw new AssertionError("Single-page interior fold absent");
                    poses++;
                }
            }
        }
    }
    private static void projectionTests() throws Exception {
        PageFlip first = new PageFlip(null); first.useDoublePages(); first.onSurfaceChanged(1800, 1200);
        first.setSurfaceProjection(1800, 1600); first.selectTurnPage(1);
        SpreadState state = new SpreadState(12, false); state.jumpTo(4); state.begin(1); state.setProgress(.7f);
        CurlFrameSpec pose = new CurlFrameSpec(state, 1f, 0);
        if (!first.buildControlledFold(pose.offsetX(900), pose.offsetY(900, 1200))) throw new AssertionError("Expected visible fold");
        Vertexes back = (Vertexes)field(first, "mFoldBackVertexes");
        float highest = 0; for (int i = 1; i < back.mVertexesSize * back.mSizeOfPerVex; i += back.mSizeOfPerVex) highest = Math.max(highest, back.mVertexesBuf.get(i));
        if (highest <= 600 || highest >= 800) throw new AssertionError("Fixture must extend beyond page into available window: " + highest);
        VertexProgram firstProgram = (VertexProgram)field(first, "mVertexProgram");
        float projectedY = firstProgram.MVPMatrix[5] * highest + firstProgram.MVPMatrix[13];
        if (projectedY <= 0 || projectedY >= 1) throw new AssertionError("Fold was clipped despite available window: " + projectedY);
        float[] original = firstProgram.MVPMatrix.clone();
        PageFlip second = new PageFlip(null); second.useDoublePages(); second.onSurfaceChanged(300, 1000); second.setSurfaceProjection(500, 1200);
        if (!java.util.Arrays.equals(original, firstProgram.MVPMatrix)) throw new AssertionError("Another engine changed this projection");
    }
    private static Object field(Object owner, String name) throws Exception { Field f = owner.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(owner); }
    private static void checkVertices(PageFlip curl, String name) throws Exception {
        Vertexes v = (Vertexes)field(curl, name);
        if (v.mVertexesSize < 0 || v.mVertexesSize > v.capacity()) throw new AssertionError(name + " vertex count");
        finite(v.mVertexesBuf, v.mVertexesSize * v.mSizeOfPerVex, name);
        finite(v.mTextureCoordsBuf, v.mVertexesSize * 2, name + " UV");
    }
    private static void checkShadow(PageFlip curl, String name) throws Exception {
        ShadowVertexes s = (ShadowVertexes)field(curl, name); finite(s.mVertexesBuffer, s.mVertexesSize * 4, name);
        if (!Float.isFinite(s.vertexZ)) throw new AssertionError("Nonfinite shadow depth");
    }
    private static void finite(FloatBuffer values, int count, String name) {
        if (values == null) return;
        if (count > values.capacity()) throw new AssertionError(name + " buffer overflow");
        for (int i = 0; i < count; i++) if (!Float.isFinite(values.get(i))) throw new AssertionError(name + " nonfinite at " + i);
    }
}
