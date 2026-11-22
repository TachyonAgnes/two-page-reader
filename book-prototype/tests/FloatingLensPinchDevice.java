// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader.test;

import android.graphics.Rect;
import android.view.MotionEvent.PointerCoords;
import com.android.uiautomator.core.UiObject;
import com.android.uiautomator.core.UiSelector;
import com.android.uiautomator.testrunner.UiAutomatorTestCase;
import java.io.File;

/** Run with a floating lens open on the emulator using uiautomator runtest. */
public class FloatingLensPinchDevice extends UiAutomatorTestCase {
    public void testPhysicalPinch() throws Exception {
        UiObject lens = new UiObject(new UiSelector().descriptionStartsWith("浮动放大镜"));
        Rect start = lens.getVisibleBounds();
        capture("2");
        pinch(lens, start.centerX(), start.centerY(), 48, 72);
        assertEquals(start, lens.getVisibleBounds()); assertZoom(lens, "3.0");
        capture("3");
        int focusX = start.centerX() + 30, focusY = start.centerY() - 25;
        pinch(lens, focusX, focusY, 50, 40);
        assertEquals(start, lens.getVisibleBounds()); assertZoom(lens, "2.4");
        pinch(lens, focusX, focusY, 40, 50);
        assertEquals(start, lens.getVisibleBounds()); assertZoom(lens, "3.0");
        pinch(lens, start.centerX(), start.centerY(), 48, 96);
        assertEquals(start, lens.getVisibleBounds()); assertZoom(lens, "4.0");
        capture("4");
        pinch(lens, start.centerX(), start.centerY(), 48, 72);
        assertZoom(lens, "4.0");
        pinch(lens, start.centerX(), start.centerY(), 48, 12);
        assertEquals(start, lens.getVisibleBounds()); assertZoom(lens, "1.0");
        capture("1");
        pinch(lens, start.centerX(), start.centerY(), 48, 24);
        assertZoom(lens, "1.0");
        pinch(lens, start.centerX(), start.centerY(), 24, 48);
        assertEquals(start, lens.getVisibleBounds()); assertZoom(lens, "2.0");
        pinch(lens, start.centerX(), start.centerY(), 48, 72);
        assertZoom(lens, "3.0");
        assertTrue(new UiObject(new UiSelector().descriptionStartsWith("关闭放大镜")).click());
        assertTrue(new UiObject(new UiSelector().descriptionStartsWith("拖出放大镜")).click());
        Rect reopened = lens.getVisibleBounds();
        assertEquals(start.width(), reopened.width()); assertEquals(start.height(), reopened.height());
        assertZoom(lens, "3.0");
        UiObject corner = new UiObject(new UiSelector().descriptionStartsWith("拖动右下角"));
        Rect grip = corner.getVisibleBounds();
        assertTrue(getUiDevice().swipe(grip.centerX(), grip.centerY(), grip.centerX() + 60, grip.centerY() + 30, 20));
        getUiDevice().waitForIdle();
        Rect resized = lens.getVisibleBounds();
        assertEquals(reopened.left, resized.left); assertEquals(reopened.top, resized.top);
        assertEquals(reopened.width() + 60, resized.width(), 2);
        assertEquals(reopened.height() + 30, resized.height(), 2);
        assertZoom(lens, "3.0");
        grip = corner.getVisibleBounds();
        assertTrue(getUiDevice().swipe(grip.centerX(), grip.centerY(), grip.centerX() - 60, grip.centerY() - 30, 20));
        getUiDevice().waitForIdle();
        assertEquals(reopened, lens.getVisibleBounds()); assertZoom(lens, "3.0");
        pinch(lens, reopened.centerX(), reopened.centerY(), 72, 48);
        assertZoom(lens, "2.0");
    }
    private void assertZoom(UiObject lens, String value) throws Exception {
        assertTrue(lens.getContentDescription(), lens.getContentDescription().contains(value + " 倍"));
    }
    private void capture(String zoom) {
        getUiDevice().waitForIdle();
        sleep(1200);
        assertTrue(getUiDevice().takeScreenshot(new File("/data/local/tmp/foldreader-zoom-" + zoom + ".png")));
    }
    private void pinch(UiObject lens, int x, int y, int from, int to) {
        int steps = 24;
        PointerCoords[][] fingers = new PointerCoords[2][steps + 1];
        for (int finger = 0; finger < fingers.length; finger++) {
            for (int i = 0; i <= steps; i++) {
                float halfSpan = from + (to - from) * i / (float)steps;
                PointerCoords point = new PointerCoords();
                point.x = x + (finger == 0 ? -halfSpan : halfSpan);
                point.y = y; point.size = 1; point.pressure = 1;
                fingers[finger][i] = point;
            }
        }
        assertTrue(lens.performMultiPointerGesture(fingers));
        getUiDevice().waitForIdle();
    }
}
