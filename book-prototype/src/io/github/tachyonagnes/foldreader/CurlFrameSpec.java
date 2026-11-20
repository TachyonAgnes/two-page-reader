// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

/** Immutable page identities and pose: no mutable SpreadState crosses to the GL thread. */
public final class CurlFrameSpec {
    public final int left, right, front, back, underLeft, underRight, direction;
    public final boolean turning, single;
    public final float progress, gripY, dragY;
    public CurlFrameSpec(SpreadState state, float gripY, float dragY) {
        left = state.leftPage(); right = state.rightPage(); front = state.frontPage(); back = state.backPage();
        underLeft = state.underLeftPage(); underRight = state.underRightPage();
        turning = state.turning; single = state.isSinglePage(); direction = state.direction; progress = state.progress;
        this.gripY = Float.isFinite(gripY) ? Math.max(0, Math.min(1, gripY)) : .5f;
        this.dragY = Float.isFinite(dragY) ? dragY : 0;
    }
    public float offsetX(float width) { return -direction * 2 * width * progress; }
    public float offsetY(float width, float height) {
        float sign = gripY >= .5f ? 1 : -1;
        float amount = Math.abs(gripY - .5f) * Math.min(height, width * 1.6f) * .5f - sign * dragY * .35f;
        amount = Math.max(0, Math.min(width * .25f, amount));
        return sign * Math.min(Math.abs(offsetX(width)) * .45f, amount * (float)Math.sin(Math.PI * progress));
    }
}
