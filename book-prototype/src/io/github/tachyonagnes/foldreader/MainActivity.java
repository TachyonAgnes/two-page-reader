// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class MainActivity extends Activity {
    private static final int OPEN_PDF = 1;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicInteger generation = new AtomicInteger();
    private PdfSession session; // Only accessed on worker.
    private SpreadState state;
    private BookView book;
    private TextView title, status;
    private Button previous, next, position;
    private SharedPreferences preferences;
    private int mode; // 0 auto, 1 single, 2 dual.
    private boolean coverAlone;
    private String sourceKey = "demo";
    private String documentName = "原创示例";

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        preferences = getSharedPreferences("reader", MODE_PRIVATE);
        mode = preferences.getInt("mode", 0); coverAlone = preferences.getBoolean("cover", true);
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int ground = dark ? Color.rgb(32,37,32) : Color.rgb(233,229,221);
        int ink = dark ? Color.rgb(227,232,223) : Color.rgb(40,43,39);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(ground);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft() + dp(8), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight() + dp(8), insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout top = row();
        TextView name = new TextView(this); name.setText("折页"); name.setTextSize(22); name.setTextColor(ink); name.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(name, new LinearLayout.LayoutParams(0, dp(56), 1));
        Button open = button("打开 PDF"); open.setOnClickListener(view -> {
            Intent request = new Intent(Intent.ACTION_OPEN_DOCUMENT); request.setType("application/pdf");
            request.addCategory(Intent.CATEGORY_OPENABLE); request.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(request, OPEN_PDF);
        }); top.addView(open);
        Button demo = button("示例"); demo.setOnClickListener(view -> openDocument(null, false)); top.addView(demo); root.addView(top);
        title = new TextView(this); title.setTextSize(14); title.setTextColor(ink); title.setMaxLines(2); title.setPadding(dp(8), 0, dp(8), dp(4)); root.addView(title);
        LinearLayout options = row();
        Spinner layout = new Spinner(this); layout.setContentDescription("页面显示方式"); layout.setMinimumHeight(dp(48));
        ArrayAdapter<String> choices = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new String[] {"自动显示", "单页阅读", "双页翻书"});
        layout.setAdapter(choices); layout.setSelection(mode);
        options.addView(layout, new LinearLayout.LayoutParams(0, dp(48), 1));
        CheckBox cover = new CheckBox(this); cover.setText("封面单独"); cover.setTextSize(14); cover.setTextColor(ink); cover.setMinimumHeight(dp(48)); cover.setChecked(coverAlone);
        cover.setOnCheckedChangeListener((button, checked) -> {
            coverAlone = checked; preferences.edit().putBoolean("cover", checked).apply();
            if (state != null) { book.interrupt(); state.setCoverAlone(checked); renderCurrent(); }
        }); options.addView(cover); root.addView(options);
        layout.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int value, long id) {
                if (mode != value) { mode = value; preferences.edit().putInt("mode", mode).apply(); renderCurrent(); }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        book = new BookView(this);
        book.setListener(new BookView.Listener() {
            @Override public void onSpreadChanged() { savePosition(); renderCurrent(); }
            @Override public void onBookSizeChanged() { renderCurrent(); }
        });
        root.addView(book, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        status = new TextView(this); status.setTextSize(14); status.setTextColor(ink); status.setGravity(Gravity.CENTER); status.setPadding(dp(8), dp(4), dp(8), dp(4));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); root.addView(status);
        LinearLayout footer = row();
        previous = button("上一页"); previous.setOnClickListener(view -> book.turn(-1)); footer.addView(previous);
        position = button("—"); position.setOnClickListener(view -> jumpDialog()); footer.addView(position, new LinearLayout.LayoutParams(0, dp(52), 1));
        next = button("下一页"); next.setOnClickListener(view -> book.turn(1)); footer.addView(next); root.addView(footer);
        setContentView(root); root.requestApplyInsets();
        String lastSource = preferences.getString("source", "demo");
        openDocument("demo".equals(lastSource) ? null : Uri.parse(lastSource), true);
    }
    private LinearLayout row() {
        LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.HORIZONTAL); view.setGravity(Gravity.CENTER_VERTICAL); return view;
    }
    private Button button(String text) {
        Button view = new Button(this); view.setText(text); view.setTextSize(14); view.setAllCaps(false); view.setMinHeight(dp(48)); view.setMinimumHeight(dp(48)); return view;
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == OPEN_PDF && result == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try { getContentResolver().takePersistableUriPermission(uri, data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch (SecurityException ignored) { /* Some providers grant only this session. */ }
            openDocument(uri, true);
        }
    }
    private void openDocument(Uri uri, boolean restore) {
        savePosition(); book.interrupt(); state = null; book.setState(null); book.setPages(new HashMap<>()); book.setBusy(true);
        title.setText(uri == null ? "原创示例 · 真实 PDF" : "正在打开 PDF"); status.setText("正在准备书页…"); updateControls();
        final int token = generation.incrementAndGet();
        final String key = uri == null ? "demo" : uri.toString();
        worker.execute(() -> {
            if (generation.get() != token) return;
            File staged = null;
            try {
                if (session != null) { session.close(); session = null; }
                String name = "原创示例 · 真实 PDF";
                if (uri == null) {
                    staged = File.createTempFile("fold-demo-", ".pdf", getCacheDir());
                    DemoPdf.create(staged);
                } else {
                    try (InputStream input = getContentResolver().openInputStream(uri)) {
                        if (input == null) throw new java.io.IOException("文件不可读取");
                        staged = DocumentFiles.copy(input, getCacheDir(), () -> generation.get() == token);
                    }
                    name = "本地 PDF";
                    try (Cursor cursor = getContentResolver().query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                        if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
                    } catch (RuntimeException ignored) { }
                }
                if (generation.get() != token) return;
                session = new PdfSession(staged); staged = null;
                final int count = session.pageCount(); final String label = name;
                if (count < 1) throw new java.io.IOException("文档没有页面");
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) return;
                    sourceKey = key; documentName = label; state = new SpreadState(count, coverAlone);
                    int initial = key.equals("demo") && count > 2 ? 1 : 0;
                    if (restore && key.equals(preferences.getString("source", ""))) initial = preferences.getInt("page", initial);
                    state.jumpTo(initial); book.setState(state); title.setText(label); renderCurrent();
                });
            } catch (Exception | OutOfMemoryError error) {
                if (session != null) { session.close(); session = null; }
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) return;
                    status.setText("无法打开。请重选可访问、无密码的 PDF，或打开示例。"); title.setText("打开失败"); book.setBusy(false); updateControls();
                });
            } finally { if (staged != null) staged.delete(); }
        });
    }
    private void renderCurrent() {
        if (state == null || book == null || book.getWidth() <= 0 || book.getHeight() <= 0 || isDestroyed()) return;
        book.interrupt();
        boolean single = mode == 1 || (mode == 0 && book.getWidth() / getResources().getDisplayMetrics().density < 600);
        if (single != state.isSinglePage()) state.setSinglePage(single);
        final int width = book.rasterWidth(), height = book.rasterHeight();
        final int first = Math.max(0, (state.leftPage() < 0 ? -1 : state.leftPage()) - 2);
        final int last = Math.min(state.pageCount - 1, (state.leftPage() < 0 ? -1 : state.leftPage()) + 3);
        final int token = generation.incrementAndGet();
        book.setBusy(true); status.setText("正在准备书页…"); updateControls(); savePosition();
        worker.execute(() -> {
            if (generation.get() != token || session == null) return;
            Map<Integer, Bitmap> result = new HashMap<>();
            try {
                for (int page = first; page <= last; page++) {
                    if (generation.get() != token) { recycle(result); return; }
                    result.put(page, session.render(page, width, height));
                }
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) { recycle(result); return; }
                    book.setPages(result); book.setBusy(false);
                    status.setText(state.isSinglePage() ? "单页阅读 · 点击左右边缘翻页" : "向左拖动右页翻书 · 向右拖动左页返回");
                    updateControls();
                });
            } catch (Exception | OutOfMemoryError error) {
                recycle(result);
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) return;
                    status.setText("书页暂时无法显示。请切换显示方式重试，或打开其他 PDF。");
                    book.setBusy(true); updateControls();
                });
            }
        });
    }
    private static void recycle(Map<Integer, Bitmap> images) { for (Bitmap image : images.values()) image.recycle(); }
    private void updateControls() {
        if (previous == null) return;
        boolean ready = state != null && !book.isBusy();
        previous.setEnabled(ready && state.canTurn(-1)); next.setEnabled(ready && state.canTurn(1)); position.setEnabled(ready);
        if (state == null) { position.setText("—"); return; }
        int left = state.leftPage(), right = state.rightPage();
        String range = left < 0 ? Integer.toString(right + 1) : right < 0 ? Integer.toString(left + 1) : (left + 1) + "–" + (right + 1);
        position.setText(range + " / " + state.pageCount); position.setContentDescription("第 " + range + " 页，共 " + state.pageCount + " 页，点击跳页");
        book.setContentDescription(documentName + "，第 " + range + " 页。可向前或向后翻页。");
    }
    private void jumpDialog() {
        if (state == null) return;
        book.interrupt();
        EditText input = new EditText(this); input.setInputType(InputType.TYPE_CLASS_NUMBER); input.setHint("1–" + state.pageCount);
        new AlertDialog.Builder(this).setTitle("跳到 PDF 页码").setView(input).setNegativeButton("取消", null)
                .setPositiveButton("前往", (dialog, which) -> {
                    try { state.jumpTo(Integer.parseInt(input.getText().toString()) - 1); renderCurrent(); }
                    catch (NumberFormatException ignored) { status.setText("请输入有效页码，再点击页码按钮重试。"); }
                }).show();
    }
    private void savePosition() {
        if (state != null && preferences != null) preferences.edit().putString("source", sourceKey).putInt("page", state.focusedPage()).apply();
    }
    @Override protected void onPause() { super.onPause(); if (book != null) book.interrupt(); savePosition(); }
    @Override protected void onSaveInstanceState(Bundle bundle) { savePosition(); super.onSaveInstanceState(bundle); }
    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration); book.interrupt(); book.post(this::renderCurrent);
    }
    @Override public boolean onKeyDown(int key, KeyEvent event) {
        if (key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_UP) {
            if (event.getRepeatCount() == 0 && state != null) book.turn(key == KeyEvent.KEYCODE_VOLUME_DOWN ? 1 : -1);
            return true;
        }
        return super.onKeyDown(key, event);
    }
    @Override protected void onDestroy() {
        generation.incrementAndGet(); book.release();
        worker.execute(() -> { if (session != null) { session.close(); session = null; } }); worker.shutdown();
        super.onDestroy();
    }
}
