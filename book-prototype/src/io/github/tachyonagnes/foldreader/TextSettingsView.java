// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.Html;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

/** Reflow-only reading controls, with a preview that never triggers page rendering while dragging. */
final class TextSettingsView extends LinearLayout {
    interface Listener { void changed(TextReadingStyle value); }
    private final Activity activity;
    private final ReaderUi ui;
    private final Listener listener;
    private TextReadingStyle style;
    private final TextView sample, sizeLabel, spacingLabel, paperLabel, inkLabel, warning;
    private final SeekBar sizeBar, spacingBar;
    private final ReaderUi.Choices fontChoices, paperChoices, inkChoices;
    private boolean syncing;

    TextSettingsView(Activity activity, ReaderUi ui, TextReadingStyle initial, Listener listener) {
        super(activity); this.activity = activity; this.ui = ui; this.listener = listener; style = initial;
        setOrientation(VERTICAL);
        sample = ui.text("", 18, false);
        sample.setText(Html.fromHtml(Language.text("<b>阅读的节奏</b><br>留一点空间，让文字慢下来。<br>Quiet reading · Aa 123"), Html.FROM_HTML_MODE_COMPACT));
        sample.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12)); addView(sample, new LayoutParams(-1, -2));
        warning = ui.text("", 13, false); warning.setTextColor(ui.error); warning.setPadding(0, ui.dp(6), 0, 0); addView(warning);
        Button quiet = ui.button(Language.text("应用静雅排版预设"), false);
        LayoutParams quietParams = new LayoutParams(-1, -2); quietParams.topMargin = ui.dp(8); addView(quiet, quietParams);
        quiet.setOnClickListener(view -> choose(style.withSpacing(180).withFont(1).withPaper(2).withInk(1)));
        TextView quietHelp = ui.text(Language.text("白纸、深色字与宽松行距；应用于所有文字书，字号保持不变。"), 13, false);
        quietHelp.setPadding(0, ui.dp(6), 0, 0); addView(quietHelp);
        sizeLabel = label(); sizeBar = slider(16, Language.text("文字大小"), true);
        spacingLabel = label(); spacingBar = slider(20, Language.text("行间距"), false);
        TextView fontLabel = label(); fontLabel.setText(Language.text("字体"));
        fontChoices = ui.choices(new String[] {Language.text("衬线"), Language.text("无衬线"), Language.text("等宽")}, initial.font); addView(fontChoices);
        TextView fontHelp = ui.text(Language.text("使用系统字体，中文字体的外观取决于手机。"), 13, false); fontHelp.setPadding(0, ui.dp(6), 0, 0); addView(fontHelp);
        paperLabel = label(); paperChoices = ui.choices(new String[] {Language.text("跟随"), Language.text("暖纸"), Language.text("白纸"), Language.text("深色")}, Math.min(3, initial.paper)); addView(paperChoices);
        inkLabel = label(); inkChoices = ui.choices(new String[] {Language.text("自动"), Language.text("深墨"), Language.text("棕色"), Language.text("浅色")}, Math.min(3, initial.ink)); addView(inkChoices);
        Button custom = ui.button(Language.text("自定义纸色与字色"), false); LayoutParams customParams = new LayoutParams(-1, -2); customParams.topMargin = ui.dp(8); addView(custom, customParams);
        custom.setOnClickListener(view -> customColors());
        Button reset = ui.button(Language.text("恢复文字排版默认"), false); LayoutParams resetParams = new LayoutParams(-1, -2); resetParams.topMargin = ui.dp(8); addView(reset, resetParams);
        reset.setOnClickListener(view -> choose(TextReadingStyle.defaults(18)));
        fontChoices.setOnCheckedChangeListener((group, id) -> { if (!syncing && id != -1) choose(style.withFont(fontChoices.selected())); });
        paperChoices.setOnCheckedChangeListener((group, id) -> { if (!syncing && id != -1) choose(style.withPaper(paperChoices.selected())); });
        inkChoices.setOnCheckedChangeListener((group, id) -> { if (!syncing && id != -1) choose(style.withInk(inkChoices.selected())); });
        sync();
    }
    private TextView label() {
        TextView result = ui.text("", 14, true); result.setPadding(0, ui.dp(16), 0, ui.dp(4)); addView(result); return result;
    }
    private SeekBar slider(int maximum, String description, boolean size) {
        LinearLayout row = new LinearLayout(activity); row.setGravity(Gravity.CENTER_VERTICAL); addView(row);
        ImageButton less = ui.icon("minus", Language.text("减小") + description); row.addView(less);
        SeekBar bar = new SeekBar(activity); bar.setMax(maximum); bar.setKeyProgressIncrement(1);
        bar.setProgressTintList(ColorStateList.valueOf(ui.primary)); bar.setProgressBackgroundTintList(ColorStateList.valueOf(ui.tonal));
        bar.setThumbTintList(ColorStateList.valueOf(ui.primary)); bar.setSplitTrack(false); bar.setContentDescription(description);
        LayoutParams params = new LayoutParams(0, ui.dp(48), 1); params.setMargins(ui.dp(8), 0, ui.dp(8), 0); row.addView(bar, params);
        ImageButton more = ui.icon("plus", Language.text("增大") + description); row.addView(more);
        less.setEnabled(false);
        less.setOnClickListener(view -> bar.setProgress(bar.getProgress() - 1));
        more.setOnClickListener(view -> bar.setProgress(bar.getProgress() + 1));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            private boolean tracking, changed;
            @Override public void onStartTrackingTouch(SeekBar view) { tracking = true; changed = false; }
            @Override public void onStopTrackingTouch(SeekBar view) { tracking = false; if (changed && !syncing) listener.changed(style); }
            @Override public void onProgressChanged(SeekBar view, int value, boolean fromUser) {
                less.setEnabled(value > 0); more.setEnabled(value < maximum); if (syncing) return;
                style = size ? style.withSize(value + 14) : style.withSpacing(100 + value * 5); refresh();
                if (tracking) changed = true; else listener.changed(style);
            }
        });
        return bar;
    }
    private void choose(TextReadingStyle next) { style = next; sync(); listener.changed(style); }
    private void sync() {
        syncing = true;
        try {
            sizeBar.setProgress(style.size - 14); spacingBar.setProgress((style.spacing - 100) / 5); fontChoices.select(style.font);
            if (style.paper == TextReadingStyle.CUSTOM) paperChoices.clearCheck(); else paperChoices.select(style.paper);
            if (style.ink == TextReadingStyle.CUSTOM) inkChoices.clearCheck(); else inkChoices.select(style.ink);
        } finally { syncing = false; }
        refresh();
    }
    private void refresh() {
        int paper = style.paperColor(ui.surface), ink = style.inkColor(ui.surface, ui.ink);
        sizeLabel.setText(Language.text("文字大小 · ") + style.size + " sp");
        spacingLabel.setText(String.format(Locale.ROOT, Language.text("行间距 · %.2f 倍"), style.lineSpacing()));
        sizeBar.setContentDescription(Language.text("文字大小，") + style.size + " sp");
        spacingBar.setContentDescription(String.format(Locale.ROOT, Language.text("行间距，%.2f 倍"), style.lineSpacing()));
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            sizeBar.setStateDescription(style.size + " sp");
            spacingBar.setStateDescription(String.format(Locale.ROOT, Language.text("%.2f 倍"), style.lineSpacing()));
        }
        paperLabel.setText(Language.text("纸张主题") + (style.paper == TextReadingStyle.CUSTOM ? " · " + TextReadingStyle.hex(paper) : ""));
        inkLabel.setText(Language.text("文字颜色") + (style.ink == TextReadingStyle.CUSTOM ? " · " + TextReadingStyle.hex(ink) : ""));
        sample.setTextSize(style.size); sample.setTypeface(Typeface.create(style.family(), Typeface.NORMAL));
        sample.setLineSpacing(0, style.lineSpacing()); sample.setTextColor(ink); sample.setBackground(ui.shape(paper, 12));
        warning.setText(Language.text("文字与纸张的对比度较低，可选择自动字色。"));
        warning.setVisibility(TextReadingStyle.contrast(paper, ink) < 4.5 ? View.VISIBLE : View.GONE);
    }
    private void customColors() {
        LinearLayout body = new LinearLayout(activity); body.setOrientation(VERTICAL); body.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(8));
        body.setFocusableInTouchMode(true); body.requestFocus();
        ScrollView scroll = new ScrollView(activity); scroll.setFillViewport(false); scroll.addView(body);
        TextView hint = ui.text(Language.text("输入 6 位颜色值；可只修改纸色或字色。"), 14, false); body.addView(hint);
        TextView paperTitle = ui.text(Language.text("纸张颜色"), 14, true); paperTitle.setPadding(0, ui.dp(12), 0, ui.dp(4)); body.addView(paperTitle);
        EditText paper = new EditText(activity); ui.field(paper); paper.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        paper.setContentDescription(Language.text("纸张颜色，六位十六进制")); paper.setText(TextReadingStyle.hex(style.paperColor(ui.surface))); body.addView(paper);
        TextView inkTitle = ui.text(Language.text("文字颜色"), 14, true); inkTitle.setPadding(0, ui.dp(12), 0, ui.dp(4)); body.addView(inkTitle);
        EditText ink = new EditText(activity); ui.field(ink); ink.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        ink.setContentDescription(Language.text("文字颜色，六位十六进制")); ink.setText(TextReadingStyle.hex(style.inkColor(ui.surface, ui.ink))); body.addView(ink);
        TextView preview = ui.text(Language.text("文字预览 · Aa 123"), 18, false); preview.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
        LayoutParams previewParams = new LayoutParams(-1, -2); previewParams.topMargin = ui.dp(12); body.addView(preview, previewParams);
        TextView contrast = ui.text("", 13, false); contrast.setTextColor(ui.error); body.addView(contrast);
        Runnable update = () -> {
            try {
                int p = TextReadingStyle.parseHex(paper.getText().toString()), i = TextReadingStyle.parseHex(ink.getText().toString());
                preview.setTextColor(i); preview.setBackground(ui.shape(p, 10));
                contrast.setText(TextReadingStyle.contrast(p, i) < 4.5 ? Language.text("文字与纸张的对比度较低。") : "");
            } catch (IllegalArgumentException ignored) { }
        };
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { update.run(); }
            @Override public void afterTextChanged(Editable editable) { }
        };
        paper.addTextChangedListener(watcher); ink.addTextChangedListener(watcher); update.run();
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(Language.text("自定义颜色")).setView(scroll)
                .setNegativeButton(Language.text("取消"), null).setPositiveButton(Language.text("应用"), null).create();
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 440);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                int p, i;
                try { p = TextReadingStyle.parseHex(paper.getText().toString()); }
                catch (IllegalArgumentException invalid) { paper.setError(Language.text(invalid.getMessage())); return; }
                try { i = TextReadingStyle.parseHex(ink.getText().toString()); }
                catch (IllegalArgumentException invalid) { ink.setError(Language.text(invalid.getMessage())); return; }
                TextReadingStyle next = style;
                if (style.paper == TextReadingStyle.CUSTOM || p != style.paperColor(ui.surface)) next = next.withCustomPaper(p);
                if (style.ink == TextReadingStyle.CUSTOM || i != style.inkColor(ui.surface, ui.ink)) next = next.withCustomInk(i);
                choose(next); dialog.dismiss();
            });
        });
        dialog.show();
    }
}
