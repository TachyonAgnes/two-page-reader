// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.util.Locale;

/** Draft settings stay in this dialog until Apply. Preview always uses the uncropped PDF page. */
public final class CropDialog {
    public interface Apply { void save(PageLayout.Settings value); }
    private final AlertDialog dialog;
    private final PreviewView preview;
    private final Spinner mode;
    private final CheckBox automaticRatio;
    private final EditText[] margins = new EditText[4];
    private final EditText ratioWidth, ratioHeight;
    private final TextView error, previewLabel;
    private final float defaultRatio;
    private volatile boolean closed;
    private int dp(Context context, int value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }
    public CropDialog(Activity activity, PageLayout.Settings initial, int width, int height, boolean single,
                      String orientation, int page, Apply apply) {
        defaultRatio = width / (single ? 1f : 2f) / Math.max(1, height);
        LinearLayout body = new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(activity, 16), 0, dp(activity, 16), 0);
        ScrollView scroll = new ScrollView(activity); scroll.addView(body);
        text(activity, body, "仅保存到本书的" + orientation + "设置；另一方向单独保存。\n当前阅读区域 " + width + " × " + height + " px，单页 " +
                String.format(Locale.ROOT, "%.1f : %d", width / (single ? 1f : 2f), height) + "。", 14);
        previewLabel = text(activity, body, "正在加载第 " + page + " 页预览…", 14);
        preview = new PreviewView(activity); preview.ratio = initial.ratio == 0 ? defaultRatio : initial.ratio;
        body.addView(preview, new LinearLayout.LayoutParams(-1, dp(activity, 220)));
        text(activity, body, "裁边方式", 16);
        mode = new Spinner(activity); mode.setContentDescription("裁边方式"); mode.setMinimumHeight(dp(activity, 48));
        mode.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, new String[] {"保留原页", "自动裁白边", "手动裁边"}));
        body.addView(mode); mode.setSelection(initial.cropMode);
        String[] labels = {"左侧裁去 %", "顶部裁去 %", "右侧裁去 %", "底部裁去 %"};
        float[] values = {initial.left, initial.top, initial.right, initial.bottom};
        for (int i = 0; i < 4; i++) margins[i] = field(activity, body, labels[i], values[i] * 100);
        text(activity, body, "自动检测保留页码与边缘标记，并留少量安全边。每页分别检测；手动值应用本书所有页（每边 0–40%），请核对预览。", 14);
        automaticRatio = new CheckBox(activity); automaticRatio.setText(single ? "单页比例跟随整个阅读区域" : "单页比例跟随屏幕宽度的一半 × 高度");
        automaticRatio.setMinHeight(dp(activity, 48)); automaticRatio.setChecked(initial.ratio == 0); body.addView(automaticRatio);
        ratioWidth = field(activity, body, "自定义单页比例 · 宽", initial.ratio == 0 ? defaultRatio : initial.ratio);
        ratioHeight = field(activity, body, "自定义单页比例 · 高", 1);
        text(activity, body, "按裁后内容等比例完整显示。比例不匹配时保留空白，不拉伸或强行切掉正文。只改变阅读显示，不修改 PDF。", 14);
        error = text(activity, body, "", 14); error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        dialog = new AlertDialog.Builder(activity).setTitle("裁边与比例 · " + orientation).setView(scroll)
                .setNegativeButton("取消", null).setNeutralButton("恢复默认", null).setPositiveButton("应用并阅读", null).create();
        dialog.setOnDismissListener(ignored -> { closed = true; preview.release(); });
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                try { PageLayout.Settings settings = read(); apply.save(settings); dialog.dismiss(); }
                catch (IllegalArgumentException invalid) { error.setText(invalid.getMessage()); }
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                mode.setSelection(1); automaticRatio.setChecked(true);
                for (EditText margin : margins) margin.setText("0"); update();
            });
        });
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { update(); }
            @Override public void afterTextChanged(Editable editable) { }
        };
        for (EditText margin : margins) margin.addTextChangedListener(watcher);
        ratioWidth.addTextChangedListener(watcher); ratioHeight.addTextChangedListener(watcher);
        automaticRatio.setOnCheckedChangeListener((button, checked) -> update());
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { update(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        update(); dialog.show();
    }
    private TextView text(Activity activity, LinearLayout body, String value, int size) {
        TextView view = new TextView(activity); view.setText(value); view.setTextSize(size); view.setPadding(0, dp(activity, 8), 0, dp(activity, 4)); body.addView(view); return view;
    }
    private EditText field(Activity activity, LinearLayout body, String label, float value) {
        text(activity, body, label, 14);
        EditText field = new EditText(activity); field.setContentDescription(label); field.setSingleLine(true);
        field.setMinHeight(dp(activity, 48)); field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        field.setText(String.format(Locale.ROOT, "%.4f", value)); body.addView(field); return field;
    }
    private float number(EditText field) {
        try {
            float value = Float.parseFloat(field.getText().toString().trim().replace(',', '.'));
            if (!Float.isFinite(value)) throw new NumberFormatException(); return value;
        } catch (NumberFormatException error) { throw new IllegalArgumentException("请填写有效数字"); }
    }
    private PageLayout.Settings read() {
        float ratio = 0;
        if (!automaticRatio.isChecked()) {
            float w = number(ratioWidth), h = number(ratioHeight);
            if (w <= 0 || h <= 0) throw new IllegalArgumentException("比例宽、高都必须大于 0"); ratio = w / h;
        }
        float[] edges = new float[4];
        // Disabled manual fields may still hold a draft. Only the active mode can affect the result.
        if (mode.getSelectedItemPosition() == 2) for (int i = 0; i < 4; i++) edges[i] = number(margins[i]) / 100;
        return new PageLayout.Settings(mode.getSelectedItemPosition(), ratio, edges[0], edges[1], edges[2], edges[3]);
    }
    private void update() {
        for (EditText margin : margins) margin.setEnabled(mode.getSelectedItemPosition() == 2);
        ratioWidth.setEnabled(!automaticRatio.isChecked()); ratioHeight.setEnabled(!automaticRatio.isChecked());
        try {
            PageLayout.Settings value = read(); preview.crop = value.bounds(preview.detected);
            preview.ratio = value.ratio == 0 ? defaultRatio : value.ratio; preview.invalidate(); error.setText("");
        } catch (IllegalArgumentException invalid) { error.setText(invalid.getMessage()); }
    }
    public boolean isOpen() { return !closed; }
    public void dismiss() { dialog.dismiss(); }
    public void setPreview(PdfSession.Preview value) {
        if (closed) { value.image.recycle(); return; }
        preview.image = value.image; preview.detected = value.bounds;
        previewLabel.setText("左：原页与保留框　右：裁后单页效果"); update();
    }
    public void previewFailed() { if (!closed) previewLabel.setText("预览暂不可用，可取消后重新打开"); }
    private static final class PreviewView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Bitmap image;
        PageLayout.Bounds detected = PageLayout.FULL, crop = PageLayout.FULL;
        float ratio;
        PreviewView(Context context) { super(context); setContentDescription("裁边预览：左侧框内内容保留，右侧显示裁后单页"); }
        void release() { if (image != null) { image.recycle(); image = null; } }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); if (image == null) return;
            float half = getWidth() / 2f, gap = 8 * getResources().getDisplayMetrics().density;
            float scale = Math.min((half - gap) / image.getWidth(), getHeight() / (float) image.getHeight());
            float w = image.getWidth() * scale, h = image.getHeight() * scale, x = (half - gap - w) / 2, y = (getHeight() - h) / 2;
            RectF full = new RectF(x, y, x + w, y + h);
            paint.setColor(Color.WHITE); paint.setStyle(Paint.Style.FILL); canvas.drawBitmap(image, null, full, paint);
            RectF box = new RectF(x + crop.left * w, y + crop.top * h, x + crop.right * w, y + crop.bottom * h);
            paint.setColor(0x66C43725);
            canvas.drawRect(x, y, x + w, box.top, paint); canvas.drawRect(x, box.bottom, x + w, y + h, paint);
            canvas.drawRect(x, box.top, box.left, box.bottom, paint); canvas.drawRect(box.right, box.top, x + w, box.bottom, paint);
            paint.setColor(0xffB73524); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2); canvas.drawRect(box, paint); paint.setStyle(Paint.Style.FILL);
            float[] leaf = PageLayout.leaf(half - gap, getHeight(), true, ratio);
            RectF target = new RectF(half + gap + (half - gap - leaf[0]) / 2, (getHeight() - leaf[1]) / 2,
                    half + gap + (half - gap + leaf[0]) / 2, (getHeight() + leaf[1]) / 2);
            paint.setColor(Color.WHITE); canvas.drawRect(target, paint);
            Rect src = new Rect(Math.round(crop.left * image.getWidth()), Math.round(crop.top * image.getHeight()),
                    Math.round(crop.right * image.getWidth()), Math.round(crop.bottom * image.getHeight()));
            float fit = Math.min(target.width() / Math.max(1, src.width()), target.height() / Math.max(1, src.height()));
            RectF result = new RectF(target.centerX() - src.width() * fit / 2, target.centerY() - src.height() * fit / 2,
                    target.centerX() + src.width() * fit / 2, target.centerY() + src.height() * fit / 2);
            canvas.drawBitmap(image, src, result, paint);
        }
    }
}
