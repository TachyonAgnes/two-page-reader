// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.util.function.Consumer;

/** Pins previews while the controls scroll, switching to a left column on wide windows. */
final class PreviewEditorLayout extends LinearLayout {
    private final LinearLayout previewPanel;
    private final View preview;
    private final ScrollView controls;
    private final int preferredHeight, narrowPreviewHeight, narrowHeightFraction;
    private final Consumer<Boolean> modeChanged;
    private final float density, fontScale;
    private final boolean allowSide;
    private Boolean side;
    private int lastPanelWidth = -1, lastPreviewHeight = -1;

    PreviewEditorLayout(Context context, LinearLayout previewPanel, View preview, ScrollView controls,
                        int preferredHeight, int narrowPreviewHeight, int narrowHeightFraction, Consumer<Boolean> modeChanged) {
        this(context, previewPanel, preview, controls, preferredHeight, narrowPreviewHeight, narrowHeightFraction, true, modeChanged);
    }
    PreviewEditorLayout(Context context, LinearLayout previewPanel, View preview, ScrollView controls,
                        int preferredHeight, int narrowPreviewHeight, int narrowHeightFraction, boolean allowSide, Consumer<Boolean> modeChanged) {
        super(context); this.previewPanel = previewPanel; this.preview = preview; this.controls = controls;
        this.allowSide = allowSide;
        this.preferredHeight = preferredHeight; this.narrowPreviewHeight = narrowPreviewHeight;
        this.narrowHeightFraction = narrowHeightFraction; this.modeChanged = modeChanged;
        density = getResources().getDisplayMetrics().density; fontScale = getResources().getConfiguration().fontScale;
        addView(previewPanel); addView(controls); setFocusableInTouchMode(true); requestFocus();
    }
    private int dp(float value) { return Math.round(value * density); }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int availableHeight = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED ? preferredHeight :
                Math.min(preferredHeight, MeasureSpec.getSize(heightSpec));
        int availableWidth = MeasureSpec.getSize(widthSpec);
        boolean wide = allowSide && MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED && PreviewLayout.sideBySide(availableWidth, density, fontScale);
        int panelWidth = wide ? PreviewLayout.sideWidth(availableWidth, density) : LayoutParams.MATCH_PARENT;
        int previewHeight = wide ? 0 : Math.min(narrowPreviewHeight, Math.max(1, availableHeight / narrowHeightFraction));
        if (side == null || side != wide || panelWidth != lastPanelWidth || previewHeight != lastPreviewHeight) {
            boolean changed = side == null || side != wide;
            side = wide; lastPanelWidth = panelWidth; lastPreviewHeight = previewHeight;
            setOrientation(wide ? HORIZONTAL : VERTICAL);
            previewPanel.setPadding(dp(24), 0, dp(wide ? 8 : 24), dp(8));
            previewPanel.setLayoutParams(new LayoutParams(panelWidth, wide ? LayoutParams.MATCH_PARENT : LayoutParams.WRAP_CONTENT));
            controls.setLayoutParams(wide ? new LayoutParams(0, LayoutParams.MATCH_PARENT, 1) : new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
            preview.setLayoutParams(wide ? new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1) : new LayoutParams(LayoutParams.MATCH_PARENT, previewHeight));
            if (changed) modeChanged.accept(wide);
        }
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(availableHeight, MeasureSpec.EXACTLY));
    }
}
