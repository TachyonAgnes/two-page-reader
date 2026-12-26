// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import java.util.function.BiConsumer;

/** Each cell directly edits one persisted screen profile, independent of the active window. */
final class GripModeMatrix extends LinearLayout {
    private final String[] MODES = {Language.text("跟随布局"), Language.text("双页操控"), Language.text("自由移动")};
    private final String[] SCREENS = {Language.text("单屏"), Language.text("展开双屏")}, ORIENTATIONS = {Language.text("竖屏"), Language.text("横屏")};
    private final ReaderUi ui;
    private final SharedPreferences preferences;
    private final BiConsumer<Integer, Integer> choose;
    private final Button[] cells = new Button[4];
    private final TextView current;
    private int activeProfile = -1;

    GripModeMatrix(ReaderUi ui, SharedPreferences preferences, BiConsumer<Integer, Integer> choose) {
        super(ui.context); this.ui = ui; this.preferences = preferences; this.choose = choose;
        setOrientation(VERTICAL);
        LinearLayout table = new LinearLayout(getContext());
        table.setOrientation(VERTICAL);
        table.setDividerDrawable(ui.rule(ui.rule, 1));
        table.setShowDividers(SHOW_DIVIDER_BEGINNING | SHOW_DIVIDER_MIDDLE | SHOW_DIVIDER_END);
        addView(table);
        LinearLayout headers = row(table, true);
        label(headers, Language.text("屏型"), .78f); label(headers, ORIENTATIONS[0], 1); label(headers, ORIENTATIONS[1], 1);
        for (int screen = 0; screen < SCREENS.length; screen++) {
            LinearLayout row = row(table, false); label(row, SCREENS[screen], .78f);
            for (int column = 0; column < ORIENTATIONS.length; column++) {
                int profile = screen * 2 + column;
                Button cell = ui.button("", false);
                cell.setPadding(ui.dp(5), ui.dp(4), ui.dp(5), ui.dp(4));
                cell.setTextSize(13);
                cell.setMinimumHeight(ui.dp(54));
                styleProfile(cell);
                cell.setOnClickListener(v -> select(cell, profile)); cells[profile] = cell;
                addCell(row, cell, 1);
            }
        }
        current = ui.text("", 12, false); current.setPadding(0, ui.dp(6), 0, 0); addView(current);
    }
    // Change fill, label and arrow together even when the device folds while this tab is hidden.
    private void styleProfile(Button cell) {
        int[] selected = {android.R.attr.state_selected}, normal = {};
        StateListDrawable backgrounds = new StateListDrawable();
        backgrounds.addState(selected, ui.interactive(ui.primary, 0));
        backgrounds.addState(normal, ui.interactive(ui.surface, 0));
        ColorStateList labels = new ColorStateList(new int[][] {selected, normal}, new int[] {ui.onPrimary, ui.ink});
        cell.setBackground(backgrounds);
        cell.setTextColor(labels);
    }
    private LinearLayout row(LinearLayout table, boolean header) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(ui.dp(header ? 38 : 54));
        if (!header) {
            row.setDividerDrawable(ui.rule(ui.rule, 1));
            row.setShowDividers(SHOW_DIVIDER_MIDDLE);
        }
        table.addView(row, new LayoutParams(-1, -2));
        return row;
    }
    private void label(LinearLayout row, String name, float weight) {
        TextView label = ui.text(name, 13, true);
        if (row.getChildCount() > 0) label.setGravity(Gravity.CENTER);
        addCell(row, label, weight);
    }
    private void addCell(LinearLayout row, View view, float weight) {
        LayoutParams p = new LayoutParams(0, -2, weight);
        if (view instanceof Button) p.height = LayoutParams.MATCH_PARENT;
        row.addView(view, p);
    }
    private String profileName(int profile) {
        return SCREENS[profile / 2] + " · " + ORIENTATIONS[profile % 2];
    }
    void refresh(int active) {
        for (int i = 0; i < cells.length; i++) {
            int mode = LensSizePreferences.trackballMode(preferences, i);
            Button cell = cells[i];
            int state = mode * 2 + (i == active ? 1 : 0);
            if (Integer.valueOf(state).equals(cell.getTag())) continue;
            cell.setTag(state); cell.setText(MODES[mode]);
            cell.setContentDescription(profileName(i) + "，" + MODES[mode] + Language.text("，选择操控模式"));
            cell.setSelected(i == active);
            ui.setEndIcon(cell, "dropDown", cell.getCurrentTextColor(), 14);
        }
        if (active != activeProfile) {
            activeProfile = active;
            current.setText(Language.text("当前屏幕：") + profileName(active));
        }
    }
    private void select(Button cell, int profile) {
        PopupMenu menu = new PopupMenu(getContext(), cell);
        for (int i = 0; i < MODES.length; i++) menu.getMenu().add(1, i + 1, i, MODES[i]);
        menu.getMenu().setGroupCheckable(1, true, true);
        menu.getMenu().findItem(LensSizePreferences.trackballMode(preferences, profile) + 1).setChecked(true);
        menu.setOnMenuItemClickListener(item -> { choose.accept(profile, item.getItemId() - 1); return true; });
        menu.show();
    }
}
