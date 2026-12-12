// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** A dedicated PDF scan-width editor; the single preview shows only the adjusted page. */
final class ScanAspectDialog {
    interface Apply { void save(float value); }
    private final AlertDialog dialog;
    private final PreviewView preview;
    private final TextView previewLabel, amount;
    private final SeekBar width;
    private final ImageButton less, more;
    private final int page;
    private volatile boolean closed;

    ScanAspectDialog(Activity activity, PageLayout.Settings pageSettings, PdfPageSections.Settings sections,
                     int readerWidth, int readerHeight, int windowHeight, boolean single, int page, Apply apply) {
        this.page = page;
        ReaderUi ui = new ReaderUi(activity, true);
        LinearLayout panel = new LinearLayout(activity); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(ui.dp(24), 0, ui.dp(24), ui.dp(8));
        previewLabel = ui.text(Language.text("第 ") + page + Language.text(" 页 · 正在加载…"), 14, true); panel.addView(previewLabel);
        float viewportRatio = readerWidth / (single ? 1f : 2f) / Math.max(1, readerHeight);
        float frameRatio = sections.enabled || pageSettings.ratio == 0 ? viewportRatio : pageSettings.ratio;
        preview = new PreviewView(activity, sections, frameRatio, pageSettings.scanWidth);
        preview.setBackground(ui.shape(ui.tonal, 12)); preview.setClipToOutline(true);
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(-1, ui.dp(260)); imageParams.topMargin = ui.dp(8);
        panel.addView(preview, imageParams);

        LinearLayout body = new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ui.dp(24), 0, ui.dp(24), ui.dp(12));
        ScrollView scroll = new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.addView(body);
        amount = ui.text("", 14, true); amount.setPadding(0, ui.dp(8), 0, ui.dp(4)); body.addView(amount);
        LinearLayout row = new LinearLayout(activity); row.setGravity(Gravity.CENTER_VERTICAL); body.addView(row);
        less = ui.icon("minus", Language.text("内容宽度减少 1%")); row.addView(less);
        width = new SeekBar(activity); width.setMax(100); width.setKeyProgressIncrement(1);
        width.setProgress(Math.round(pageSettings.scanWidth * 100) - 50);
        width.setProgressTintList(ColorStateList.valueOf(ui.primary)); width.setProgressBackgroundTintList(ColorStateList.valueOf(ui.tonal));
        width.setThumbTintList(ColorStateList.valueOf(ui.primary)); width.setSplitTrack(false);
        LinearLayout.LayoutParams track = new LinearLayout.LayoutParams(0, ui.dp(48), 1); track.setMargins(ui.dp(8), 0, ui.dp(8), 0); row.addView(width, track);
        more = ui.icon("plus", Language.text("内容宽度增加 1%")); row.addView(more);
        less.setOnClickListener(view -> width.setProgress(width.getProgress() - 1));
        more.setOnClickListener(view -> width.setProgress(width.getProgress() + 1));
        TextView help = ui.text(Language.text("文字太宽、太扁时向左调；100% 为原始比例。本书横竖屏共用。"), 13, false);
        help.setPadding(0, ui.dp(8), 0, ui.dp(8)); body.addView(help);
        int preferredHeight = Math.min(ui.dp(680), Math.round(windowHeight * .82f));
        PreviewEditorLayout editor = new PreviewEditorLayout(activity, panel, preview, scroll,
                preferredHeight, ui.dp(320), 2, false, ignored -> preview.invalidate());
        dialog = new AlertDialog.Builder(activity).setTitle(Language.text("扫描内容比例修正")).setView(editor)
                .setNegativeButton(Language.text("取消"), null).setNeutralButton(Language.text("重置"), null).setPositiveButton(Language.text("应用"), null).create();
        dialog.setOnDismissListener(ignored -> { closed = true; preview.release(); });
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 640);
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> width.setProgress(50));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> { apply.save(value()); dialog.dismiss(); });
        });
        width.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) { update(); }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        update(); dialog.show();
    }
    private float value() { return (width.getProgress() + 50) / 100f; }
    private void update() {
        int percent = width.getProgress() + 50;
        amount.setText(Language.text("内容宽度 · ") + percent + "%"); width.setContentDescription(Language.text("扫描内容宽度，") + percent + "%");
        if (Build.VERSION.SDK_INT >= 30) width.setStateDescription(percent + "%");
        less.setEnabled(width.getProgress() > 0); more.setEnabled(width.getProgress() < width.getMax());
        preview.scanWidth = value(); preview.invalidate();
    }
    boolean isOpen() { return !closed; }
    void dismiss() { dialog.dismiss(); }
    void setPreview(PdfSectionsDialog.PreparedPreview value) {
        if (closed) { value.image.recycle(); return; }
        preview.setImage(value); previewLabel.setText(Language.text("第 ") + page + Language.text(" 页 · 调整后预览"));
    }
    void previewFailed() { if (!closed) previewLabel.setText(Language.text("第 ") + page + Language.text(" 页 · 预览暂不可用")); }

    private static final class PreviewView extends View {
        private final PdfPageSections.Settings sections;
        private final float frameRatio;
        private Bitmap image;
        private Rect source;
        private int paper = Color.WHITE;
        private boolean filtered;
        float scanWidth;
        PreviewView(Context context, PdfPageSections.Settings sections, float frameRatio, float scanWidth) {
            super(context); this.sections = sections; this.frameRatio = frameRatio; this.scanWidth = scanWidth;
            setContentDescription(Language.text("扫描比例调整后的单页预览"));
        }
        void setImage(PdfSectionsDialog.PreparedPreview value) {
            if (image != null) image.recycle(); image = value.image; source = value.source;
            paper = value.paper; filtered = value.filtered; invalidate();
        }
        void release() { if (image != null) { image.recycle(); image = null; } }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (image == null || source == null || getWidth() < 4 || getHeight() < 4) return;
            int padding = Math.max(1, Math.round(8 * getResources().getDisplayMetrics().density));
            int availableWidth = Math.max(1, getWidth() - 2 * padding), availableHeight = Math.max(1, getHeight() - 2 * padding);
            float[] leaf = PageLayout.leaf(availableWidth, availableHeight, true, frameRatio);
            int w = Math.max(1, Math.min(availableWidth, Math.round(leaf[0]))), h = Math.max(1, Math.min(availableHeight, Math.round(leaf[1])));
            int x = (getWidth() - w) / 2, y = (getHeight() - h) / 2;
            PdfSectionPainter.draw(canvas, image, source, new Rect(x, y, x + w, y + h), sections,
                    sections.enabled || filtered ? paper : Color.WHITE, scanWidth);
        }
    }
}
