// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.Consumer;

/** PDF anchors are page numbers; reflow anchors are offsets in the source text. */
final class BookBookmarks {
    private final SharedPreferences prefs;
    private final String key;
    private final int[] offsets;

    BookBookmarks(SharedPreferences prefs, String source, int[] offsets) {
        this.prefs = prefs;
        this.offsets = offsets;
        key = (offsets == null ? "bookmarks.pages." : "bookmarks.text.") + source;
    }

    private int page(int anchor) {
        return offsets == null ? anchor : ReflowPages.pageForOffset(offsets, anchor);
    }

    private void change(int anchor, boolean add) {
        synchronized (BookBookmarks.class) {
            Set<String> values = new HashSet<>(prefs.getStringSet(key, Collections.emptySet()));
            if (add) values.add(Integer.toString(anchor));
            else values.remove(Integer.toString(anchor));
            prefs.edit().putStringSet(key, values).apply();
        }
    }

    void show(Activity activity, ReaderUi ui, SpreadState state, IntConsumer go, Consumer<AlertDialog> opened) {
        List<Integer> anchors = new ArrayList<>();
        for (String value : prefs.getStringSet(key, Collections.emptySet())) {
            try {
                int anchor = Integer.parseInt(value);
                if (anchor >= 0 && page(anchor) < state.pageCount) anchors.add(anchor);
            } catch (NumberFormatException ignored) { }
        }
        Collections.sort(anchors);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (int visible : new int[] {state.leftPage(), state.rightPage()}) {
            if (visible < 0) continue;
            boolean marked = false;
            for (int anchor : anchors) if (page(anchor) == visible) { marked = true; break; }
            if (marked) continue;
            int anchor = offsets == null ? visible : offsets[visible];
            labels.add("为第 " + (visible + 1) + " 页添加书签");
            actions.add(() -> {
                change(anchor, true);
                show(activity, ui, state, go, opened);
            });
        }
        for (int anchor : anchors) {
            int target = page(anchor);
            labels.add("前往第 " + (target + 1) + " 页");
            actions.add(() -> go.accept(target));
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle("本书书签")
                .setItems(labels.toArray(new String[0]), (dialog, index) -> actions.get(index).run())
                .setNegativeButton("关闭", null);
        if (!anchors.isEmpty()) builder.setNeutralButton("移除书签", (dialog, which) -> {
            String[] pages = new String[anchors.size()];
            for (int i = 0; i < pages.length; i++) pages[i] = "第 " + (page(anchors.get(i)) + 1) + " 页";
            AlertDialog removal = new AlertDialog.Builder(activity).setTitle("选择要移除的书签")
                    .setItems(pages, (item, index) -> {
                        change(anchors.get(index), false);
                        show(activity, ui, state, go, opened);
                    }).setNegativeButton("取消", null).show();
            opened.accept(removal);
            ui.styleDialog(removal, 420);
        });
        AlertDialog dialog = builder.show();
        opened.accept(dialog);
        ui.styleDialog(dialog, 420);
    }
}
