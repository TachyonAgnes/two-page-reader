// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;

/** PDF-only draft editor: preview the already-selected crop before applying anything. */
public final class PdfSectionsDialog {
    public interface Apply { void save(PdfPageSections.Settings settings); }
    private final ReaderUi ui;
    private final AlertDialog dialog;
    private final CheckBox enabled;
    private final LinearLayout fields;
    private final SectionSlider header, footer, headerTrim, footerTrim;
    private final PreviewView preview;
    private final TextView previewLabel;
    private final int page;
    private int previewStatus; // 0 loading, 1 ready, 2 failed.
    private volatile boolean closed;

    public PdfSectionsDialog(Activity activity, PdfPageSections.Settings initial, PageLayout.Settings cropSettings,
                             int width, int height, boolean single, String orientation, int page, Apply apply) {
        ui = new ReaderUi(activity); this.page = page;
        float viewportRatio = width / (single ? 1f : 2f) / Math.max(1, height);
        LinearLayout previewPanel = new LinearLayout(activity); previewPanel.setOrientation(LinearLayout.VERTICAL);
        previewPanel.setPadding(ui.dp(24), 0, ui.dp(24), ui.dp(8));
        previewLabel = text(activity, previewPanel, Language.text("正在加载第 ") + page + Language.text(" 页预览…"), 14);
        preview = new PreviewView(activity, viewportRatio, cropSettings.ratio, cropSettings.scanWidth, ui.primary);
        preview.setBackground(ui.shape(ui.tonal, 12)); preview.setClipToOutline(true);
        previewPanel.addView(preview, new LinearLayout.LayoutParams(-1, ui.dp(180)));
        LinearLayout body = new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ui.dp(24), 0, ui.dp(24), ui.dp(12));
        ScrollView scroll = new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.addView(body);
        int preferredHeight = Math.min(ui.dp(640), Math.round(height * .78f));
        PreviewEditorLayout editor = new PreviewEditorLayout(activity, previewPanel, preview, scroll, preferredHeight,
                ui.dp(220), 3, vertical -> { preview.vertical = vertical; updatePreviewLabel(); preview.invalidate(); });
        text(activity, body, Language.text("仅用于本书 PDF · ") + orientation + Language.text("设置，应用后生效。"), 13);
        enabled = new CheckBox(activity); enabled.setText(Language.text("启用页眉页脚分离")); enabled.setTextSize(15); enabled.setTextColor(ui.ink);
        enabled.setButtonTintList(ColorStateList.valueOf(ui.primary)); enabled.setMinHeight(ui.dp(48)); enabled.setChecked(initial.enabled); body.addView(enabled);
        fields = new LinearLayout(activity); fields.setOrientation(LinearLayout.VERTICAL); body.addView(fields);
        text(activity, fields, Language.text("绿色线为切分位置；橙色线为手动裁去的边界。"), 13);
        header = new SectionSlider(activity, Language.text("页眉高度"), Language.text("从顶部计算"), initial.header, 400); fields.addView(header);
        headerTrim = new SectionSlider(activity, Language.text("页眉顶部裁去"), Language.text("占页眉高度"), initial.headerTrim, 1000); fields.addView(headerTrim);
        footer = new SectionSlider(activity, Language.text("页脚高度"), Language.text("从底部计算"), initial.footer, 400); fields.addView(footer);
        footerTrim = new SectionSlider(activity, Language.text("页脚底部裁去"), Language.text("占页脚高度"), initial.footerTrim, 1000); fields.addView(footerTrim);
        text(activity, fields, Language.text("裁去比例由你决定：0% 保留整段，100% 裁去整段。请核对预览，避免裁到文字。"), 13);
        text(activity, fields, Language.text("空出的区域使用本页边缘取样的底色；渐变或图片背景可能出现色差。"), 13);
        text(activity, fields, Language.text("启用时书页临时跟随屏幕比例，自定义页面比例在关闭后恢复。请同时核对封面。"), 13);
        dialog = new AlertDialog.Builder(activity).setTitle(Language.text("PDF 页眉与页脚")).setView(editor)
                .setNegativeButton(Language.text("取消"), null).setNeutralButton(Language.text("重置"), null).setPositiveButton(Language.text("应用"), null).create();
        dialog.setOnDismissListener(ignored -> { closed = true; preview.release(); });
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 640);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> { apply.save(read()); dialog.dismiss(); });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                enabled.setChecked(false); header.seek.setProgress(100); footer.seek.setProgress(100);
                headerTrim.seek.setProgress(0); footerTrim.seek.setProgress(0); update();
            });
        });
        header.changed = this::update; footer.changed = this::update; headerTrim.changed = this::update; footerTrim.changed = this::update;
        enabled.setOnCheckedChangeListener((button, checked) -> update());
        update(); dialog.show();
    }
    private TextView text(Activity activity, LinearLayout parent, String value, int size) {
        TextView view = ui.text(value, size, false); view.setPadding(0, ui.dp(8), 0, ui.dp(8)); parent.addView(view); return view;
    }
    private PdfPageSections.Settings read() { return new PdfPageSections.Settings(enabled.isChecked(), header.fraction(), footer.fraction(), headerTrim.fraction(), footerTrim.fraction()); }
    private void update() {
        fields.setVisibility(enabled.isChecked() ? View.VISIBLE : View.GONE);
        preview.sections = read(); preview.invalidate();
    }
    public boolean isOpen() { return !closed; }
    public void dismiss() { dialog.dismiss(); }
    static final class PreparedPreview {
        final Bitmap image; final Rect source; final int paper; final boolean filtered;
        PreparedPreview(Bitmap image, Rect source, int paper, boolean filtered) {
            this.image = image; this.source = source; this.paper = paper; this.filtered = filtered;
        }
    }
    /** Called on the PDF worker so filtering never blocks slider interaction. */
    static PreparedPreview preparePreview(PdfSession.Preview value, PageLayout.Settings settings, int pageIndex, PdfImageFilter.Settings filter) {
        Bitmap image = value.image; PageLayout.Bounds crop = settings.bounds(value.bounds, pageIndex);
        int left = Math.max(0, Math.min(image.getWidth() - 1, Math.round(crop.left * image.getWidth())));
        int top = Math.max(0, Math.min(image.getHeight() - 1, Math.round(crop.top * image.getHeight())));
        int right = Math.max(left + 1, Math.min(image.getWidth(), Math.round(crop.right * image.getWidth())));
        int bottom = Math.max(top + 1, Math.min(image.getHeight(), Math.round(crop.bottom * image.getHeight())));
        Rect source = new Rect(left, top, right, bottom); PdfFilterPainter.apply(image, source, filter);
        int paper = PdfSectionPainter.sampleBackground(image, source);
        return new PreparedPreview(image, source, paper, filter.enabled());
    }
    public void setPreview(PreparedPreview value) {
        if (closed) { value.image.recycle(); return; }
        preview.setImage(value);
        previewStatus = 1; updatePreviewLabel();
    }
    public void previewFailed() { if (!closed) { previewStatus = 2; updatePreviewLabel(); } }
    public void previewUnavailable() { if (!closed) { previewStatus = 3; updatePreviewLabel(); } }
    private void updatePreviewLabel() {
        if (previewStatus == 3) { previewLabel.setText(Language.text("打开 PDF 后可预览默认设置")); return; }
        String text = previewStatus == 0 ? Language.text("正在加载第 ") + page + Language.text(" 页预览…") : previewStatus == 2 ? Language.text("预览暂不可用，可取消后重新打开") :
                preview.vertical ? Language.text("上：切分线　下：调整后") : Language.text("左：切分线　右：调整后");
        if (!text.contentEquals(previewLabel.getText())) previewLabel.setText(text);
        preview.setContentDescription(preview.vertical ? Language.text("PDF 页眉页脚预览：上方绿色线为切分位置，下方为调整后的单页") :
                Language.text("PDF 页眉页脚预览：左侧绿色线为切分位置，右侧为调整后的单页"));
    }

    private final class SectionSlider extends LinearLayout {
        final SeekBar seek;
        final ImageButton decrease, increase;
        final TextView value;
        final String label, origin;
        Runnable changed;
        SectionSlider(Context context, String label, String origin, float initial, int maximum) {
            super(context); this.label = label; this.origin = origin; setOrientation(VERTICAL); setPadding(0, ui.dp(8), 0, 0);
            LinearLayout heading = new LinearLayout(context); heading.setGravity(Gravity.CENTER_VERTICAL);
            heading.addView(ui.text(label + " · " + origin, 14, true), new LinearLayout.LayoutParams(0, -2, 1));
            value = ui.text("", 14, false); value.setFontFeatureSettings("tnum"); heading.addView(value); addView(heading);
            LinearLayout row = new LinearLayout(context); row.setGravity(Gravity.CENTER_VERTICAL);
            decrease = ui.icon("minus", label + Language.text("减少 0.1%")); row.addView(decrease);
            seek = new SeekBar(context); seek.setMax(maximum); seek.setProgress(Math.round(initial * 1000)); seek.setKeyProgressIncrement(1);
            seek.setProgressTintList(ColorStateList.valueOf(ui.primary)); seek.setProgressBackgroundTintList(ColorStateList.valueOf(ui.tonal));
            seek.setThumbTintList(ColorStateList.valueOf(ui.primary)); seek.setSplitTrack(false);
            LinearLayout.LayoutParams track = new LinearLayout.LayoutParams(0, ui.dp(48), 1); track.setMargins(ui.dp(8), 0, ui.dp(8), 0); row.addView(seek, track);
            increase = ui.icon("plus", label + Language.text("增加 0.1%")); row.addView(increase); addView(row);
            decrease.setOnClickListener(view -> seek.setProgress(seek.getProgress() - 1));
            increase.setOnClickListener(view -> seek.setProgress(seek.getProgress() + 1));
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) { refresh(); if (changed != null) changed.run(); }
                @Override public void onStartTrackingTouch(SeekBar bar) { }
                @Override public void onStopTrackingTouch(SeekBar bar) { }
            });
            refresh();
        }
        float fraction() { return seek.getProgress() / 1000f; }
        private void refresh() {
            String percent = String.format(Locale.getDefault(), "%.1f%%", seek.getProgress() / 10f); value.setText(percent);
            seek.setContentDescription(label + "，" + origin + "，" + percent);
            if (Build.VERSION.SDK_INT >= 30) seek.setStateDescription(percent);
            decrease.setEnabled(seek.getProgress() > 0); increase.setEnabled(seek.getProgress() < seek.getMax());
        }
    }
    private static final class PreviewView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final float viewportRatio, customRatio, scanWidth;
        private final int accent;
        private Bitmap image;
        private Rect source;
        private int paper = Color.WHITE;
        private boolean filtered;
        private boolean vertical;
        private PdfPageSections.Settings sections = PdfPageSections.defaults();
        PreviewView(Context context, float viewportRatio, float customRatio, float scanWidth, int accent) {
            super(context); this.viewportRatio = viewportRatio; this.customRatio = customRatio; this.scanWidth = scanWidth; this.accent = accent;
            setContentDescription(Language.text("PDF 页眉页脚预览：左侧绿色线为切分位置，右侧为调整后的单页"));
        }
        void setImage(PreparedPreview value) {
            if (image != null) image.recycle(); image = value.image;
            source = value.source; paper = value.paper; filtered = value.filtered; invalidate();
        }
        void release() { if (image != null) { image.recycle(); image = null; } }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (image == null || source == null || getWidth() < 4 || getHeight() < 4) return;
            float[] slots = PreviewLayout.slots(getWidth(), getHeight(), 8 * getResources().getDisplayMetrics().density, vertical);
            int beforeWidth = Math.max(1, Math.round(slots[2] - slots[0])), beforeHeight = Math.max(1, Math.round(slots[3] - slots[1]));
            PdfPageSections.Plan original = PdfPageSections.plan(Math.max(1, Math.round(source.width() * scanWidth)), source.height(), beforeWidth, beforeHeight, PdfPageSections.defaults());
            int originalX = Math.round(slots[0]) + original.left, originalY = Math.round(slots[1]) + (beforeHeight - original.height) / 2;
            Rect before = new Rect(originalX, originalY, originalX + original.width, originalY + original.height);
            paint.setColor(Color.WHITE); paint.setStyle(Paint.Style.FILL); canvas.drawBitmap(image, source, before, paint);
            if (sections.enabled) {
                float h = before.height(), top = before.top + h * sections.header, bottom = before.bottom - h * sections.footer;
                paint.setColor(accent); paint.setStrokeWidth(Math.max(1, 2 * getResources().getDisplayMetrics().density));
                canvas.drawLine(before.left, top, before.right, top, paint); canvas.drawLine(before.left, bottom, before.right, bottom, paint);
                paint.setColor(0xffba712c);
                if (sections.headerTrim > 0) canvas.drawLine(before.left, before.top + h * sections.header * sections.headerTrim, before.right, before.top + h * sections.header * sections.headerTrim, paint);
                if (sections.footerTrim > 0) canvas.drawLine(before.left, before.bottom - h * sections.footer * sections.footerTrim, before.right, before.bottom - h * sections.footer * sections.footerTrim, paint);
            }
            float ratio = sections.enabled || customRatio == 0 ? viewportRatio : customRatio;
            int afterWidth = Math.max(1, Math.round(slots[6] - slots[4])), afterHeight = Math.max(1, Math.round(slots[7] - slots[5]));
            float[] leaf = PageLayout.leaf(afterWidth, afterHeight, true, ratio);
            int outW = Math.max(1, Math.min(afterWidth, Math.round(leaf[0]))), outH = Math.max(1, Math.min(afterHeight, Math.round(leaf[1])));
            int outX = Math.round(slots[4]) + (afterWidth - outW) / 2, outY = Math.round(slots[5]) + (afterHeight - outH) / 2;
            PdfSectionPainter.draw(canvas, image, source, new Rect(outX, outY, outX + outW, outY + outH), sections, sections.enabled || filtered ? paper : Color.WHITE, scanWidth);
        }
    }
}
