// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

final class NotesListDialog extends BaseAdapter {
    private final Activity activity;
    private final ReaderUi ui;
    private final String title;
    private final List<AnnotationStore.Mark> all, visible = new ArrayList<>();
    private final Set<Long> unchecked = new HashSet<>();
    private final IntConsumer jump;
    private final Consumer<AnnotationStore.Mark> edit;
    private AlertDialog dialog;
    private EditText search;
    private CheckBox comments;
    private TextView empty;
    private Button exportButton;

    NotesListDialog(Activity activity, ReaderUi ui, String title, List<AnnotationStore.Mark> all,
                    IntConsumer jump, Consumer<AnnotationStore.Mark> edit) {
        this.activity = activity;
        this.ui = ui;
        this.title = title;
        this.all = all;
        this.jump = jump;
        this.edit = edit;
    }

    void show(Consumer<List<AnnotationStore.Mark>> export) {
        if (all.isEmpty()) {
            AlertDialog emptyDialog = new AlertDialog.Builder(activity).setTitle("本书笔记")
                    .setMessage("打开放大镜，点标记按钮后拖动框选文字，就能保存第一条笔记。")
                    .setNegativeButton("关闭", null).show();
            ui.styleDialog(emptyDialog, 500);
            return;
        }
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(ui.dp(16), ui.dp(4), ui.dp(16), 0);
        content.setFocusableInTouchMode(true);
        search = new EditText(activity); ui.field(search); search.setSingleLine(true);
        search.setHint("搜索原文或批注"); content.addView(search);
        comments = new CheckBox(activity); comments.setText("只看有批注的划线");
        comments.setMinHeight(ui.dp(48)); content.addView(comments);
        empty = ui.text("没有匹配的笔记", 14, false); empty.setGravity(Gravity.CENTER);
        content.addView(empty);
        ListView list = new ListView(activity); list.setAdapter(this);
        content.addView(list, new LinearLayout.LayoutParams(-1, -2, 1));
        dialog = new AlertDialog.Builder(activity).setTitle("本书笔记").setView(content)
                .setNegativeButton("关闭", null).setPositiveButton("导出已选", (ignored, which) -> {
                    List<AnnotationStore.Mark> chosen = new ArrayList<>();
                    for (AnnotationStore.Mark mark : visible) if (!unchecked.contains(mark.id)) chosen.add(mark);
                    if (!chosen.isEmpty()) export.accept(chosen);
                }).show();
        ui.styleDialog(dialog, 540);
        exportButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        comments.setOnCheckedChangeListener((box, checked) -> filter());
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { filter(); }
            public void afterTextChanged(Editable s) { }
        });
        filter();
    }

    private void filter() {
        String needle = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        for (AnnotationStore.Mark mark : all) {
            if (comments.isChecked() && mark.comment.isEmpty()) continue;
            if (mark.text.toLowerCase(Locale.ROOT).contains(needle) ||
                    mark.comment.toLowerCase(Locale.ROOT).contains(needle)) visible.add(mark);
        }
        empty.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
        notifyDataSetChanged();
        updateCount();
    }

    private void updateCount() {
        int count = 0;
        for (AnnotationStore.Mark mark : visible) if (!unchecked.contains(mark.id)) count++;
        exportButton.setEnabled(count > 0);
        exportButton.setText("导出已选 (" + count + ")");
    }

    @Override public int getCount() { return visible.size(); }
    @Override public AnnotationStore.Mark getItem(int position) { return visible.get(position); }
    @Override public long getItemId(int position) { return getItem(position).id; }
    @Override public boolean hasStableIds() { return true; }

    private final class Row extends LinearLayout {
        final CheckBox check = new CheckBox(activity);
        final LinearLayout passage = new LinearLayout(activity);
        final TextView page = ui.text("", 12, false), quote = ui.text("", 14, true), comment = ui.text("", 13, false);
        final ImageButton more = ui.icon("more", "笔记操作");
        Row() {
            super(activity);
            setGravity(Gravity.CENTER_VERTICAL); setPadding(0, ui.dp(6), 0, ui.dp(6));
            addView(check); passage.setOrientation(VERTICAL); passage.setMinimumHeight(ui.dp(48));
            passage.setGravity(Gravity.CENTER_VERTICAL);
            passage.addView(page); passage.addView(quote); passage.addView(comment);
            quote.setMaxLines(4); comment.setMaxLines(3);
            addView(passage, new LinearLayout.LayoutParams(0, -2, 1)); addView(more);
        }
    }
    @Override public View getView(int position, View convertView, ViewGroup parent) {
        Row row = convertView == null ? new Row() : (Row)convertView;
        AnnotationStore.Mark mark = getItem(position);
        String page = "第 " + (mark.page + 1) + " 页";
        row.page.setText(page); row.quote.setText(mark.text); row.comment.setText(mark.comment);
        row.comment.setVisibility(mark.comment.isEmpty() ? View.GONE : View.VISIBLE);
        row.passage.setContentDescription("定位到" + page + "，" + mark.text);
        row.passage.setOnClickListener(v -> { dialog.dismiss(); jump.accept(mark.page); });
        row.check.setOnCheckedChangeListener(null);
        row.check.setContentDescription("导出" + page + "的笔记"); row.check.setChecked(!unchecked.contains(mark.id));
        row.check.setOnCheckedChangeListener((v, checked) -> {
            if (checked) unchecked.remove(mark.id); else unchecked.add(mark.id);
            updateCount();
        });
        row.more.setOnClickListener(v -> actions(v, mark)); return row;
    }

    private void actions(View anchor, AnnotationStore.Mark mark) {
        PopupMenu menu = new PopupMenu(activity, anchor);
        menu.getMenu().add("编辑笔记").setOnMenuItemClickListener(item -> {
            dialog.dismiss(); edit.accept(mark); return true;
        });
        menu.getMenu().add("复制原文").setOnMenuItemClickListener(item -> {
            ClipboardManager clipboard = activity.getSystemService(ClipboardManager.class);
            clipboard.setPrimaryClip(ClipData.newPlainText("原文", mark.text));
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(activity, "已复制原文", Toast.LENGTH_SHORT).show();
            return true;
        });
        menu.getMenu().add(mark.comment.isEmpty() ? "分享摘录" : "分享摘录与批注").setOnMenuItemClickListener(item -> {
            String text = mark.text + "\n——《" + title + "》，第 " + (mark.page + 1) + " 页";
            if (!mark.comment.isEmpty()) text += "\n\n批注：" + mark.comment;
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
            activity.startActivity(Intent.createChooser(send, "分享摘录"));
            return true;
        });
        menu.show();
    }
}
