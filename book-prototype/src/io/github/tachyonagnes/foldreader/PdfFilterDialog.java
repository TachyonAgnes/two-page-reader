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
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;

/** PDF-only draft editor; preview adjustments run on a dedicated background worker. */
public final class PdfFilterDialog {
    public interface Apply { void save(PdfImageFilter.Settings settings); }
    private final Activity activity;
    private final ReaderUi ui;
    private final AlertDialog dialog;
    private final ReaderUi.Choices mode;
    private final LinearLayout fields;
    private final FilterSlider contrast, brightness, neutralize, sharpness;
    private final PreviewView preview;
    private final TextView previewLabel;
    private final PdfPageSections.Settings sections;
    private final int page;
    private final ExecutorService previewWorker = Executors.newSingleThreadExecutor();
    private final AtomicInteger previewGeneration = new AtomicInteger();
    private PreparedPreview source;
    private volatile boolean closed;

    public PdfFilterDialog(Activity activity, PdfImageFilter.Settings initial, PageLayout.Settings crop,
                           PdfPageSections.Settings sections, int width, int height, boolean single, int page, Apply apply) {
        this.activity = activity; this.sections = sections; this.page = page; ui = new ReaderUi(activity);
        float viewportRatio = width / (single ? 1f : 2f) / Math.max(1, height);
        LinearLayout previewPanel = new LinearLayout(activity); previewPanel.setOrientation(LinearLayout.VERTICAL);
        previewPanel.setPadding(ui.dp(24), 0, ui.dp(24), ui.dp(8));
        previewLabel = text(previewPanel, "正在加载第 " + page + " 页预览…", 14);
        preview = new PreviewView(activity, viewportRatio, crop.ratio, sections);
        preview.setBackground(ui.shape(ui.tonal, 12)); preview.setClipToOutline(true);
        previewPanel.addView(preview, new LinearLayout.LayoutParams(-1, ui.dp(180)));
        LinearLayout body = new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ui.dp(24), 0, ui.dp(24), ui.dp(12));
        ScrollView scroll = new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.addView(body);
        int preferredHeight = Math.min(ui.dp(640), Math.round(height * .78f));
        LinearLayout editor = new LinearLayout(activity) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int available = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED ? preferredHeight :
                        Math.min(preferredHeight, MeasureSpec.getSize(heightSpec));
                preview.getLayoutParams().height = Math.min(ui.dp(220), Math.max(1, available / 3));
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(available, MeasureSpec.EXACTLY));
            }
        };
        editor.setOrientation(LinearLayout.VERTICAL); editor.addView(previewPanel); editor.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        text(body, "仅用于本书 PDF，横竖屏共用；只改变阅读显示，不修改原文件。", 13);
        ui.section(body, "滤镜");
        mode = ui.choices(new String[] {"原图", "彩色增强", "灰度增强"}, initial.mode); body.addView(mode);
        fields = new LinearLayout(activity); fields.setOrientation(LinearLayout.VERTICAL); body.addView(fields);
        contrast = new FilterSlider(activity, "对比度", 0, 100, initial.contrast); fields.addView(contrast);
        brightness = new FilterSlider(activity, "亮度", -40, 40, initial.brightness); fields.addView(brightness);
        neutralize = new FilterSlider(activity, "去偏色", 0, 100, initial.neutralize); fields.addView(neutralize);
        sharpness = new FilterSlider(activity, "清晰度", 0, 100, initial.sharpness); fields.addView(sharpness);
        text(fields, "彩色模式按本页浅色区域估计纸色；清晰度使用轻度锐化，过高可能放大噪点。", 13);
        text(body, "预览左侧为原图，右侧为滤镜效果；页眉页脚分离和补色会同步展示。", 13);
        dialog = new AlertDialog.Builder(activity).setTitle("PDF 扫描滤镜").setView(editor)
                .setNegativeButton("取消", null).setNeutralButton("重置", null).setPositiveButton("应用", null).create();
        dialog.setOnDismissListener(ignored -> {
            closed = true; previewGeneration.incrementAndGet(); previewWorker.shutdown(); preview.release(); source = null;
        });
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 640);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> { apply.save(read()); dialog.dismiss(); });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                PdfImageFilter.Settings defaults = PdfImageFilter.defaults();
                mode.select(defaults.mode); contrast.set(defaults.contrast); brightness.set(defaults.brightness);
                neutralize.set(defaults.neutralize); sharpness.set(defaults.sharpness); update();
            });
        });
        contrast.changed = this::update; brightness.changed = this::update; neutralize.changed = this::update; sharpness.changed = this::update;
        mode.setOnCheckedChangeListener((group, id) -> update());
        update(); dialog.show();
    }
    private TextView text(LinearLayout parent, String value, int size) {
        TextView view = ui.text(value, size, false); view.setPadding(0, ui.dp(8), 0, ui.dp(8)); parent.addView(view); return view;
    }
    private PdfImageFilter.Settings read() {
        return new PdfImageFilter.Settings(mode.selected(), contrast.value(), brightness.value(), neutralize.value(), sharpness.value());
    }
    private void update() {
        fields.setVisibility(mode.selected() == 0 ? View.GONE : View.VISIBLE);
        neutralize.setVisibility(mode.selected() == 1 ? View.VISIBLE : View.GONE);
        int version = previewGeneration.incrementAndGet(); PreparedPreview data = source;
        if (data == null || closed) return;
        PdfImageFilter.Settings settings = read();
        if (!settings.enabled()) { preview.setResult(null); previewLabel.setText("第 " + page + " 页 · 原图 / 滤镜效果"); return; }
        previewLabel.setText("第 " + page + " 页 · 正在更新预览…");
        previewWorker.execute(() -> {
            if (closed || previewGeneration.get() != version) return;
            RenderedPreview result = null;
            try {
                int[] pixels = data.pixels.clone();
                PdfImageFilter.apply(pixels, data.width, data.height, settings, () -> !closed && previewGeneration.get() == version);
                if (closed || previewGeneration.get() != version) return;
                Bitmap image = Bitmap.createBitmap(data.width, data.height, Bitmap.Config.ARGB_8888);
                try {
                    image.setPixels(pixels, 0, data.width, 0, 0, data.width, data.height);
                    Rect full = new Rect(0, 0, data.width, data.height); int paper = PdfSectionPainter.sampleBackground(image, full);
                    PdfSectionPainter.InkRows ink = sections.enabled && sections.strong ? PdfSectionPainter.scanInk(image, full, paper) : null;
                    result = new RenderedPreview(image, paper, ink);
                } catch (RuntimeException | OutOfMemoryError error) { image.recycle(); throw error; }
                RenderedPreview delivered = result; result = null;
                activity.runOnUiThread(() -> {
                    if (closed || previewGeneration.get() != version || activity.isDestroyed()) { delivered.release(); return; }
                    preview.setResult(delivered); previewLabel.setText("第 " + page + " 页 · 原图 / 滤镜效果");
                });
            } catch (CancellationException cancelled) {
                if (result != null) result.release();
            } catch (RuntimeException | OutOfMemoryError error) {
                if (result != null) result.release();
                activity.runOnUiThread(() -> { if (!closed && previewGeneration.get() == version) previewLabel.setText("第 " + page + " 页 · 预览暂不可用"); });
            }
        });
    }
    public boolean isOpen() { return !closed; }
    public void dismiss() { dialog.dismiss(); }
    public void setPreview(PreparedPreview value) {
        if (closed) { value.release(); return; }
        source = value; preview.setSource(value); update();
    }
    public void previewFailed() { if (!closed) previewLabel.setText("第 " + page + " 页 · 预览暂不可用"); }

    static final class PreparedPreview {
        final int width, height; final int[] pixels; final Bitmap image; final int paper; final PdfSectionPainter.InkRows ink;
        PreparedPreview(Bitmap image, int[] pixels, int paper, PdfSectionPainter.InkRows ink) {
            this.image = image; width = image.getWidth(); height = image.getHeight(); this.pixels = pixels; this.paper = paper; this.ink = ink;
        }
        void release() { image.recycle(); }
    }
    private static final class RenderedPreview {
        final Bitmap image; final int paper; final PdfSectionPainter.InkRows ink;
        RenderedPreview(Bitmap image, int paper, PdfSectionPainter.InkRows ink) { this.image = image; this.paper = paper; this.ink = ink; }
        void release() { image.recycle(); }
    }
    /** Called on the document worker; owns and recycles the incoming full-size bitmap. */
    static PreparedPreview preparePreview(PdfSession.Preview value, PageLayout.Settings settings, int pageIndex, PdfPageSections.Settings sections) {
        Bitmap raw = value.image, image = null;
        try {
            PageLayout.Bounds crop = settings.bounds(value.bounds, pageIndex);
            int left = Math.max(0, Math.min(raw.getWidth() - 1, Math.round(crop.left * raw.getWidth())));
            int top = Math.max(0, Math.min(raw.getHeight() - 1, Math.round(crop.top * raw.getHeight())));
            int right = Math.max(left + 1, Math.min(raw.getWidth(), Math.round(crop.right * raw.getWidth())));
            int bottom = Math.max(top + 1, Math.min(raw.getHeight(), Math.round(crop.bottom * raw.getHeight())));
            int width = right - left, height = bottom - top;
            float scale = Math.min(1f, 640f / Math.max(width, height));
            int outW = Math.max(1, Math.round(width * scale)), outH = Math.max(1, Math.round(height * scale));
            image = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
            new Canvas(image).drawBitmap(raw, new Rect(left, top, right, bottom), new Rect(0, 0, outW, outH), new Paint(Paint.FILTER_BITMAP_FLAG));
            int[] pixels = new int[outW * outH]; image.getPixels(pixels, 0, outW, 0, 0, outW, outH);
            Rect full = new Rect(0, 0, outW, outH); int paper = PdfSectionPainter.sampleBackground(image, full);
            PdfSectionPainter.InkRows ink = sections.enabled && sections.strong ? PdfSectionPainter.scanInk(image, full, paper) : null;
            PreparedPreview prepared = new PreparedPreview(image, pixels, paper, ink); image = null; return prepared;
        } finally { raw.recycle(); if (image != null) image.recycle(); }
    }

    private final class FilterSlider extends LinearLayout {
        final SeekBar seek; final ImageButton decrease, increase; final TextView current; final String label; final int min;
        Runnable changed;
        FilterSlider(Context context, String label, int min, int max, int value) {
            super(context); this.label = label; this.min = min; setOrientation(VERTICAL); setPadding(0, ui.dp(8), 0, 0);
            LinearLayout heading = new LinearLayout(context); heading.setGravity(Gravity.CENTER_VERTICAL);
            heading.addView(ui.text(label, 14, true), new LinearLayout.LayoutParams(0, -2, 1));
            current = ui.text("", 14, false); current.setFontFeatureSettings("tnum"); heading.addView(current); addView(heading);
            LinearLayout row = new LinearLayout(context); row.setGravity(Gravity.CENTER_VERTICAL);
            decrease = ui.icon("minus", label + "减少 1"); row.addView(decrease);
            seek = new SeekBar(context); seek.setMax(max - min); seek.setProgress(value - min); seek.setKeyProgressIncrement(1);
            seek.setProgressTintList(ColorStateList.valueOf(ui.primary)); seek.setProgressBackgroundTintList(ColorStateList.valueOf(ui.tonal));
            seek.setThumbTintList(ColorStateList.valueOf(ui.primary)); seek.setSplitTrack(false);
            LinearLayout.LayoutParams track = new LinearLayout.LayoutParams(0, ui.dp(48), 1); track.setMargins(ui.dp(8), 0, ui.dp(8), 0); row.addView(seek, track);
            increase = ui.icon("plus", label + "增加 1"); row.addView(increase); addView(row);
            decrease.setOnClickListener(view -> seek.setProgress(seek.getProgress() - 1));
            increase.setOnClickListener(view -> seek.setProgress(seek.getProgress() + 1));
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) { refresh(); if (changed != null) changed.run(); }
                @Override public void onStartTrackingTouch(SeekBar bar) { }
                @Override public void onStopTrackingTouch(SeekBar bar) { }
            });
            refresh();
        }
        int value() { return seek.getProgress() + min; }
        void set(int value) { seek.setProgress(value - min); }
        void refresh() {
            String number = Integer.toString(value()); current.setText(number); seek.setContentDescription(label + "，" + number);
            if (Build.VERSION.SDK_INT >= 30) seek.setStateDescription(number);
            decrease.setEnabled(seek.getProgress() > 0); increase.setEnabled(seek.getProgress() < seek.getMax());
        }
    }

    private static final class PreviewView extends View {
        private final float viewportRatio, customRatio;
        private final PdfPageSections.Settings sections;
        private PreparedPreview original;
        private RenderedPreview result;
        PreviewView(Context context, float viewportRatio, float customRatio, PdfPageSections.Settings sections) {
            super(context); this.viewportRatio = viewportRatio; this.customRatio = customRatio; this.sections = sections;
            setContentDescription("PDF 滤镜预览：左侧原图，右侧滤镜效果");
        }
        void setSource(PreparedPreview value) { if (original != null) original.release(); original = value; setResult(null); }
        void setResult(RenderedPreview value) { if (result != null) result.release(); result = value; invalidate(); }
        void release() { if (original != null) { original.release(); original = null; } setResult(null); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (original == null || getWidth() < 4 || getHeight() < 4) return;
            int gap = Math.max(1, Math.round(8 * getResources().getDisplayMetrics().density));
            int column = Math.max(1, (getWidth() - gap * 3) / 2), availableHeight = Math.max(1, getHeight() - gap * 2);
            float ratio = sections.enabled || customRatio == 0 ? viewportRatio : customRatio;
            float[] leaf = PageLayout.leaf(column, availableHeight, true, ratio);
            int outW = Math.max(1, Math.min(column, Math.round(leaf[0]))), outH = Math.max(1, Math.min(availableHeight, Math.round(leaf[1])));
            int beforeX = gap + (column - outW) / 2, afterX = gap * 2 + column + (column - outW) / 2, y = gap + (availableHeight - outH) / 2;
            Rect source = new Rect(0, 0, original.width, original.height);
            PdfSectionPainter.draw(canvas, original.image, source, new Rect(beforeX, y, beforeX + outW, y + outH), sections,
                    sections.enabled ? original.paper : Color.WHITE, original.ink);
            PdfSectionPainter.draw(canvas, result == null ? original.image : result.image, source, new Rect(afterX, y, afterX + outW, y + outH), sections,
                    sections.enabled || result != null ? (result == null ? original.paper : result.paper) : Color.WHITE,
                    result == null ? original.ink : result.ink);
        }
    }
}
