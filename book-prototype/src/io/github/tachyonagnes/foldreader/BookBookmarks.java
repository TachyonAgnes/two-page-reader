// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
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

    private List<Integer> saved(SpreadState state) {
        List<Integer> anchors = new ArrayList<>();
        for (String value : prefs.getStringSet(key, Collections.emptySet())) {
            try {
                int anchor = Integer.parseInt(value);
                if (anchor >= 0 && page(anchor) < state.pageCount) anchors.add(anchor);
            } catch (NumberFormatException ignored) { }
        }
        Collections.sort(anchors);
        return anchors;
    }

    void show(Activity activity, ReaderUi ui, SpreadState state, IntConsumer openAnchor, Consumer<AlertDialog> opened) {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(ui.dp(20), ui.dp(6), ui.dp(20), 0);
        LinearLayout current = ui.settingsGroup(panel, Language.text("当前书页"));
        LinearLayout addRow = new LinearLayout(activity); current.addView(addRow);
        LinearLayout saved = ui.settingsGroup(panel, Language.text("已存书签"));
        TextView empty = ui.text(Language.text("还没有书签。先保存一页，之后可从这里返回。"), 14, false);
        saved.addView(empty);
        ListView list = new ListView(activity);
        panel.addView(list, new LinearLayout.LayoutParams(-1, -2, 1));
        ArrayAdapter<String> rows = new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1);
        list.setAdapter(rows);
        List<Integer> anchors = new ArrayList<>();
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(Language.text("本书书签")).setView(panel)
                .setNegativeButton(Language.text("关闭"), null).setNeutralButton(Language.text("移除书签"), null).create();

        class Contents {
            void refresh() {
                anchors.clear(); anchors.addAll(saved(state));
                rows.clear();
                for (int anchor : anchors) rows.add(Language.text("回到第 ") + (page(anchor) + 1) + Language.text(" 页"));
                empty.setVisibility(anchors.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(!anchors.isEmpty());
                addRow.removeAllViews();
                for (int visible : new int[] {state.leftPage(), state.rightPage()}) {
                    if (visible < 0) continue;
                    boolean marked = false;
                    for (int anchor : anchors) if (page(anchor) == visible) { marked = true; break; }
                    String number = Language.text("第 ") + (visible + 1) + Language.text(" 页");
                    Button add = ui.button(marked ? number + Language.text("已存") : Language.text("保存") + (Language.isEnglish() ? " " : "") + number, false);
                    add.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)); add.setEnabled(!marked);
                    add.setOnClickListener(v -> {
                        change(offsets == null ? visible : offsets[visible], true);
                        refresh(); list.setSelection(anchors.indexOf(offsets == null ? visible : offsets[visible]));
                    });
                    LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, -2, 1);
                    if (addRow.getChildCount() > 0) cell.leftMargin = ui.dp(6);
                    addRow.addView(add, cell);
                }
            }
        }
        Contents contents = new Contents();
        list.setOnItemClickListener((parent, view, index, id) -> {
            int anchor = anchors.get(index);
            dialog.dismiss(); openAnchor.accept(anchor);
        });
        dialog.show(); opened.accept(dialog); ui.styleDialog(dialog, 420);
        contents.refresh();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            String[] pages = new String[anchors.size()];
            for (int i = 0; i < pages.length; i++) pages[i] = Language.text("第 ") + (page(anchors.get(i)) + 1) + Language.text(" 页");
            dialog.dismiss();
            AlertDialog removal = new AlertDialog.Builder(activity).setTitle(Language.text("选择要移除的书签"))
                    .setItems(pages, (item, index) -> {
                        change(anchors.get(index), false); show(activity, ui, state, openAnchor, opened);
                    }).setNegativeButton(Language.text("取消"), (item, which) -> show(activity, ui, state, openAnchor, opened)).show();
            opened.accept(removal); ui.styleDialog(removal, 420);
        });
    }
}
