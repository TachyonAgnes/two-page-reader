// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Consumer;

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
        input.setHint(Language.text("写下批注（可留空）")); input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMinLines(2); input.setMaxLines(5); input.setGravity(Gravity.TOP); input.setText(comment);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = ui.dp(12); body.addView(input, params);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle(existing ? Language.text("编辑笔记") : Language.text("保存划线"))
                .setView(body).setNegativeButton(Language.text("取消"), (dialog, which) -> { if (after != null) after.run(); })
                .setPositiveButton(Language.text("保存"), (dialog, which) -> { save.accept(input.getText().toString().trim()); if (after != null) after.run(); });
        if (existing) builder.setNeutralButton(Language.text("删除划线"), (dialog, which) -> { delete.run(); if (after != null) after.run(); });
        AlertDialog dialog = builder.create();
        dialog.setOnCancelListener(ignored -> { if (after != null) after.run(); }); dialog.show();
    }
}
