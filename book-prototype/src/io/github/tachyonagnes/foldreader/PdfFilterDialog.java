// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.Button;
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
    public interface Apply { void save(int mode, PdfImageFilter.Settings color, PdfImageFilter.Settings gray, boolean colorChanged, boolean grayChanged); }
    private final Activity activity;
    private final ReaderUi ui;
    private final AlertDialog dialog;
    private final ReaderUi.Choices mode;
    private final LinearLayout fields;
    private final FilterSlider contrast, brightness, neutralize, sharpness;
    private final PreviewView preview;
    private final TextView previewLabel;
    private final int page;
    private final boolean global;
    private final PdfImageFilter.Settings[] drafts = new PdfImageFilter.Settings[3], resets = new PdfImageFilter.Settings[3];
    private final boolean[] changed = new boolean[3];
    private int selectedMode;
    private boolean loadingFields;
    private final ExecutorService previewWorker = Executors.newSingleThreadExecutor();
    private final AtomicInteger previewGeneration = new AtomicInteger();
    private PreparedPreview source;
    private volatile boolean closed;

    public PdfFilterDialog(Activity activity, int initialMode, PdfImageFilter.Settings color, PdfImageFilter.Settings gray,
                           PdfImageFilter.Settings resetColor, PdfImageFilter.Settings resetGray,
                           int height, int page, boolean global, Apply apply) {
        this.activity = activity; this.page = page; this.global = global; ui = new ReaderUi(activity);
        drafts[1] = color; drafts[2] = gray; resets[1] = resetColor; resets[2] = resetGray;
        selectedMode = global ? 1 : initialMode;
        LinearLayout previewPanel = new LinearLayout(activity); previewPanel.setOrientation(LinearLayout.VERTICAL);
        previewPanel.setPadding(ui.dp(24), 0, ui.dp(24), ui.dp(8));
        LinearLayout previewHeading = new LinearLayout(activity); previewHeading.setGravity(Gravity.CENTER_VERTICAL);
        previewLabel = ui.text(Language.text("正在加载第 ") + page + Language.text(" 页预览…"), 14, false);
        previewLabel.setMaxLines(2); previewLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        previewHeading.addView(previewLabel, new LinearLayout.LayoutParams(0, -2, 1));
        preview = new PreviewView(activity);
        preview.setBackground(ui.shape(ui.tonal, 12)); preview.setClipToOutline(true);
        ImageButton zoomOut = ui.icon("minus", Language.text("缩小滤镜预览")); previewHeading.addView(zoomOut);
        Button zoomLevel = ui.button("200%", false); zoomLevel.setPadding(ui.dp(8), 0, ui.dp(8), 0);
        zoomLevel.setContentDescription(Language.text("重置滤镜预览位置和放大倍数")); previewHeading.addView(zoomLevel);
        ImageButton zoomIn = ui.icon("plus", Language.text("放大滤镜预览")); previewHeading.addView(zoomIn);
        previewPanel.addView(previewHeading); previewPanel.addView(preview, new LinearLayout.LayoutParams(-1, ui.dp(180)));
        preview.changed = () -> {
            int percent = Math.round(preview.zoom() * 100); zoomLevel.setText(percent + "%");
            zoomLevel.setContentDescription(Language.text("滤镜预览放大 ") + percent + Language.text("%，点击重置位置和倍数"));
            zoomLevel.setEnabled(preview.hasSource()); zoomOut.setEnabled(preview.hasSource() && preview.zoom() > 1.001f);
            zoomIn.setEnabled(preview.hasSource() && preview.zoom() < 5.999f);
        };
        zoomOut.setOnClickListener(view -> preview.zoomBy(1 / 1.35f));
        zoomIn.setOnClickListener(view -> preview.zoomBy(1.35f)); zoomLevel.setOnClickListener(view -> preview.reset());
        preview.changed.run();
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
        text(body, global ? Language.text("分别设置彩色和灰度增强的预设参数；新打开的 PDF 默认显示原图。") : Language.text("仅用于本书 PDF，横竖屏共用。选择增强后可从全局预设开始调整。"), 13);
        ui.section(body, Language.text("滤镜"));
        mode = global ? ui.choices(new String[] {Language.text("彩色增强"), Language.text("灰度增强")}, 0) :
                ui.choices(new String[] {Language.text("原图"), Language.text("彩色增强"), Language.text("灰度增强")}, initialMode); body.addView(mode);
        fields = new LinearLayout(activity); fields.setOrientation(LinearLayout.VERTICAL); body.addView(fields);
        contrast = new FilterSlider(activity, Language.text("对比度"), 0, PdfImageFilter.MAX_ADJUSTMENT, color.contrast); fields.addView(contrast);
        brightness = new FilterSlider(activity, Language.text("亮度"), -PdfImageFilter.MAX_BRIGHTNESS, PdfImageFilter.MAX_BRIGHTNESS, color.brightness); fields.addView(brightness);
        neutralize = new FilterSlider(activity, Language.text("去偏色"), 0, PdfImageFilter.MAX_ADJUSTMENT, color.neutralize); fields.addView(neutralize);
        sharpness = new FilterSlider(activity, Language.text("清晰度"), 0, PdfImageFilter.MAX_ADJUSTMENT, color.sharpness); fields.addView(sharpness);
        text(fields, Language.text("彩色模式按浅色区域估计纸色，去偏色超过 100 可能产生反向色偏；较高清晰度可能放大噪点。"), 13);
        text(body, Language.text("左右对照页面中心；双指缩放或用按钮放大，拖动可查看其他位置。"), 13);
        dialog = new AlertDialog.Builder(activity).setTitle(global ? Language.text("PDF 滤镜预设") : Language.text("PDF 扫描滤镜")).setView(editor)
                .setNegativeButton(Language.text("取消"), null).setNeutralButton(global ? Language.text("恢复默认") : Language.text("恢复预设"), null).setPositiveButton(global ? Language.text("保存预设") : Language.text("应用"), null).create();
        dialog.setOnDismissListener(ignored -> {
            closed = true; previewGeneration.incrementAndGet(); previewWorker.shutdown(); preview.release(); source = null;
        });
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 640);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                apply.save(selectedMode, drafts[1], drafts[2], changed[1], changed[2]); dialog.dismiss();
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                if (selectedMode == 0) return;
                drafts[selectedMode] = resets[selectedMode]; changed[selectedMode] = true; loadFields(); update();
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(selectedMode != 0);
        });
        contrast.changed = this::fieldsChanged; brightness.changed = this::fieldsChanged; neutralize.changed = this::fieldsChanged; sharpness.changed = this::fieldsChanged;
        mode.setOnCheckedChangeListener((group, id) -> { selectedMode = mode.selected() + (global ? 1 : 0); loadFields(); update(); });
        loadFields();
        update(); dialog.show();
    }
    private TextView text(LinearLayout parent, String value, int size) {
        TextView view = ui.text(value, size, false); view.setPadding(0, ui.dp(8), 0, ui.dp(8)); parent.addView(view); return view;
    }
    private PdfImageFilter.Settings read() {
        return new PdfImageFilter.Settings(selectedMode, contrast.value(), brightness.value(), neutralize.value(), sharpness.value());
    }
    private void loadFields() {
        if (selectedMode == 0) return;
        loadingFields = true;
        PdfImageFilter.Settings value = drafts[selectedMode];
        contrast.set(value.contrast); brightness.set(value.brightness); neutralize.set(value.neutralize); sharpness.set(value.sharpness);
        loadingFields = false;
    }
    private void fieldsChanged() {
        if (loadingFields || selectedMode == 0) return;
        drafts[selectedMode] = read(); changed[selectedMode] = true; update();
    }
    private void update() {
        fields.setVisibility(selectedMode == 0 ? View.GONE : View.VISIBLE);
        neutralize.setVisibility(selectedMode == 1 ? View.VISIBLE : View.GONE);
        if (dialog.isShowing()) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(selectedMode != 0);
        int version = previewGeneration.incrementAndGet(); PreparedPreview data = source;
        if (data == null || closed) return;
        PdfImageFilter.Settings settings = read();
        if (!settings.enabled()) { preview.setResult(null); previewLabel.setText(Language.text("第 ") + page + Language.text(" 页 · 原图 / 滤镜效果")); return; }
        previewLabel.setText(Language.text("第 ") + page + Language.text(" 页 · 正在更新预览…"));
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
                    result = new RenderedPreview(image);
                } catch (RuntimeException | OutOfMemoryError error) { image.recycle(); throw error; }
                RenderedPreview delivered = result; result = null;
                activity.runOnUiThread(() -> {
                    if (closed || previewGeneration.get() != version || activity.isDestroyed()) { delivered.release(); return; }
                    preview.setResult(delivered); previewLabel.setText(Language.text("第 ") + page + Language.text(" 页 · 原图 / 滤镜效果"));
                });
            } catch (CancellationException cancelled) {
                if (result != null) result.release();
            } catch (RuntimeException | OutOfMemoryError error) {
                if (result != null) result.release();
                activity.runOnUiThread(() -> { if (!closed && previewGeneration.get() == version) previewLabel.setText(Language.text("第 ") + page + Language.text(" 页 · 预览暂不可用")); });
            }
        });
    }
    public boolean isOpen() { return !closed; }
    public void dismiss() { dialog.dismiss(); }
    public void setPreview(PreparedPreview value) {
        if (closed) { value.release(); return; }
        source = value; preview.setSource(value); update();
    }
    public void previewFailed() { if (!closed) previewLabel.setText(Language.text("第 ") + page + Language.text(" 页 · 预览暂不可用")); }
    public void previewUnavailable() { if (!closed) previewLabel.setText(Language.text("打开 PDF 后可预览默认设置")); }

    static final class PreparedPreview {
        final int width, height; final int[] pixels; final Bitmap image;
        PreparedPreview(Bitmap image, int[] pixels) {
            this.image = image; width = image.getWidth(); height = image.getHeight(); this.pixels = pixels;
        }
        void release() { image.recycle(); }
    }
    private static final class RenderedPreview {
        final Bitmap image;
        RenderedPreview(Bitmap image) { this.image = image; }
        void release() { image.recycle(); }
    }
    /** Called on the document worker; owns and recycles the incoming full-size bitmap. */
    static PreparedPreview preparePreview(PdfSession.Preview value, PageLayout.Settings settings, int pageIndex) {
        Bitmap raw = value.image, image = null;
        try {
            PageLayout.Bounds crop = settings.bounds(value.bounds, pageIndex);
            int left = Math.max(0, Math.min(raw.getWidth() - 1, Math.round(crop.left * raw.getWidth())));
            int top = Math.max(0, Math.min(raw.getHeight() - 1, Math.round(crop.top * raw.getHeight())));
            int right = Math.max(left + 1, Math.min(raw.getWidth(), Math.round(crop.right * raw.getWidth())));
            int bottom = Math.max(top + 1, Math.min(raw.getHeight(), Math.round(crop.bottom * raw.getHeight())));
            int width = right - left, height = bottom - top;
            float correctedWidth = width * settings.scanWidth;
            float scale = Math.min(1f, 1200f / Math.max(correctedWidth, height));
            int outW = Math.max(1, Math.round(correctedWidth * scale)), outH = Math.max(1, Math.round(height * scale));
            image = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
            new Canvas(image).drawBitmap(raw, new Rect(left, top, right, bottom), new Rect(0, 0, outW, outH), new Paint(Paint.FILTER_BITMAP_FLAG));
            int[] pixels = new int[outW * outH]; image.getPixels(pixels, 0, outW, 0, 0, outW, outH);
            PreparedPreview prepared = new PreparedPreview(image, pixels); image = null; return prepared;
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
            decrease = ui.icon("minus", label + Language.text("减少 1")); row.addView(decrease);
            seek = new SeekBar(context); seek.setMax(max - min); seek.setProgress(value - min); seek.setKeyProgressIncrement(1);
            seek.setProgressTintList(ColorStateList.valueOf(ui.primary)); seek.setProgressBackgroundTintList(ColorStateList.valueOf(ui.tonal));
            seek.setThumbTintList(ColorStateList.valueOf(ui.primary)); seek.setSplitTrack(false);
            LinearLayout.LayoutParams track = new LinearLayout.LayoutParams(0, ui.dp(48), 1); track.setMargins(ui.dp(8), 0, ui.dp(8), 0); row.addView(seek, track);
            increase = ui.icon("plus", label + Language.text("增加 1")); row.addView(increase); addView(row);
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
        private final DetailViewport viewport = new DetailViewport();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final PanZoomGesture gesture;
        private PreparedPreview original;
        private RenderedPreview result;
        Runnable changed;
        PreviewView(Context context) {
            super(context); setContentDescription(Language.text("PDF 滤镜细节预览：左侧原图，右侧滤镜效果。可拖动和双指缩放。"));
            gesture = new PanZoomGesture(this, context, new PanZoomGesture.Target() {
                @Override public void pan(float dx, float dy) {
                    if (original == null) return; float[] box = panel();
                    viewport.pan(dx, dy, original.width, original.height, box[1], box[2]); invalidate();
                }
                @Override public void zoom(float factor, float x, float y) {
                    if (original == null) return; float[] box = panel();
                    float localX = x >= getWidth() / 2f ? x - box[3] : x - box[0];
                    viewport.zoomAt(factor, localX, y - box[0], original.width, original.height, box[1], box[2]);
                    if (changed != null) changed.run(); invalidate();
                }
            });
        }
        float zoom() { return viewport.zoom(); }
        boolean hasSource() { return original != null; }
        void zoomBy(float factor) { if (original != null) { float[] box = panel(); viewport.zoomAt(factor, box[1] / 2, box[2] / 2, original.width, original.height, box[1], box[2]); if (changed != null) changed.run(); invalidate(); } }
        void reset() { viewport.reset(); if (changed != null) changed.run(); invalidate(); }
        void setSource(PreparedPreview value) { if (original != null) original.release(); original = value; setResult(null); if (changed != null) changed.run(); }
        void setResult(RenderedPreview value) { if (result != null) result.release(); result = value; invalidate(); }
        void release() { if (original != null) { original.release(); original = null; } setResult(null); }
        @Override public boolean onTouchEvent(MotionEvent event) { return gesture.touch(event); }
        private float[] panel() {
            float gap = Math.max(1, 8 * getResources().getDisplayMetrics().density);
            float column = Math.max(1, (getWidth() - gap * 3) / 2f), height = Math.max(1, getHeight() - gap * 2);
            return new float[] {gap, column, height, gap * 2 + column};
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (original == null || getWidth() < 4 || getHeight() < 4) return;
            float[] box = panel(), region = viewport.region(original.width, original.height, box[1], box[2]);
            int l = Math.max(0, Math.min(original.width - 1, (int)Math.floor(region[0]))), t = Math.max(0, Math.min(original.height - 1, (int)Math.floor(region[1])));
            int r = Math.max(l + 1, Math.min(original.width, (int)Math.ceil(region[2]))), b = Math.max(t + 1, Math.min(original.height, (int)Math.ceil(region[3])));
            Rect source = new Rect(l, t, r, b);
            android.graphics.RectF left = new android.graphics.RectF(box[0], box[0], box[0] + box[1], box[0] + box[2]);
            android.graphics.RectF right = new android.graphics.RectF(box[3], box[0], box[3] + box[1], box[0] + box[2]);
            canvas.drawBitmap(original.image, source, left, paint);
            canvas.drawBitmap(result == null ? original.image : result.image, source, right, paint);
        }
    }
}
