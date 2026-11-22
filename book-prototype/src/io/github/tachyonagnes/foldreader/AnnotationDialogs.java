// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Compact note editing and selected-note export, using the reader's existing native palette. */
final class AnnotationDialogs {
    private AnnotationDialogs() { }
    static void edit(Activity activity, ReaderUi ui, String quote, String comment, boolean existing,
                     Consumer<String> save, Runnable delete, Runnable after) {
        LinearLayout body = new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(4));
        TextView text = ui.text(quote, 15, true); text.setMaxLines(8); text.setVerticalScrollBarEnabled(true);
        body.addView(text, new LinearLayout.LayoutParams(-1, -2));
        EditText input = new EditText(activity); input.setTextSize(15); input.setTextColor(ui.ink); input.setHintTextColor(ui.secondary);
        input.setHint("写下批注（可留空）"); input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMinLines(2); input.setMaxLines(5); input.setGravity(Gravity.TOP); input.setText(comment);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = ui.dp(12); body.addView(input, params);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle(existing ? "编辑笔记" : "保存划线")
                .setView(body).setNegativeButton("取消", (dialog, which) -> { if (after != null) after.run(); })
                .setPositiveButton("保存", (dialog, which) -> { save.accept(input.getText().toString().trim()); if (after != null) after.run(); });
        if (existing) builder.setNeutralButton("删除划线", (dialog, which) -> { delete.run(); if (after != null) after.run(); });
        AlertDialog dialog = builder.create();
        dialog.setOnCancelListener(ignored -> { if (after != null) after.run(); }); dialog.show();
    }
    static void list(Activity activity, ReaderUi ui, List<AnnotationStore.Mark> notes, IntConsumer jump,
                     Consumer<AnnotationStore.Mark> edit, Consumer<List<AnnotationStore.Mark>> export) {
        LinearLayout content = new LinearLayout(activity); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(ui.dp(18), ui.dp(4), ui.dp(18), ui.dp(8));
        ArrayList<CheckBox> checks = new ArrayList<>();
        if (notes.isEmpty()) {
            TextView empty = ui.text("还没有笔记。打开放大镜，点标记按钮后拖动框选文字。", 14, false);
            empty.setPadding(0, ui.dp(12), 0, ui.dp(12)); content.addView(empty);
        } else {
            TextView hint = ui.text("勾选要导出的笔记；点原文可回到对应页。", 13, false); content.addView(hint);
        }
        final AlertDialog[] dialog = new AlertDialog[1];
        for (AnnotationStore.Mark note : notes) {
            LinearLayout row = new LinearLayout(activity); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.TOP);
            row.setPadding(0, ui.dp(8), 0, ui.dp(8));
            CheckBox check = new CheckBox(activity); check.setChecked(true); check.setContentDescription("选择第 " + (note.page + 1) + " 页笔记");
            checks.add(check); row.addView(check);
            LinearLayout column = new LinearLayout(activity); column.setOrientation(LinearLayout.VERTICAL);
            TextView page = ui.text("第 " + (note.page + 1) + " 页", 12, false); column.addView(page);
            TextView quote = ui.text(note.text, 14, true); quote.setMaxLines(5); quote.setOnClickListener(view -> { dialog[0].dismiss(); jump.accept(note.page); });
            column.addView(quote);
            if (!note.comment.isEmpty()) { TextView comment = ui.text(note.comment, 13, false); comment.setMaxLines(4); column.addView(comment); }
            row.addView(column, new LinearLayout.LayoutParams(0, -2, 1));
            Button change = ui.button("编辑", false); change.setTextSize(12); change.setPadding(ui.dp(10), 0, ui.dp(10), 0);
            change.setOnClickListener(view -> { dialog[0].dismiss(); edit.accept(note); }); row.addView(change);
            content.addView(row);
            View separator = new View(activity); separator.setBackgroundColor(ui.tonal); content.addView(separator, new LinearLayout.LayoutParams(-1, ui.dp(1)));
        }
        ScrollView scroll = new ScrollView(activity); scroll.addView(content);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle("本书笔记").setView(scroll).setNegativeButton("关闭", null);
        if (!notes.isEmpty()) builder.setPositiveButton("导出已选", (ignored, which) -> {
            ArrayList<AnnotationStore.Mark> selected = new ArrayList<>();
            for (int i = 0; i < notes.size(); i++) if (checks.get(i).isChecked()) selected.add(notes.get(i));
            if (!selected.isEmpty()) export.accept(selected);
        });
        dialog[0] = builder.create(); dialog[0].show();
        if (!notes.isEmpty()) {
            Runnable update = () -> { boolean any = false; for (CheckBox check : checks) any |= check.isChecked();
                dialog[0].getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(any); };
            for (CheckBox check : checks) check.setOnCheckedChangeListener((button, checked) -> update.run());
            update.run();
        }
    }
}
