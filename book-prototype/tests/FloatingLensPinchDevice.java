// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader.test;

import android.graphics.Rect;
import android.view.MotionEvent.PointerCoords;
import com.android.uiautomator.core.UiObject;
import com.android.uiautomator.core.UiSelector;
import com.android.uiautomator.testrunner.UiAutomatorTestCase;

/** Run with a floating lens open on the emulator using uiautomator runtest. */
public class FloatingLensPinchDevice extends UiAutomatorTestCase {
    public void testPhysicalPinch() throws Exception {
        UiObject lens = new UiObject(new UiSelector().descriptionStartsWith("浮动放大镜"));
        Rect start = lens.getVisibleBounds();
        pinch(lens, start.centerX(), start.centerY(), 48, 36);
        Rect small = lens.getVisibleBounds();
        assertEquals("width after pinch-in", start.width() * .75, small.width(), 3);
        assertEquals("height after pinch-in", start.height() * .75, small.height(), 3);
        assertEquals(start.exactCenterX(), small.exactCenterX(), 1.5f);
        assertEquals(start.exactCenterY(), small.exactCenterY(), 1.5f);
        pinch(lens, small.centerX(), small.centerY(), 36, 48);
        Rect restored = lens.getVisibleBounds();
        assertEquals("width after pinch-out", start.width(), restored.width(), 3);
        assertEquals("height after pinch-out", start.height(), restored.height(), 3);
        assertEquals(start.exactCenterX(), restored.exactCenterX(), 1.5f);
        assertEquals(start.exactCenterY(), restored.exactCenterY(), 1.5f);
        int focusX = restored.centerX() + 30, focusY = restored.centerY() - 25;
        pinch(lens, focusX, focusY, 50, 40);
        Rect offCenter = lens.getVisibleBounds();
        assertEquals(restored.width() * .8, offCenter.width(), 3);
        assertEquals(restored.height() * .8, offCenter.height(), 3);
        assertEquals(focusX + (restored.exactCenterX() - focusX) * .8, offCenter.exactCenterX(), 2);
        assertEquals(focusY + (restored.exactCenterY() - focusY) * .8, offCenter.exactCenterY(), 2);
        pinch(lens, focusX, focusY, 40, 50);
        Rect finalFrame = lens.getVisibleBounds();
        assertEquals(restored.width(), finalFrame.width(), 3);
        assertEquals(restored.height(), finalFrame.height(), 3);
        assertEquals(restored.exactCenterX(), finalFrame.exactCenterX(), 2);
        assertEquals(restored.exactCenterY(), finalFrame.exactCenterY(), 2);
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
