// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Exercises the actual responsive layout decisions with a minimal host view hierarchy. */
public final class PreviewEditorLayoutTests {
    private static int checks;
    private static void yes(boolean value) { checks++; if (!value) throw new AssertionError("layout check " + checks); }
    private static int exact(int size) { return View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY); }
    private static LinearLayout.LayoutParams params(View view) { return (LinearLayout.LayoutParams)view.getLayoutParams(); }
    public static void main(String[] args) {
        Context context = new Context(); LinearLayout panel = new LinearLayout(context);
        View preview = new View(context); ScrollView controls = new ScrollView(context);
        final boolean[] vertical = {false}; final int[] changes = {0};
        PreviewEditorLayout layout = new PreviewEditorLayout(context, panel, preview, controls, 480, 200, 4, value -> {
            vertical[0] = value; changes[0]++;
        });
        layout.measure(exact(640), exact(600));
        yes(layout.orientation == LinearLayout.HORIZONTAL && vertical[0] && changes[0] == 1);
        yes(params(panel).width == 210 && params(panel).height == -1);
        yes(params(preview).height == 0 && params(preview).weight == 1);
        yes(params(controls).width == 0 && params(controls).height == -1 && params(controls).weight == 1);
        yes(View.MeasureSpec.getSize(layout.measuredHeightSpec) == 480);
        layout.measure(exact(640), exact(400));
        yes(changes[0] == 1 && View.MeasureSpec.getSize(layout.measuredHeightSpec) == 400);
        layout.measure(exact(450), exact(400));
        yes(layout.orientation == LinearLayout.VERTICAL && !vertical[0] && changes[0] == 2);
        yes(params(panel).width == -1 && params(panel).height == -2);
        yes(params(preview).height == 100 && params(preview).weight == 0);
        yes(params(controls).width == -1 && params(controls).height == 0 && params(controls).weight == 1);
        layout.measure(exact(450), exact(180)); yes(params(preview).height == 45 && changes[0] == 2);
        Context large = new Context(); large.resources.configuration.fontScale = 1.4f;
        PreviewEditorLayout largeLayout = new PreviewEditorLayout(large, new LinearLayout(large), new View(large), new ScrollView(large), 480, 220, 3, ignored -> { });
        largeLayout.measure(exact(560), exact(480)); yes(largeLayout.orientation == LinearLayout.VERTICAL);
        largeLayout.measure(exact(600), exact(480)); yes(largeLayout.orientation == LinearLayout.HORIZONTAL);
        LinearLayout topPanel = new LinearLayout(context); View topPreview = new View(context); ScrollView topControls = new ScrollView(context);
        PreviewEditorLayout stacked = new PreviewEditorLayout(context, topPanel, topPreview, topControls, 480, 320, 2, false, ignored -> { });
        stacked.measure(exact(800), exact(480));
        yes(stacked.orientation == LinearLayout.VERTICAL && params(topPanel).width == -1);
        yes(params(topPreview).height == 240 && params(topControls).width == -1 && params(topControls).weight == 1);
        System.out.println("PASS " + checks + " responsive editor measurement and layout checks");
    }
}
