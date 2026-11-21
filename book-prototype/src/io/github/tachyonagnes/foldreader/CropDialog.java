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
import android.graphics.RectF;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ImageButton;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;

/** Draft settings stay in this dialog until Apply. Preview always uses the uncropped PDF page. */
public final class CropDialog {
    public interface Apply { void save(PageLayout.Settings value); }
    private final AlertDialog dialog;
    private final PreviewView preview;
    private final ReaderUi.Choices mode;
    private final ReaderUi ui;
    private final LinearLayout manualFields, ratioFields;
    private final CheckBox automaticRatio, mirrorEven;
    private final MarginSlider[] margins = new MarginSlider[4];
    private final EditText ratioWidth, ratioHeight;
    private final SeekBar scanWidth;
    private final TextView scanWidthLabel;
    private final TextView error, previewLabel;
    private final float defaultRatio;
    private final boolean sectionsEnabled;
    private final int pageIndex;
    private boolean previewMirrored;
    private int previewStatus; // 0 loading, 1 ready, 2 failed.
    private volatile boolean closed;
    private int dp(Context context, int value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }
    public CropDialog(Activity activity, PageLayout.Settings initial, int width, int height, boolean single, boolean sectionsEnabled, boolean filterEnabled,
                      String orientation, int page, Apply apply) {
        this.sectionsEnabled = sectionsEnabled; this.pageIndex = page - 1;
        defaultRatio = width / (single ? 1f : 2f) / Math.max(1, height);
        ui = new ReaderUi(activity);
        LinearLayout body = new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(activity, 24), 0, dp(activity, 24), dp(activity, 12));
        ScrollView scroll = new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.addView(body);
        text(activity, body, "本书的" + orientation + "设置，应用后生效。", 14);
        LinearLayout previewPanel = new LinearLayout(activity); previewPanel.setOrientation(LinearLayout.VERTICAL);
        previewPanel.setPadding(dp(activity, 24), 0, dp(activity, 24), dp(activity, 8));
        previewLabel = text(activity, previewPanel, "", 14);
        preview = new PreviewView(activity); preview.ratio = sectionsEnabled || initial.ratio == 0 ? defaultRatio : initial.ratio;
        preview.setBackground(ui.shape(ui.tonal, 12)); preview.setClipToOutline(true);
        previewPanel.addView(preview, new LinearLayout.LayoutParams(-1, dp(activity, 160)));
        final int preferredHeight = Math.min(dp(activity, 640), Math.round(height * .75f));
        PreviewEditorLayout editor = new PreviewEditorLayout(activity, previewPanel, preview, scroll,
                preferredHeight, dp(activity, 200), 4, vertical -> { preview.vertical = vertical; updatePreviewLabel(); preview.invalidate(); });
        ui.section(body, "裁边方式");
        mode = ui.choices(new String[] {"保留原页", "自动裁边", "手动裁边"}, initial.cropMode); body.addView(mode);
        manualFields = new LinearLayout(activity); manualFields.setOrientation(LinearLayout.VERTICAL); body.addView(manualFields);
        mirrorEven = new CheckBox(activity); mirrorEven.setText("奇偶页左右裁边镜像"); mirrorEven.setTextSize(15); mirrorEven.setTextColor(ui.ink);
        mirrorEven.setButtonTintList(ColorStateList.valueOf(ui.primary)); mirrorEven.setMinHeight(dp(activity, 48)); mirrorEven.setChecked(initial.mirrorEven); manualFields.addView(mirrorEven);
        text(activity, manualFields, "按奇数页设置左右裁边，开启后偶数页互换左右；顶部和底部不变。", 13);
        String[] labels = {"左侧", "顶部", "右侧", "底部"};
        float[] values = {initial.left, initial.top, initial.right, initial.bottom};
        for (int i = 0; i < 4; i++) {
            margins[i] = new MarginSlider(activity, labels[i], values[i]);
            manualFields.addView(margins[i]);
        }
        text(activity, manualFields, "拖动滑杆实时预览；两侧按钮每次微调 0.1%。范围 0–40%，应用于本书所有页。", 13);
        text(activity, body, "自动裁边保留可见页码与边缘标记；请用预览核对。", 13);
        if (filterEnabled) text(activity, body, "此处显示裁边原图；阅读时仍会应用所选 PDF 滤镜。", 13);
        ui.section(body, "页面比例");
        automaticRatio = new CheckBox(activity); automaticRatio.setText("跟随屏幕比例"); automaticRatio.setTextSize(15); automaticRatio.setTextColor(ui.ink);
        automaticRatio.setButtonTintList(android.content.res.ColorStateList.valueOf(ui.primary));
        automaticRatio.setMinHeight(dp(activity, 48)); automaticRatio.setChecked(initial.ratio == 0); body.addView(automaticRatio);
        text(activity, body, (single ? "整屏单页" : "左右各占半屏") + " · 当前单页 " + String.format(Locale.ROOT, "%.1f : %d", width / (single ? 1f : 2f), height), 13);
        ratioFields = pair(activity, body);
        ratioWidth = field(activity, cell(activity, ratioFields, false), "自定义 · 宽", initial.ratio == 0 ? defaultRatio : initial.ratio);
        ratioHeight = field(activity, cell(activity, ratioFields, true), "自定义 · 高", 1);
        text(activity, body, "页面比例改变书页外框；下方扫描比例可修正文字宽高。原 PDF 不变。", 13);
        ui.section(body, "扫描内容比例修正");
        scanWidthLabel = text(activity, body, "", 14);
        LinearLayout scanRow = new LinearLayout(activity); scanRow.setGravity(Gravity.CENTER_VERTICAL); body.addView(scanRow);
        ImageButton scanLess = ui.icon("minus", "内容宽度减少 1%"); scanRow.addView(scanLess);
        scanWidth = new SeekBar(activity); scanWidth.setMax(100); scanWidth.setProgress(Math.round(initial.scanWidth * 100) - 50);
        scanWidth.setProgressTintList(ColorStateList.valueOf(ui.primary)); scanWidth.setProgressBackgroundTintList(ColorStateList.valueOf(ui.tonal));
        scanWidth.setThumbTintList(ColorStateList.valueOf(ui.primary)); scanWidth.setSplitTrack(false); scanWidth.setKeyProgressIncrement(1);
        LinearLayout.LayoutParams scanTrack = new LinearLayout.LayoutParams(0, ui.dp(48), 1); scanTrack.setMargins(ui.dp(8), 0, ui.dp(8), 0); scanRow.addView(scanWidth, scanTrack);
        ImageButton scanMore = ui.icon("plus", "内容宽度增加 1%"); scanRow.addView(scanMore);
        scanLess.setOnClickListener(view -> scanWidth.setProgress(scanWidth.getProgress() - 1));
        scanMore.setOnClickListener(view -> scanWidth.setProgress(scanWidth.getProgress() + 1));
        text(activity, body, "100% 保持原样；文字看起来太扁太宽时向左调整。用于本书全部页面，横竖屏共用。", 13);
        if (sectionsEnabled) text(activity, body, "页眉页脚分离已开启：阅读页暂时跟随屏幕比例，自定义比例将在关闭分离后恢复。", 13);
        error = text(activity, body, "", 14); error.setTextColor(ui.error); error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        dialog = new AlertDialog.Builder(activity).setTitle("裁边与比例").setView(editor)
                .setNegativeButton("取消", null).setNeutralButton("重置", null).setPositiveButton("应用", null).create();
        dialog.setOnDismissListener(ignored -> { closed = true; preview.release(); });
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 640);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                try { PageLayout.Settings settings = read(); apply.save(settings); dialog.dismiss(); }
                catch (IllegalArgumentException invalid) { error.setText(invalid.getMessage()); error.setVisibility(View.VISIBLE); }
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                mode.select(1); automaticRatio.setChecked(true); mirrorEven.setChecked(true);
                for (MarginSlider margin : margins) margin.seek.setProgress(0); scanWidth.setProgress(50); update();
            });
        });
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { update(); }
            @Override public void afterTextChanged(Editable editable) { }
        };
        for (MarginSlider margin : margins) margin.changed = this::update;
        ratioWidth.addTextChangedListener(watcher); ratioHeight.addTextChangedListener(watcher);
        automaticRatio.setOnCheckedChangeListener((button, checked) -> update());
        mirrorEven.setOnCheckedChangeListener((button, checked) -> update());
        mode.setOnCheckedChangeListener((group, id) -> update());
        scanWidth.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) { update(); }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        update(); dialog.show();
    }
    private TextView text(Activity activity, LinearLayout body, String value, int size) {
        TextView view = ui.text(value, size, false); view.setPadding(0, dp(activity, 8), 0, dp(activity, 8)); body.addView(view); return view;
    }
    private LinearLayout pair(Activity activity, LinearLayout parent) {
        LinearLayout row = new LinearLayout(activity); row.setOrientation(LinearLayout.HORIZONTAL); parent.addView(row); return row;
    }
    private LinearLayout cell(Activity activity, LinearLayout row, boolean trailing) {
        LinearLayout cell = new LinearLayout(activity); cell.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1); if (trailing) params.leftMargin = dp(activity, 12);
        row.addView(cell, params); return cell;
    }
    private EditText field(Activity activity, LinearLayout body, String label, float value) {
        text(activity, body, label, 14);
        EditText field = new EditText(activity); field.setContentDescription(label); field.setSingleLine(true);
        ui.field(field); field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        field.setText(new java.text.DecimalFormat("0.####", java.text.DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value)); body.addView(field); return field;
    }
    private float number(EditText field) {
        try {
            float value = Float.parseFloat(field.getText().toString().trim().replace(',', '.'));
            if (!Float.isFinite(value)) throw new NumberFormatException(); return value;
        } catch (NumberFormatException error) { throw new IllegalArgumentException("请填写有效数字"); }
    }
    /** Native SeekBar provides dragging, keyboard adjustment and accessibility actions. */
    private final class MarginSlider extends LinearLayout {
        final SeekBar seek;
        final ImageButton decrease, increase;
        final TextView value;
        final String label;
        Runnable changed;
        MarginSlider(Context context, String label, float initial) {
            super(context); this.label = label; setOrientation(VERTICAL); setPadding(0, ui.dp(8), 0, 0);
            LinearLayout heading = new LinearLayout(context); heading.setGravity(Gravity.CENTER_VERTICAL);
            heading.addView(ui.text(label, 14, true), new LinearLayout.LayoutParams(0, -2, 1));
            value = ui.text("", 14, false); value.setFontFeatureSettings("tnum"); heading.addView(value); addView(heading);
            LinearLayout row = new LinearLayout(context); row.setGravity(Gravity.CENTER_VERTICAL);
            decrease = ui.icon("minus", label + "裁边减少 0.1%"); row.addView(decrease);
            seek = new SeekBar(context); seek.setMax(400); seek.setProgress(Math.round(initial * 1000)); seek.setKeyProgressIncrement(1);
            seek.setProgressTintList(ColorStateList.valueOf(ui.primary)); seek.setProgressBackgroundTintList(ColorStateList.valueOf(ui.tonal));
            seek.setThumbTintList(ColorStateList.valueOf(ui.primary)); seek.setSplitTrack(false);
            LinearLayout.LayoutParams track = new LinearLayout.LayoutParams(0, ui.dp(48), 1); track.setMargins(ui.dp(8), 0, ui.dp(8), 0);
            row.addView(seek, track);
            increase = ui.icon("plus", label + "裁边增加 0.1%"); row.addView(increase); addView(row);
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
            String percent = String.format(Locale.getDefault(), "%.1f%%", seek.getProgress() / 10f);
            value.setText(percent);
            seek.setContentDescription(label + "裁边，" + percent);
            if (Build.VERSION.SDK_INT >= 30) seek.setStateDescription("裁去 " + percent);
            decrease.setEnabled(seek.getProgress() > 0); increase.setEnabled(seek.getProgress() < seek.getMax());
        }
    }
    private PageLayout.Settings read() {
        float ratio = 0;
        if (!automaticRatio.isChecked()) {
            float w = number(ratioWidth), h = number(ratioHeight);
            if (w <= 0 || h <= 0) throw new IllegalArgumentException("比例宽、高都必须大于 0"); ratio = w / h;
        }
        float[] edges = new float[4];
        // Hidden sliders may still hold a draft. Only the active mode can affect the result.
        if (mode.selected() == 2) for (int i = 0; i < 4; i++) edges[i] = margins[i].fraction();
        return new PageLayout.Settings(mode.selected(), ratio, edges[0], edges[1], edges[2], edges[3], mirrorEven.isChecked()).withScanWidth((scanWidth.getProgress() + 50) / 100f);
    }
    private void update() {
        manualFields.setVisibility(mode.selected() == 2 ? View.VISIBLE : View.GONE);
        ratioFields.setVisibility(automaticRatio.isChecked() ? View.GONE : View.VISIBLE);
        ratioWidth.setEnabled(!automaticRatio.isChecked()); ratioHeight.setEnabled(!automaticRatio.isChecked());
        try {
            PageLayout.Settings value = read(); preview.crop = value.bounds(preview.detected, pageIndex);
            preview.scanWidth = value.scanWidth;
            int percent = scanWidth.getProgress() + 50;
            scanWidthLabel.setText("内容宽度 · " + percent + "%"); scanWidth.setContentDescription("扫描内容宽度，" + percent + "%");
            if (Build.VERSION.SDK_INT >= 30) scanWidth.setStateDescription(percent + "%");
            previewMirrored = PageLayout.mirrored(value.cropMode, value.mirrorEven, pageIndex);
            preview.ratio = sectionsEnabled || value.ratio == 0 ? defaultRatio : value.ratio; preview.invalidate(); error.setText(""); error.setVisibility(View.GONE);
        } catch (IllegalArgumentException invalid) { error.setText(invalid.getMessage()); error.setVisibility(View.VISIBLE); }
        updatePreviewLabel();
    }
    private void updatePreviewLabel() {
        if (previewStatus == 3) { previewLabel.setText("打开 PDF 后可预览默认设置"); return; }
        String page = "第 " + (pageIndex + 1) + " 页 · " + ((pageIndex & 1) == 0 ? "奇数页" : "偶数页") + (previewMirrored ? "（镜像）" : "");
        String detail = previewStatus == 0 ? "预览加载中…" : previewStatus == 2 ? "预览暂不可用" :
                preview.vertical ? "上：原页　下：裁边及比例修正" : "左：原页　右：裁边及比例修正";
        String label = page + "\n" + detail + (sectionsEnabled && previewStatus == 1 ? "（不显示分离）" : "");
        if (!label.contentEquals(previewLabel.getText())) {
            previewLabel.setText(label);
            preview.setContentDescription(page + (preview.vertical ? "，裁边预览：上方框内内容保留，下方显示裁后单页" :
                    "，裁边预览：左侧框内内容保留，右侧显示裁后单页"));
        }
    }
    public boolean isOpen() { return !closed; }
    public void dismiss() { dialog.dismiss(); }
    public void setPreview(PdfSession.Preview value) {
        if (closed) { value.image.recycle(); return; }
        preview.image = value.image; preview.detected = value.bounds;
        previewStatus = 1; update();
    }
    public void previewFailed() { if (!closed) { previewStatus = 2; updatePreviewLabel(); } }
    public void previewUnavailable() { if (!closed) { previewStatus = 3; updatePreviewLabel(); } }
    private static final class PreviewView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Bitmap image;
        PageLayout.Bounds detected = PageLayout.FULL, crop = PageLayout.FULL;
        float ratio, scanWidth = 1f;
        boolean vertical;
        PreviewView(Context context) { super(context); setContentDescription("裁边预览：左侧框内内容保留，右侧显示裁后单页"); }
        void release() { if (image != null) { image.recycle(); image = null; } }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (image == null || getWidth() < 4 || getHeight() < 4) return;
            float[] slots = PreviewLayout.slots(getWidth(), getHeight(), 8 * getResources().getDisplayMetrics().density, vertical);
            float beforeWidth = slots[2] - slots[0], beforeHeight = slots[3] - slots[1];
            float scale = Math.min(beforeWidth / image.getWidth(), beforeHeight / image.getHeight());
            float w = image.getWidth() * scale, h = image.getHeight() * scale;
            float x = slots[0] + (beforeWidth - w) / 2, y = slots[1] + (beforeHeight - h) / 2;
            RectF full = new RectF(x, y, x + w, y + h);
            paint.setColor(Color.WHITE); paint.setStyle(Paint.Style.FILL); canvas.drawBitmap(image, null, full, paint);
            RectF box = new RectF(x + crop.left * w, y + crop.top * h, x + crop.right * w, y + crop.bottom * h);
            paint.setColor(0x66303C33);
            canvas.drawRect(x, y, x + w, box.top, paint); canvas.drawRect(x, box.bottom, x + w, y + h, paint);
            canvas.drawRect(x, box.top, box.left, box.bottom, paint); canvas.drawRect(box.right, box.top, x + w, box.bottom, paint);
            paint.setColor(0xff335E49); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2 * getResources().getDisplayMetrics().density); canvas.drawRect(box, paint); paint.setStyle(Paint.Style.FILL);
            float afterWidth = slots[6] - slots[4], afterHeight = slots[7] - slots[5];
            float[] leaf = PageLayout.leaf(afterWidth, afterHeight, true, ratio);
            float centerX = (slots[4] + slots[6]) / 2, centerY = (slots[5] + slots[7]) / 2;
            RectF target = new RectF(centerX - leaf[0] / 2, centerY - leaf[1] / 2, centerX + leaf[0] / 2, centerY + leaf[1] / 2);
            paint.setColor(Color.WHITE); canvas.drawRect(target, paint);
            Rect src = new Rect(Math.round(crop.left * image.getWidth()), Math.round(crop.top * image.getHeight()),
                    Math.round(crop.right * image.getWidth()), Math.round(crop.bottom * image.getHeight()));
            float fit = Math.min(target.width() / Math.max(1, src.width() * scanWidth), target.height() / Math.max(1, src.height()));
            RectF result = new RectF(target.centerX() - src.width() * scanWidth * fit / 2, target.centerY() - src.height() * fit / 2,
                    target.centerX() + src.width() * scanWidth * fit / 2, target.centerY() + src.height() * fit / 2);
            canvas.drawBitmap(image, src, result, paint);
        }
    }
}
