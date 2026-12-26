// SPDX-License-Identifier: GPL-3.0-or-later
// Recent/library/folder organization and filters follow MJ PDF's Home screen concepts.
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Local bookshelf for the independent reader prototype; source documents remain untouched. */
public final class LibraryActivity extends Activity {
    static final String EXTRA_URI = "book_uri", EXTRA_DEMO = "open_demo";
    private static final int PICK_FILES = 10, PICK_FOLDER = 11;
    private static final ExecutorService IMPORTS = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor coverWorker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(32));
    private final Set<String> coverPending = new HashSet<>();
    private final Set<String> coverFailed = new HashSet<>();
    private final LruCache<String, Bitmap> covers = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };
    private final Runnable libraryChanged = () -> runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) { coverFailed.clear(); refresh(); } });
    private final Runnable redrawCovers = () -> { if (!isFinishing() && !isDestroyed() && this.adapter != null) this.adapter.notifyDataSetChanged(); };
    private ReaderUi ui;
    private LibraryStore store;
    private LibraryFiles files;
    private EditText search;
    private TextView empty, count, importStatus;
    private LinearLayout importRow;
    private Button importAction;
    private Button filterButton, formatButton, sortButton, folderBack;
    private DocumentFormat formatFilter;
    private ReaderUi.Choices tabs;
    private ListView list;
    private BookAdapter adapter;
    private int tab, importRequest;
    private boolean byName, screenEnglish, resumed;
    private Intent externalImport;
    private String importedToOpen;
    private LibraryCatalog.Filter filter = LibraryCatalog.Filter.ALL;
    private String folderKey, folderTitle;
    private final List<Row> rows = new ArrayList<>();

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        screenEnglish = getSharedPreferences("reader", MODE_PRIVATE).getBoolean("ui.english", false);
        Language.setEnglish(screenEnglish);
        ui = new ReaderUi(this);
        store = new LibraryStore(getSharedPreferences("library", MODE_PRIVATE)); files = new LibraryFiles(getFilesDir());
        android.content.SharedPreferences old = getSharedPreferences("reader", MODE_PRIVATE);
        store.migrateLegacy(old.getString("source", "demo"), old.getInt("page", 0));
        byName = getSharedPreferences("library-ui", MODE_PRIVATE).getBoolean("sortName", false);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(ui.ground);
        root.setFocusableInTouchMode(true);
        LinearLayout heading = row();
        TextView title = ui.text(Language.text("书库"), 27, true); heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Button language = ui.textAction(screenEnglish ? "中文" : "English");
        language.setContentDescription(screenEnglish ? "切换到中文" : "Switch to English");
        language.setOnClickListener(view -> {
            getSharedPreferences("reader", MODE_PRIVATE).edit().putBoolean("ui.english", !screenEnglish).apply();
            recreate();
        });
        heading.addView(language);
        Button add = ui.button(Language.text("添加"), true);
        ui.setInlineIcon(add, "plus", 17);
        add.setOnClickListener(this::addMenu);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-2, -2);
        addParams.leftMargin = dp(8);
        heading.addView(add, addParams); root.addView(heading);
        LinearLayout searchRow = row(); LinearLayout.LayoutParams searchRowParams = new LinearLayout.LayoutParams(-1, -2); searchRowParams.topMargin = dp(10); root.addView(searchRow, searchRowParams);
        search = new EditText(this); ui.field(search); search.setHint(Language.text("搜索书名")); search.setContentDescription(Language.text("搜索书库")); search.setSingleLine(true);
        ui.setButtonIcon(search, "magnify"); search.setCompoundDrawablePadding(dp(8));
        search.setTextSize(15);
        searchRow.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        sortButton = ui.textAction(""); ui.setButtonIcon(sortButton, "sort"); LinearLayout.LayoutParams sortParams = new LinearLayout.LayoutParams(-2, -2); sortParams.leftMargin = dp(8); searchRow.addView(sortButton, sortParams);
        sortButton.setOnClickListener(view -> { byName = !byName; getSharedPreferences("library-ui", MODE_PRIVATE).edit().putBoolean("sortName", byName).apply(); refresh(); });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { refresh(); }
            @Override public void afterTextChanged(Editable text) { }
        });
        tabs = ui.categoryChoices(new String[] {Language.text("最近"), Language.text("书库"), Language.text("文件夹")}, 0); LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(-1, -2); tabParams.topMargin = dp(12); root.addView(tabs, tabParams);
        tabs.setOnCheckedChangeListener((group, id) -> { tab = tabs.selected(); folderKey = null; folderTitle = null; refresh(); });
        LinearLayout tools = row(); LinearLayout.LayoutParams toolParams = new LinearLayout.LayoutParams(-1, -2); toolParams.topMargin = dp(6); root.addView(tools, toolParams);
        filterButton = ui.textAction(Language.text("全部")); ui.setMenuIndicator(filterButton); filterButton.setOnClickListener(this::filterMenu); tools.addView(filterButton);
        formatButton = ui.textAction(Language.text("文档格式")); ui.setMenuIndicator(formatButton);
        formatButton.setOnClickListener(this::formatMenu);
        LinearLayout.LayoutParams formatParams = new LinearLayout.LayoutParams(-2, -2);
        formatParams.leftMargin = dp(6); tools.addView(formatButton, formatParams);
        folderBack = ui.textAction(Language.text("返回文件夹")); folderBack.setOnClickListener(view -> { folderKey = null; folderTitle = null; refresh(); }); tools.addView(folderBack);
        count = ui.text("", 13, false); count.setGravity(Gravity.END | Gravity.CENTER_VERTICAL); tools.addView(count, new LinearLayout.LayoutParams(0, -2, 1));
        count.setSingleLine(true); count.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        importRow = row();
        importStatus = ui.text("", 13, false);
        importStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        importRow.addView(importStatus, new LinearLayout.LayoutParams(0, -2, 1));
        importAction = ui.button("", false);
        LinearLayout.LayoutParams importActionParams = new LinearLayout.LayoutParams(-2, -2);
        importActionParams.leftMargin = dp(8);
        importRow.addView(importAction, importActionParams);
        importRow.setVisibility(View.GONE);
        root.addView(importRow);
        FrameLayout listArea = new FrameLayout(this); root.addView(listArea, new LinearLayout.LayoutParams(-1, 0, 1));
        list = new ListView(this);
        list.setDivider(new ColorDrawable(ui.rule)); list.setDividerHeight(Math.max(1, dp(.7f))); list.setVerticalScrollBarEnabled(true); list.setClipToPadding(false); list.setPadding(0, dp(4), 0, dp(8));
        adapter = new BookAdapter(); list.setAdapter(adapter); listArea.addView(list, new FrameLayout.LayoutParams(-1, -1));
        empty = ui.text("", 15, false); empty.setGravity(Gravity.CENTER); empty.setPadding(dp(20), dp(20), dp(20), dp(20));
        listArea.addView(empty, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        list.setOnItemClickListener((parent, view, position, id) -> {
            Row selected = rows.get(position);
            if (selected.book != null) open(selected.book.uri, false);
            else { folderKey = selected.folderKey; folderTitle = selected.folderTitle; refresh(); }
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            Row selected = rows.get(position); if (selected.book == null) return false; bookMenu(view, selected.book); return true;
        });
        setContentView(root); configureInsets(root); refresh();
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        if (saved == null) {
            importExternalBook(getIntent());
        } else {
            importedToOpen = saved.getString("library.importedToOpen");
            importExternalBook(saved.getParcelable("library.externalImport"));
        }
    }
    private LinearLayout row() { LinearLayout result = new LinearLayout(this); result.setGravity(Gravity.CENTER_VERTICAL); return result; }
    private void configureInsets(LinearLayout root) {
        getWindow().setStatusBarColor(ui.ground); getWindow().setNavigationBarColor(ui.ground);
        boolean light = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false); WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(light ? flags : 0, flags); controller.show(WindowInsets.Type.systemBars());
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (light) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); l = safe.left; t = safe.top; r = safe.right; b = safe.bottom;
            } else { l = insets.getSystemWindowInsetLeft(); t = insets.getSystemWindowInsetTop(); r = insets.getSystemWindowInsetRight(); b = insets.getSystemWindowInsetBottom(); }
            root.setPadding(dp(16) + l, dp(12) + t, dp(16) + r, dp(8) + b); return insets;
        }); root.requestApplyInsets();
    }
    @Override protected void onStart() { super.onStart(); LibraryStore.listen(libraryChanged); refresh(); }
    @Override protected void onResume() {
        super.onResume();
        if (screenEnglish != getSharedPreferences("reader", MODE_PRIVATE).getBoolean("ui.english", false)) {
            recreate();
            return;
        }
        resumed = true;
        openPendingBook();
    }
    @Override protected void onPause() {
        resumed = false;
        super.onPause();
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        importExternalBook(intent);
    }
    @Override protected void onSaveInstanceState(Bundle saved) {
        super.onSaveInstanceState(saved);
        saved.putParcelable("library.externalImport", externalImport);
        saved.putString("library.importedToOpen", importedToOpen);
    }
    @Override protected void onStop() { LibraryStore.unlisten(libraryChanged); super.onStop(); }
    @Override protected void onDestroy() { LibraryStore.unlisten(libraryChanged); handler.removeCallbacks(redrawCovers); coverWorker.shutdownNow(); super.onDestroy(); }
    @Override public void onBackPressed() {
        if (tab == 2 && folderKey != null) handleBack(); else super.onBackPressed();
    }
    private void handleBack() { if (tab == 2 && folderKey != null) { folderKey = null; folderTitle = null; refresh(); } else finish(); }
    private void addMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor); menu.getMenu().add(Language.text("选择书籍文件")); menu.getMenu().add(Language.text("用其他文件管理器选择")); menu.getMenu().add(Language.text("添加书籍文件夹")); menu.getMenu().add(Language.text("打开翻书示例"));
        menu.setOnMenuItemClickListener(item -> {
            if (item.getTitle().equals(Language.text("选择书籍文件")) || item.getTitle().equals(Language.text("用其他文件管理器选择"))) {
                boolean alternative = item.getTitle().equals(Language.text("用其他文件管理器选择"));
                Intent intent = new Intent(alternative ? Intent.ACTION_GET_CONTENT : Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true); intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if (!alternative) intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                try { startActivityForResult(alternative ? Intent.createChooser(intent, Language.text("选择文件管理器")) : intent, PICK_FILES); }
                catch (android.content.ActivityNotFoundException unavailable) { Toast.makeText(this, Language.text("没有可用的文件管理器，请尝试其他方式。"), Toast.LENGTH_LONG).show(); }
            } else if (item.getTitle().equals(Language.text("添加书籍文件夹"))) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                startActivityForResult(intent, PICK_FOLDER);
            } else open(null, true);
            return true;
        }); menu.show();
    }
    private void formatMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        DocumentFormat[] formats = {null, DocumentFormat.PDF, DocumentFormat.EPUB, DocumentFormat.MARKDOWN, DocumentFormat.TEXT};
        for (int i = 0; i < formats.length; i++) {
            String label = formats[i] == null ? Language.text("所有格式") : formats[i].label();
            menu.getMenu().add(1, i, i, label).setCheckable(true).setChecked(formats[i] == formatFilter);
        }
        menu.setOnMenuItemClickListener(item -> {
            formatFilter = formats[item.getItemId()]; formatButton.setText(formatFilter == null ? Language.text("文档格式") : Language.text("格式 · ") + formatFilter.label()); refresh(); return true;
        });
        menu.show();
    }
    private void filterMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        String[] labels = {Language.text("全部"), Language.text("收藏"), Language.text("想读"), Language.text("在读"), Language.text("搁置"), Language.text("已读"), Language.text("弃读")};
        LibraryCatalog.Filter[] values = {LibraryCatalog.Filter.ALL, LibraryCatalog.Filter.FAVORITE, LibraryCatalog.Filter.TO_READ,
                LibraryCatalog.Filter.READING, LibraryCatalog.Filter.ON_HOLD, LibraryCatalog.Filter.COMPLETED, LibraryCatalog.Filter.ABANDONED};
        for (int i = 0; i < labels.length; i++) menu.getMenu().add(0, i, i, labels[i]);
        menu.setOnMenuItemClickListener(item -> { filter = values[item.getItemId()]; filterButton.setText(labels[item.getItemId()]); refresh(); return true; }); menu.show();
    }
    private void open(String uri, boolean demo) {
        externalImport = null;
        importedToOpen = null;
        Intent intent = new Intent(this, MainActivity.class); if (demo) intent.putExtra(EXTRA_DEMO, true); else intent.putExtra(EXTRA_URI, uri); startActivity(intent);
    }
    private void refresh() {
        if (adapter == null) return;
        String query = search == null ? "" : search.getText().toString(); List<LibraryStore.Book> books = store.all(); rows.clear();
        if (tab == 2 && folderKey == null) {
            Map<String, Row> groups = new LinkedHashMap<>();
            for (LibraryStore.Book book : LibraryCatalog.select(books, LibraryCatalog.Filter.ALL, query, true, null)) {
                Row group = groups.get(book.folderKey);
                if (group == null) { group = new Row(book.folderKey, book.folderTitle); groups.put(book.folderKey, group); }
                group.count++;
            }
            rows.addAll(groups.values()); rows.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.folderTitle, b.folderTitle));
        } else {
            LibraryCatalog.Filter selected = tab == 0 ? LibraryCatalog.Filter.RECENT : tab == 1 ? filter : LibraryCatalog.Filter.ALL;
            List<LibraryStore.Book> selectedBooks = LibraryCatalog.select(books, selected, query, byName, tab == 2 ? folderKey : null);
            for (LibraryStore.Book book : selectedBooks) {
                if (tab != 2 && formatFilter != null && store.format(book.uri) != formatFilter) continue;
                rows.add(new Row(book));
            }
        }
        filterButton.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        formatButton.setVisibility(tab != 2 ? View.VISIBLE : View.GONE);
        folderBack.setVisibility(tab == 2 && folderKey != null ? View.VISIBLE : View.GONE);
        folderBack.setText(Language.text("返回文件夹"));
        sortButton.setText(byName ? Language.text("按书名") : Language.text("按最近")); sortButton.setContentDescription(byName ? Language.text("按书名排序，点击切换") : Language.text("按最近打开排序，点击切换"));
        count.setText((tab == 2 && folderKey != null && folderTitle != null ? (folderKey.isEmpty() ? Language.text("单独添加") : folderTitle) + " · " : "") + rows.size() + (tab == 2 && folderKey == null ? Language.text(" 个文件夹") : Language.text(" 本")));
        boolean noMatches = !query.trim().isEmpty() || (tab == 1 && filter != LibraryCatalog.Filter.ALL) || (tab != 2 && formatFilter != null);
        empty.setText(noMatches ? Language.text("没有找到符合条件的书。") : tab == 0 ? Language.text("还没有最近阅读。\n点击右上角添加书籍。") : tab == 2 && folderKey != null ? Language.text("此文件夹暂无书籍。") : tab == 2 ? Language.text("还没有文件夹。\n可以从右上角添加。") : Language.text("书库还是空的。\n点击右上角添加书籍文件或文件夹。"));
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE); list.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data); if (result != RESULT_OK || data == null) return;
        if (request == PICK_FOLDER && data.getData() != null) {
            Uri tree = data.getData();
            if (!takeReadPermission(tree)) { Toast.makeText(this, Language.text("该文件夹无法保留访问权限，请尝试选择文件。"), Toast.LENGTH_LONG).show(); return; }
            importFolder(tree); return;
        }
        if (request != PICK_FILES) return;
        LinkedHashSet<Uri> unique = new LinkedHashSet<>(); ClipData clip = data.getClipData();
        if (clip != null) for (int i = 0; i < clip.getItemCount(); i++) if (clip.getItemAt(i).getUri() != null) unique.add(clip.getItemAt(i).getUri());
        if (data.getData() != null) unique.add(data.getData()); if (unique.isEmpty()) return;
        List<Selected> chosen = new ArrayList<>(); for (Uri uri : unique) chosen.add(new Selected(uri, takeReadPermission(uri)));
        importFiles(chosen, null);
    }
    private void importExternalBook(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return;
        Uri uri = intent.getData();
        if (uri == null || !ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()) || TextUtils.isEmpty(uri.getAuthority())) {
            beginImport(Language.text("无法打开此文档，请重新选择书籍或打开示例。"));
            return;
        }
        Intent pending = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, intent.getType());
        importFiles(Collections.singletonList(new Selected(uri, takeReadPermission(uri))), pending);
    }
    private boolean takeReadPermission(Uri uri) {
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); return true; }
        catch (SecurityException | IllegalArgumentException unavailable) { return false; }
    }
    private static final class Selected { final Uri uri; final boolean persisted; Selected(Uri uri, boolean persisted) { this.uri = uri; this.persisted = persisted; } }
    private int beginImport(String message) {
        externalImport = null;
        importedToOpen = null;
        importStatus.setText(message);
        importAction.setVisibility(View.GONE);
        importAction.setOnClickListener(null);
        importRow.setVisibility(View.VISIBLE);
        return ++importRequest;
    }
    private void importFiles(List<Selected> chosen, Intent openRequest) {
        filter = LibraryCatalog.Filter.ALL; filterButton.setText(Language.text("全部")); tabs.select(1);
        int request = beginImport(Language.text("正在添加文件…"));
        externalImport = openRequest;
        String requestedType = openRequest == null ? null : openRequest.getType();
        WeakReference<LibraryActivity> view = new WeakReference<>(this); Context context = getApplicationContext(); LibraryStore catalog = store; LibraryFiles owned = files;
        IMPORTS.execute(() -> {
            List<LibraryImport.Selection> selections = new ArrayList<>();
            for (Selected item : chosen) selections.add(new LibraryImport.Selection(item.uri.toString(), item.persisted));
            LibraryImport.Result result = LibraryImport.files(selections, new LibraryImport.Source() {
                @Override public String title(String uri) { return displayName(context, Uri.parse(uri), Language.text("本地书籍")); }
                @Override public String mime(String uri) {
                    String type = null;
                    try { type = context.getContentResolver().getType(Uri.parse(uri)); }
                    catch (RuntimeException unavailable) { }
                    return DocumentFormat.identify(null, type) == DocumentFormat.UNKNOWN ? requestedType : type;
                }
                @Override public InputStream open(String uri) throws IOException { return context.getContentResolver().openInputStream(Uri.parse(uri)); }
            }, owned, catalog);
            postResult(view, request, Language.text("已添加 ") + result.added + Language.text(" 本") + (result.failed > 0 ? "，" + result.failed + Language.text(" 本未能添加（格式不支持或无法读取）") : "") + (result.copied > 0 ? Language.text("；部分文件已保存在应用中") : ""), result.uris);
        });
    }
    private void importFolder(Uri tree) {
        folderKey = null; folderTitle = null; tabs.select(2); refresh();
        int request = beginImport(Language.text("正在扫描所选文件夹…"));
        WeakReference<LibraryActivity> view = new WeakReference<>(this); Context context = getApplicationContext(); LibraryStore catalog = store;
        IMPORTS.execute(() -> {
            try {
                String rootId = DocumentsContract.getTreeDocumentId(tree);
                Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, rootId);
                String label = displayName(context, root, Language.text("所选文件夹"));
                LibraryScan.Result result = LibraryScan.walk(tree.toString(), rootId, label, folder -> children(context, tree, folder));
                catalog.addAll(result.books);
                List<String> imported = new ArrayList<>(result.books.size());
                for (LibraryStore.Import item : result.books) imported.add(item.uri);
                postResult(view, request, Language.text("已添加 ") + imported.size() + Language.text(" 本") + (result.failures > 0 ? Language.text("；部分文件夹无法读取") : ""), imported);
            } catch (RuntimeException error) {
                postResult(view, request, Language.text("文件夹暂时无法读取，请重新选择。"), Collections.emptyList());
            }
        });
    }
    private static void postResult(WeakReference<LibraryActivity> reference, int request, String message, List<String> imported) {
        LibraryActivity activity = reference.get(); if (activity == null) return;
        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed() || activity.importRequest != request) return;
            activity.importStatus.setText(message);
            if (!imported.isEmpty()) {
                activity.importAction.setText(Language.text(imported.size() == 1 ? "打开" : "查看书籍"));
                activity.importAction.setVisibility(View.VISIBLE);
                activity.importAction.setOnClickListener(view -> activity.showImportedBooks(imported));
            }
            activity.refresh();
            if (activity.externalImport != null) {
                activity.externalImport = null;
                if (imported.size() == 1) activity.importedToOpen = imported.get(0);
                activity.openPendingBook();
            }
        });
    }
    private void openPendingBook() {
        if (!resumed || importedToOpen == null || isFinishing() || isDestroyed()) return;
        String uri = importedToOpen;
        importedToOpen = null;
        if (store.find(uri) != null) open(uri, false);
    }
    private void showImportedBooks(List<String> imported) {
        List<LibraryStore.Book> books = new ArrayList<>(imported.size());
        for (String uri : imported) {
            LibraryStore.Book book = store.find(uri);
            if (book != null) books.add(book);
        }
        if (books.isEmpty()) {
            importAction.setVisibility(View.GONE);
        } else if (books.size() == 1) {
            open(books.get(0).uri, false);
        } else {
            String[] titles = new String[books.size()];
            for (int i = 0; i < books.size(); i++) titles[i] = books.get(i).title;
            AlertDialog dialog = new AlertDialog.Builder(this).setTitle(Language.text("本次添加"))
                    .setItems(titles, (window, which) -> open(books.get(which).uri, false))
                    .setNegativeButton(Language.text("取消"), null).create();
            dialog.setOnShowListener(window -> ui.styleDialog(dialog, 460));
            dialog.show();
        }
    }
    private static String displayName(Context context, Uri uri, String fallback) {
        try (Cursor cursor = context.getContentResolver().query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) { String value = cursor.getString(0); if (value != null && !value.trim().isEmpty()) return value; }
        } catch (RuntimeException ignored) { }
        return fallback;
    }
    private static List<LibraryScan.Node> children(Context context, Uri tree, String parent) throws IOException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent);
        String[] columns = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE};
        try (Cursor cursor = context.getContentResolver().query(children, columns, null, null, null)) {
            if (cursor == null) throw new IOException("Unavailable folder");
            int idCol = cursor.getColumnIndexOrThrow(columns[0]), nameCol = cursor.getColumnIndexOrThrow(columns[1]), typeCol = cursor.getColumnIndexOrThrow(columns[2]);
            List<LibraryScan.Node> result = new ArrayList<>();
            while (cursor.moveToNext()) {
                String id = cursor.getString(idCol), name = cursor.getString(nameCol), type = cursor.getString(typeCol); if (id == null) continue;
                boolean directory = DocumentsContract.Document.MIME_TYPE_DIR.equals(type);
                String uri = directory ? null : DocumentsContract.buildDocumentUriUsingTree(tree, id).toString();
                result.add(new LibraryScan.Node(id, uri, name, directory, type));
            }
            return result;
        }
    }
    private void bookMenu(View anchor, LibraryStore.Book book) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, book.favorite ? Language.text("取消收藏") : Language.text("加入收藏")); menu.getMenu().add(0, 2, 1, Language.text("阅读状态")); menu.getMenu().add(0, 3, 2, Language.text("从书库移除"));
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) store.favorite(book.uri, !book.favorite);
            else if (item.getItemId() == 2) chooseStatus(book);
            else confirmRemove(book);
            return true;
        }); menu.show();
    }
    private void chooseStatus(LibraryStore.Book book) {
        LibraryCatalog.Status[] values = LibraryCatalog.Status.values(); String[] labels = new String[values.length]; int selected = 0;
        for (int i = 0; i < values.length; i++) { labels[i] = Language.text(values[i].label); if (values[i] == book.status) selected = i; }
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(Language.text("阅读状态")).setSingleChoiceItems(labels, selected, (d, which) -> { store.status(book.uri, values[which]); d.dismiss(); }).setNegativeButton(Language.text("取消"), null).create();
        dialog.setOnShowListener(ignored -> ui.styleDialog(dialog, 420)); dialog.show();
    }
    private void confirmRemove(LibraryStore.Book book) {
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(Language.text("从书库移除？"))
                .setMessage(Language.text("不会删除原文件。若此书有应用内副本，也会移除该副本。"))
                .setNegativeButton(Language.text("取消"), null).setPositiveButton(Language.text("移除"), (d, which) -> {
                    LibraryStore.Book removed = store.remove(book.uri);
                    if (removed != null && removed.copyName != null) IMPORTS.execute(() -> files.remove(removed.copyName));
                    if (removed != null && removed.folderKey.isEmpty()) try { getContentResolver().releasePersistableUriPermission(Uri.parse(removed.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (SecurityException | IllegalArgumentException ignored) { }
                }).create(); dialog.setOnShowListener(ignored -> ui.styleDialog(dialog, 420)); dialog.show();
    }
    private static final class Row {
        final LibraryStore.Book book; final String folderKey, folderTitle; int count;
        Row(LibraryStore.Book book) { this.book = book; folderKey = folderTitle = null; }
        Row(String key, String title) { book = null; folderKey = key; folderTitle = title; }
    }
    private final class BookAdapter extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int position) { return rows.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int position) { return rows.get(position).book == null ? 0 : 1; }
        @Override public View getView(int position, View recycled, ViewGroup parent) {
            Row item = rows.get(position);
            if (item.book == null) {
                LinearLayout box = recycled instanceof LinearLayout ? (LinearLayout)recycled : row(); box.removeAllViews(); box.setPadding(dp(16), dp(12), dp(16), dp(12)); box.setMinimumHeight(dp(64));
                TextView name = ui.text(item.folderKey.isEmpty() ? Language.text("单独添加") : item.folderTitle, 15, true); name.setMaxLines(2); name.setEllipsize(TextUtils.TruncateAt.MIDDLE); box.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
                box.addView(ui.text(item.count + Language.text(" 本"), 13, false)); return box;
            }
            Holder holder;
            if (recycled == null || !(recycled.getTag() instanceof Holder)) {
                holder = new Holder();
                holder.row = row();
                holder.row.setPadding(dp(2), dp(14), 0, dp(14));
                FrameLayout cover = new FrameLayout(LibraryActivity.this);
                holder.spine = cover;
                cover.setClipToOutline(true);
                holder.format = ui.text("", 13, true);
                holder.format.setGravity(Gravity.CENTER);
                holder.format.setIncludeFontPadding(false);
                holder.format.setLineSpacing(0, 1);
                holder.format.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                cover.addView(holder.format, new FrameLayout.LayoutParams(-1, -1));
                holder.cover = new ImageView(LibraryActivity.this);
                holder.cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                holder.cover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                cover.addView(holder.cover, new FrameLayout.LayoutParams(-1, -1));
                View binding = new View(LibraryActivity.this);
                binding.setBackgroundColor(0x20000000);
                cover.addView(binding, new FrameLayout.LayoutParams(dp(4), -1, Gravity.START));
                holder.row.addView(cover, new LinearLayout.LayoutParams(dp(40), dp(82)));
                LinearLayout text = new LinearLayout(LibraryActivity.this);
                text.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1);
                textParams.leftMargin = dp(15); textParams.rightMargin = dp(8);
                holder.row.addView(text, textParams);
                holder.title = ui.text("", 17, true);
                holder.title.setMaxLines(2); holder.title.setEllipsize(TextUtils.TruncateAt.END); text.addView(holder.title);
                holder.detail = ui.text("", 13, false);
                holder.detail.setPadding(0, dp(4), 0, 0); text.addView(holder.detail);
                holder.progress = new ProgressBar(LibraryActivity.this, null, android.R.attr.progressBarStyleHorizontal);
                LayerDrawable line = new LayerDrawable(new android.graphics.drawable.Drawable[]{
                        new ColorDrawable(ui.rule),
                        new ClipDrawable(new ColorDrawable(ui.primary), Gravity.START, ClipDrawable.HORIZONTAL)});
                line.setId(0, android.R.id.background); line.setId(1, android.R.id.progress);
                holder.progress.setProgressDrawable(line); holder.progress.setMax(1000);
                holder.progress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                LinearLayout.LayoutParams progress = new LinearLayout.LayoutParams(-1, dp(2));
                progress.topMargin = dp(10); text.addView(holder.progress, progress);
                holder.percent = ui.text("", 13, false);
                holder.percent.setFontFeatureSettings("tnum"); holder.row.addView(holder.percent);
                holder.more = ui.icon("more", Language.text("更多操作")); holder.more.setFocusable(false); holder.row.addView(holder.more);
                holder.row.setTag(holder);
            } else holder = (Holder)recycled.getTag();
            LibraryStore.Book book = item.book;
            DocumentFormat kind = store.format(book.uri);
            holder.title.setText(ReaderUi.displayTitle(book.title, kind));
            String format = kind.label();
            holder.spine.setBackground(ui.shape(SPINES[Math.floorMod(book.uri.hashCode(), SPINES.length)], 2));
            holder.format.setTextColor(Color.WHITE);
            holder.format.setText(spineLabel(book.title, format));
            boolean started = book.pages > 0;
            holder.progress.setVisibility(started ? View.VISIBLE : View.GONE);
            holder.percent.setVisibility(started ? View.VISIBLE : View.GONE);
            if (started) {
                int done = (int)((book.page + 1L) * 1000 / book.pages);
                holder.progress.setProgress(done);
                holder.percent.setText((done / 10) + "%");
            }
            String detail = format + "  ·  " + (started ? (book.page + 1) + " / " + book.pages + Language.text(" 页")
                    : book.lastOpened > 0 ? Language.text("上次第 ") + (book.page + 1) + Language.text(" 页") : Language.text("未开始"));
            if (book.status != LibraryCatalog.Status.UNSET) detail += " · " + Language.text(book.status.label); if (book.favorite) detail += Language.text(" · 已收藏");
            holder.detail.setText(detail); holder.more.setContentDescription(book.title + Language.text("，更多操作")); holder.more.setOnClickListener(view -> bookMenu(view, book));
            bindCover(holder.cover, book); return holder.row;
        }
    }
    private static final int[] SPINES = {0xff20464b, 0xff6c4134, 0xff43563c, 0xff354962, 0xff513b52};
    private static String spineLabel(String title, String format) {
        StringBuilder label = new StringBuilder();
        for (int i = 0, n = 0; i < title.length() && n < 4; n++) {
            int cp = title.codePointAt(i);
            if (Character.UnicodeScript.of(cp) != Character.UnicodeScript.HAN) break;
            if (n > 0) label.append('\n');
            label.appendCodePoint(cp);
            i += Character.charCount(cp);
        }
        return label.length() > 0 ? label.toString() : format;
    }
    private static final class Holder {
        LinearLayout row; FrameLayout spine; ImageView cover;
        TextView title, detail, format, percent;
        ProgressBar progress; ImageButton more;
    }
    private void bindCover(ImageView target, LibraryStore.Book book) {
        if (store.format(book.uri) != DocumentFormat.PDF) { target.setImageBitmap(null); target.setVisibility(View.INVISIBLE); return; }
        String key = book.uri + "\n" + (book.copyName == null ? "" : book.copyName); target.setTag(key);
        Bitmap cached = covers.get(key); target.setImageBitmap(cached); target.setVisibility(cached == null ? View.INVISIBLE : View.VISIBLE);
        if (cached != null || coverFailed.contains(key) || !coverPending.add(key)) return;
        Context context = getApplicationContext(); WeakReference<LibraryActivity> reference = new WeakReference<>(this);
        try {
            coverWorker.execute(() -> {
                Bitmap bitmap = cover(context, book);
                LibraryActivity activity = reference.get(); if (activity == null) { if (bitmap != null) bitmap.recycle(); return; }
                activity.runOnUiThread(() -> {
                    activity.coverPending.remove(key);
                    if (activity.isFinishing() || activity.isDestroyed()) { if (bitmap != null) bitmap.recycle(); return; }
                    if (bitmap == null) { activity.coverFailed.add(key); return; }
                    activity.covers.put(key, bitmap);
                    activity.handler.removeCallbacks(activity.redrawCovers); activity.handler.postDelayed(activity.redrawCovers, 80);
                });
            });
        } catch (RejectedExecutionException full) { coverPending.remove(key); }
    }
    private static Bitmap cover(Context context, LibraryStore.Book book) {
        ParcelFileDescriptor descriptor = null; PdfRenderer renderer = null; Bitmap bitmap = null;
        try {
            descriptor = LibraryAccess.descriptor(context, book); renderer = new PdfRenderer(descriptor); descriptor = null;
            if (renderer.getPageCount() < 1) return null;
            try (PdfRenderer.Page page = renderer.openPage(0)) {
                int w = 168, h = 228; bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); bitmap.eraseColor(Color.WHITE);
                float scale = Math.min(w / (float)page.getWidth(), h / (float)page.getHeight()); Matrix matrix = new Matrix(); matrix.setScale(scale, scale);
                matrix.postTranslate((w - page.getWidth() * scale) / 2, (h - page.getHeight() * scale) / 2);
                page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); return bitmap;
            }
        } catch (Exception | OutOfMemoryError unavailable) { if (bitmap != null) bitmap.recycle(); return null; }
        finally { if (renderer != null) try { renderer.close(); } catch (RuntimeException ignored) { } if (descriptor != null) try { descriptor.close(); } catch (IOException ignored) { } }
    }
}
