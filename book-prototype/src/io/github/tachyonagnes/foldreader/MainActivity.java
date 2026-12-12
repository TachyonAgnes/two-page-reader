// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Switch;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class MainActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService previewWorker = Executors.newSingleThreadExecutor();
    private final AtomicInteger generation = new AtomicInteger();
    private MagnifierTiles.Loader<Bitmap> displayedDetailLoader;
    private final ReadyGate readyGate = new ReadyGate();
    private final PageScrub pageScrub = new PageScrub();
    private final JumpHistory jumpHistory = new JumpHistory();
    private final PagePreviewState pagePreviews = new PagePreviewState();
    private final Runnable expireJump = this::expireJumpHistory;
    private final Runnable startPreview = this::dispatchPagePreview;
    private PdfSession session; // Only accessed on worker.
    private ReflowSession reflowSession; // Only accessed on worker.
    private PdfThumbnailSession thumbnailSession; // Only accessed on previewWorker.
    private File previewPdfFile; // The current PDF's staged copy, captured on the UI thread.
    private DocumentFormat documentFormat = DocumentFormat.PDF;
    private int[] reflowOffsets;
    private int reflowAnchor, reflowLastFocus = -1;
    private boolean reflowOpened;
    private TextReadingStyle textStyle;
    private SpreadState state;
    private BookView book;
    private TextView title, status, loadingMessage;
    private View previous, next;
    private Button position;
    private ReaderUi ui, settingsUi;
    private FrameLayout readerRoot;
    private final int[] readerLocation = new int[2];
    private LinearLayout settingsPanel;
    private LinearLayout globalSettings, globalReading, globalText, globalGrip, globalPdf;
    private ReaderUi.Choices globalCategory;
    private Switch globalPairing;
    private ReaderUi.Choices layoutModes;
    private Switch quickLayout, quickGrip, quickPairing;
    private Button quickPdf;
    private LinearLayout quickPdfColumn;
    private LinearLayout quickFirst, quickSecond;
    private Boolean quickStacked;
    private boolean syncingQuickModes;
    private GripModeMatrix gripMatrix;
    private boolean syncingGlobalSettings;
    private LinearLayout quickModes;
    private Button globalFilter;
    private LinearLayout navigation, settingsHeader, controlsTop;
    private TextView settingsHeaderTitle;
    private LinearLayout pdfOptions;
    private TextSettingsView textOptions;
    private LinearLayout destinations;
    private Button bookmarksButton, notesButton, firstToolsButton;
    private Button positionGripButton;
    private ImageButton magnifierButton;
    private ReaderMagnifier magnifier;
    private AnnotationStore annotationStore;
    private AnnotationLayer annotationLayer;
    private AnnotationStore.Mark pendingMagnifierExcerpt;
    private List<AnnotationStore.Mark> annotations = Collections.emptyList();
    private List<AnnotationStore.Mark> pendingExport;
    private String pendingExportTitle;
    private String pendingExportSource;
    private static final int EXPORT_NOTES = 841;
    private ReaderFeedback feedback;
    private boolean pullingMagnifier;
    private boolean splitRenderPending;
    private float sidePageRatio;
    private SeekBar readingProgress;
    private Button jumpReturnButton;
    private LinearLayout pagePreview;
    private ImageView pagePreviewImage;
    private TextView pagePreviewLabel;
    private boolean previewScheduled, pdfPreviewStarted;
    private int safeLeft, safeTop, safeRight, safeBottom;
    private int bookCutoutLeft, bookCutoutTop, bookCutoutRight, bookCutoutBottom;
    private Button cropSettings, pdfSectionsSettings, pdfFilterSettings;
    private CropDialog cropDialog;
    private ScanAspectDialog scanAspectDialog;
    private PdfSectionsDialog sectionsDialog;
    private PdfFilterDialog filterDialog;
    private AlertDialog pageDialog;
    private LinearLayout controls;
    private ScrollView controlsScroll;
    private LinearLayout loadingNotice;
    private SharedPreferences preferences;
    private LibraryStore library;
    private int mode; // 0 auto, 1 single, 2 dual.
    private int orientationMode; // 0 system, 1 landscape, 2 portrait.
    private boolean controlsVisible, seekTouching, seekCancelled;
    private int controlsPage;
    private boolean coverAlone;
    private String sourceKey = "demo";
    private String requestedSource;
    private String documentName = Language.text("原创示例");

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        Language.setEnglish(getSharedPreferences("reader", MODE_PRIVATE).getBoolean("ui.english", false));
        // Keep the existing launcher component so installed shortcuts survive the bookshelf update.
        if (Intent.ACTION_MAIN.equals(getIntent().getAction()) && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)) {
            startActivity(new Intent(this, LibraryActivity.class)); finish(); return;
        }
        preferences = getSharedPreferences("reader", MODE_PRIVATE);
        applyReaderBrightness();
        feedback = new ReaderFeedback(this, preferences);
        library = new LibraryStore(getSharedPreferences("library", MODE_PRIVATE));
        ArrayList<String> openedSources = new ArrayList<>();
        for (LibraryStore.Book item : library.all()) if (item.lastOpened > 0) openedSources.add(item.uri);
        if ("demo".equals(preferences.getString("source", ""))) openedSources.add("demo");
        PdfFilterPreferences.migrate(preferences, openedSources);
        annotationStore = new AnnotationStore(this);
        if (saved != null && saved.containsKey("noteExportIds")) {
            pendingExportSource = saved.getString("noteExportSource"); pendingExportTitle = saved.getString("noteExportTitle");
            long[] ids = saved.getLongArray("noteExportIds");
            if (pendingExportSource != null && ids != null) {
                pendingExport = new ArrayList<>();
                for (AnnotationStore.Mark mark : annotationStore.load(pendingExportSource))
                    for (long id : ids) if (mark.id == id) { pendingExport.add(mark); break; }
            }
        }
        mode = preferences.getInt("mode", 0); coverAlone = preferences.getBoolean("cover", true);
        textStyle = TextStylePreferences.load(preferences);
        orientationMode = preferences.getInt("orientation", 0);
        applyOrientation();
        ui = new ReaderUi(this); settingsUi = new ReaderUi(this, true);
        FrameLayout root = new FrameLayout(this); readerRoot = root; root.setBackgroundColor(ui.ground);
        book = new BookView(this);
        book.setTurnSensitivity(preferences.getInt("turnSensitivity", TurnDrag.DEFAULT_SENSITIVITY));
        book.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            if (l != ol || t != ot) syncMagnifierGeometry();
        });
        book.setListener(new BookView.Listener() {
            @Override public void onPageTurnStarted() { feedback.pageTurn(); if (annotationLayer != null) annotationLayer.invalidate(); }
            @Override public void onSpreadChanged(int direction) {
                if (direction != 0 && magnifier != null && state != null) {
                    magnifier.pageTurned(direction, state.leftPage(), state.rightPage());
                    PageSnapshot<Map<Integer, Bitmap>> settled = book.snapshot();
                    if (settled != null) {
                        magnifier.replaceSnapshot(settled, displayedDetailLoader);
                    }
                }
                if (annotationLayer != null) annotationLayer.invalidate();
                savePosition(); renderCurrent();
            }
            @Override public void onFocusChanged() { savePosition(); updateControls(); }
            @Override public void onBookSizeChanged() {
                syncMagnifierGeometry();
                if (magnifier != null && magnifier.resizingSplit()) { splitRenderPending = true; return; }
                splitRenderPending = false;
                cancelPageScrub();
                if (cropDialog != null && cropDialog.isOpen()) cropDialog.dismiss();
                if (scanAspectDialog != null && scanAspectDialog.isOpen()) scanAspectDialog.dismiss();
                if (sectionsDialog != null && sectionsDialog.isOpen()) sectionsDialog.dismiss();
                if (filterDialog != null && filterDialog.isOpen()) filterDialog.dismiss();
                if (pageDialog != null && pageDialog.isShowing()) pageDialog.dismiss();
                renderCurrent();
            }
            @Override public void onToggleControls() { setControlsVisible(!controlsVisible); }
            @Override public void onRendererFailed() {
                Toast.makeText(MainActivity.this, Language.text("纸张效果暂不可用，已切换为无动画翻页"), Toast.LENGTH_LONG).show();
                finishReadyFrame();
            }
            @Override public void onFrameReady() { finishReadyFrame(); }
            @Override public void onFrameLost() { waitForReadyFrame(); }
        });
        root.addView(book, new FrameLayout.LayoutParams(-1, -1));
        annotationLayer = new AnnotationLayer(this, book, () -> state, this::selectAnnotation);
        root.addView(annotationLayer, new FrameLayout.LayoutParams(-1, -1));
        controls = new LinearLayout(this); controls.setOrientation(LinearLayout.VERTICAL);
        controls.setBackground(ui.shape(ui.surface, 16)); controls.setVisibility(View.GONE);
        controls.setElevation(dp(8)); controls.setClipToOutline(true);
        controls.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> { positionJumpReturn(); positionPagePreview(); });
        root.addView(controls, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        root.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) { updateBookBounds(); updateChromeBounds(); updateQuickModes(); }
        });
        LinearLayout top = row(); controlsTop = top;
        top.setPadding(dp(20), dp(12), dp(20), 0);
        title = settingsUi.text(Language.text("双页阅读"), 17, true); title.setMaxLines(2); title.setEllipsize(TextUtils.TruncateAt.END);

        title.setGravity(Gravity.CENTER_VERTICAL); title.setMinHeight(dp(48));
        title.setTooltipText(Language.text("切换最近阅读")); title.setOnClickListener(view -> showRecentBooks());
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Button recent = toolbarButton(Language.text("换书"), Language.text("切换最近阅读"), this::showRecentBooks);

        Button open = toolbarButton(Language.text("书库"), Language.text("返回书库"), () -> {
            Intent request = new Intent(this, LibraryActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(request); finish();
        }); top.addView(open);
        notesButton = toolbarButton(Language.text("摘录"), Language.text("查看本书摘录"), this::showAnnotations);
        top.addView(notesButton);
        ImageButton close = settingsUi.icon("close", Language.text("收起阅读工具")); close.setOnClickListener(view -> setControlsVisible(false)); addIcon(top, close, true); controls.addView(top);
        controlsScroll = new ScrollView(this); controlsScroll.setVerticalScrollBarEnabled(false);
        controls.addView(controlsScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout panel = new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), 0, dp(20), dp(12)); panel.setClickable(true);
        controlsScroll.addView(panel, new ScrollView.LayoutParams(-1, -2));
        destinations = row();
        bookmarksButton = toolbarButton(Language.text("书签"), Language.text("本书书签"), this::showBookmarks);
        Button settings = toolbarButton(Language.text("全局设置"), Language.text("打开全局设置"), () -> setSettingsExpanded(true));
        settingsUi.setInlineIcon(bookmarksButton, "bookmark", 15);
        settingsUi.setInlineIcon(recent, "book", 15);
        settingsUi.setInlineIcon(settings, "settings", 15);
        for (Button action : new Button[] {bookmarksButton, recent, settings}) {
            action.setBackground(settingsUi.toggleBackground(true));
            addQuickButton(destinations, action, destinations.getChildCount() > 0);
        }
        panel.addView(destinations);
        readingProgress = new SeekBar(this);
        readingProgress.setProgressTintList(ColorStateList.valueOf(ui.primary)); readingProgress.setProgressBackgroundTintList(ColorStateList.valueOf(ui.tonal));
        readingProgress.setThumbTintList(ColorStateList.valueOf(ui.primary)); readingProgress.setSplitTrack(false); readingProgress.setKeyProgressIncrement(1);
        readingProgress.setContentDescription(Language.text("拖动选择页码，松开后跳转"));
        readingProgress.setOnTouchListener((view, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) seekCancelled = false;
            else if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) seekCancelled = true;
            return false;
        });
        readingProgress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) {
                if (state == null) return;
                pauseJumpExpiry(); seekTouching = true; pageScrub.begin(state, bar.getProgress()); book.interrupt(); updateControls();
                requestPagePreview(bar.getProgress());
            }
            @Override public void onProgressChanged(SeekBar bar, int page, boolean fromUser) {
                if (!fromUser || state == null) return;
                if (pageScrub.active()) { int target = pageScrub.preview(page); showScrubTarget(target); requestPagePreview(target); }
                else if (!seekTouching) jumpToPage(page);
            }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                seekTouching = false;
                int target = pageScrub.finish(state, seekCancelled);
                hidePagePreview();
                if (target >= 0) jumpToPage(target); else { updateControls(); armJumpExpiry(); }
            }
        });
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, dp(48)); progressParams.topMargin = dp(2); progressParams.bottomMargin = dp(8);
        panel.addView(readingProgress, progressParams);
        navigation = row();
        previous = ui.icon("previous", Language.text("上一页")); previous.setOnClickListener(view -> book.turn(-1)); navigation.addView(previous);
        position = button("—"); position.setOnClickListener(view -> jumpDialog()); position.setFontFeatureSettings("tnum");
        position.setPadding(dp(4), dp(4), dp(4), dp(4)); position.setTextSize(14);
        position.setSingleLine(true); position.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams positionParams = new LinearLayout.LayoutParams(0, -2, 1); positionParams.leftMargin = dp(8); navigation.addView(position, positionParams);
        next = ui.icon("next", Language.text("下一页")); next.setOnClickListener(view -> book.turn(1)); addIcon(navigation, next, true);

        ImageButton rotate = ui.icon("rotate", Language.text("屏幕方向"));
        rotate.setOnClickListener(view -> {
            PopupMenu menu = new PopupMenu(this, view);
            String[] labels = {Language.text("跟随系统"), Language.text("横屏"), Language.text("竖屏")};
            for (int i = 0; i < labels.length; i++) menu.getMenu().add(0, i + 1, i, labels[i]);
            menu.setOnMenuItemClickListener(item -> {
                orientationMode = item.getItemId() - 1; book.interrupt();
                preferences.edit().putInt("orientation", orientationMode).apply(); applyOrientation(); return true;
            });
            menu.show();
        }); addIcon(navigation, rotate, true);
        panel.addView(navigation);
        quickModes = new LinearLayout(this); quickModes.setOrientation(LinearLayout.VERTICAL);
        quickFirst = row(); quickSecond = row(); quickFirst.setGravity(Gravity.TOP); quickSecond.setGravity(Gravity.TOP);
        quickLayout = quickSwitch(); quickGrip = quickSwitch(); quickPairing = quickSwitch();
        quickPdf = settingsUi.button(Language.text("PDF 设置"), false); quickPdf.setPadding(dp(8), dp(6), dp(8), dp(6));
        quickPdf.setContentDescription(Language.text("打开本书 PDF 页面设置")); settingsUi.setButtonIcon(quickPdf, "pdf");
        addQuickButton(quickFirst, quickColumn(quickLayout), false);
        addQuickButton(quickFirst, quickColumn(quickGrip), true);
        addQuickButton(quickSecond, quickColumn(quickPairing), false);
        quickPdfColumn = quickColumn(quickPdf); addQuickButton(quickSecond, quickPdfColumn, true);
        quickPdfColumn.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> syncQuickPdfWidth());
        quickPairing.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> syncQuickPdfWidth());
        quickModes.addView(quickFirst); LinearLayout.LayoutParams secondRow = new LinearLayout.LayoutParams(-1, -2); secondRow.topMargin = dp(6);
        quickModes.addView(quickSecond, secondRow);
        LinearLayout.LayoutParams quickParams = new LinearLayout.LayoutParams(-1, -2); quickParams.topMargin = dp(12); panel.addView(quickModes, quickParams);
        quickModes.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> updateQuickGrid(r - l));
        TextView quickHint = settingsUi.text(Language.text("首页按书保存 · 长按首页按钮跟随全局默认"), 12, false);
        quickHint.setPadding(dp(2), dp(5), 0, 0); quickModes.addView(quickHint);
        quickLayout.setOnCheckedChangeListener((view, checked) -> {
            if (!syncingQuickModes) setReadingMode(checked ? 2 : 1);
        });
        quickGrip.setOnCheckedChangeListener((view, checked) -> {
            if (syncingQuickModes || readerRoot.getWidth() <= 0 || readerRoot.getHeight() <= 0) return;
            int profile = SplitViewport.screenProfile(readerRoot.getWidth(), readerRoot.getHeight());
            setGripMode(profile, checked ? LensSizePreferences.TRACKBALL_SPREAD : LensSizePreferences.TRACKBALL_FREE);
        });
        quickPairing.setOnCheckedChangeListener((view, checked) -> { if (!syncingQuickModes) setBookPairing(checked); });
        quickPairing.setOnLongClickListener(view -> {
            if (state == null) return false;
            PagePairingPreferences.clear(preferences, sourceKey); applyGlobalPairing();
            Toast.makeText(this, Language.text("本书首页位置已跟随全局默认"), Toast.LENGTH_SHORT).show(); return true;
        });
        quickPdf.setOnClickListener(view -> setControlsPage(2));
        status = ui.text("", 13, false); status.setTextColor(ui.ink); status.setGravity(Gravity.CENTER);
        status.setPadding(dp(16), dp(10), dp(16), dp(10)); status.setBackground(ui.shape(ui.surface, 12));
        status.setElevation(dp(12)); status.setVisibility(View.GONE); status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        loadingNotice = new LinearLayout(this); loadingNotice.setGravity(Gravity.CENTER_VERTICAL);
        loadingNotice.setPadding(dp(9), dp(5), dp(9), dp(5)); loadingNotice.setBackground(ui.shape((ui.surface & 0x00ffffff) | 0xeb000000, 10));
        loadingNotice.setElevation(dp(10)); loadingNotice.setVisibility(View.GONE); loadingNotice.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ProgressBar spinner = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(ui.primary)); spinner.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        loadingNotice.addView(spinner, new LinearLayout.LayoutParams(dp(14), dp(14)));
        loadingMessage = ui.text("", 12, false); loadingMessage.setTextColor(ui.ink); loadingMessage.setSingleLine(true); loadingMessage.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(-2, -2); messageParams.leftMargin = dp(6); loadingNotice.addView(loadingMessage, messageParams);
        root.addView(loadingNotice, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.RIGHT));
        magnifierButton = ui.lensIcon("magnify", Language.text("拖出放大镜，点按打开，长按选择显示位置"), 32, 19);
        magnifierButton.setElevation(dp(3)); magnifierButton.setVisibility(View.GONE); magnifierButton.setOnClickListener(view -> openMagnifier());
        magnifierButton.setTooltipText(null);
        magnifierButton.setOnLongClickListener(view -> {
            ui.magnifierModes(view, LensSizePreferences.mode(preferences), mode -> {
                LensSizePreferences.saveMode(preferences, mode); openMagnifier();
            }).show(); return true;
        });
        MagnifierPull pull = new MagnifierPull(magnifierButton, ViewConfiguration.get(this).getScaledTouchSlop(), new MagnifierPull.Target() {
            @Override public boolean begin(float screenX, float screenY) {
                pullingMagnifier = true;
                readerRoot.getLocationOnScreen(readerLocation);
                boolean opened = openMagnifierAt(screenX - readerLocation[0], screenY - readerLocation[1]);
                if (!opened) { pullingMagnifier = false; updateMagnifierButton(); }
                return opened;
            }
            @Override public void move(float screenX, float screenY) {
                if (magnifier != null) {
                    readerRoot.getLocationOnScreen(readerLocation);
                    magnifier.aim(screenX - readerLocation[0], screenY - readerLocation[1]);
                }
            }
            @Override public void finish() { pullingMagnifier = false; updateMagnifierButton(); }
        });
        magnifierButton.setOnTouchListener((view, event) -> pull.touch(event));
        root.addView(magnifierButton, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.RIGHT));
        jumpReturnButton = ui.button(Language.text("回到原页"), false); jumpReturnButton.setSingleLine(true); jumpReturnButton.setEllipsize(TextUtils.TruncateAt.END);
        jumpReturnButton.setVisibility(View.GONE); jumpReturnButton.setElevation(dp(14));
        jumpReturnButton.setOnClickListener(view -> returnToJumpOrigin());
        jumpReturnButton.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> positionJumpReturn());
        root.addView(jumpReturnButton, new FrameLayout.LayoutParams(-2, dp(48), Gravity.TOP | Gravity.LEFT));
        if (!preferences.getBoolean("toolsDiscovered", false)) {
            firstToolsButton = settingsUi.button(Language.text("阅读工具"), false);
            firstToolsButton.setElevation(dp(2)); firstToolsButton.setVisibility(View.GONE);
            firstToolsButton.setOnClickListener(view -> setControlsVisible(true));
            root.addView(firstToolsButton, new FrameLayout.LayoutParams(-2, -2, Gravity.LEFT | Gravity.BOTTOM));
        }
        pagePreview = new LinearLayout(this); pagePreview.setOrientation(LinearLayout.VERTICAL); pagePreview.setPadding(dp(6), dp(6), dp(6), dp(6));
        pagePreview.setBackground(ui.shape(ui.surface, 12)); pagePreview.setElevation(dp(16)); pagePreview.setVisibility(View.GONE);
        pagePreview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        pagePreviewImage = new ImageView(this); pagePreviewImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pagePreviewImage.setBackground(ui.shape(ui.tonal, 8)); pagePreviewImage.setClipToOutline(true);
        pagePreview.addView(pagePreviewImage, new LinearLayout.LayoutParams(-1, 0, 1));
        pagePreviewLabel = ui.text("", 12, true); pagePreviewLabel.setSingleLine(true); pagePreviewLabel.setEllipsize(TextUtils.TruncateAt.END);
        pagePreviewLabel.setGravity(Gravity.CENTER); pagePreviewLabel.setPadding(0, dp(4), 0, 0); pagePreview.addView(pagePreviewLabel);
        root.addView(pagePreview, new FrameLayout.LayoutParams(dp(124), dp(174), Gravity.TOP | Gravity.LEFT));
        settingsPanel = new LinearLayout(this); settingsPanel.setOrientation(LinearLayout.VERTICAL); settingsPanel.setVisibility(View.GONE); panel.addView(settingsPanel);
        settingsHeader = row(); settingsHeader.setPadding(dp(12), dp(8), dp(20), 0); settingsHeader.setVisibility(View.GONE);
        ImageButton backSettings = settingsUi.icon("previous", Language.text("返回阅读工具"));
        backSettings.setOnClickListener(view -> setSettingsExpanded(false)); addIcon(settingsHeader, backSettings, false);
        settingsHeaderTitle = settingsUi.text(Language.text("全局设置"), 16, true);
        settingsHeader.addView(settingsHeaderTitle, new LinearLayout.LayoutParams(0, -2, 1));
        ImageButton closeSettings = settingsUi.icon("close", Language.text("收起阅读工具"));
        closeSettings.setOnClickListener(view -> setControlsVisible(false)); addIcon(settingsHeader, closeSettings, true);
        controls.addView(settingsHeader, 1);
        globalSettings = new LinearLayout(this); globalSettings.setOrientation(LinearLayout.VERTICAL); settingsPanel.addView(globalSettings);
        TextView globalScopeHint = settingsUi.text(Language.text("适用于所有书籍"), 13, false);
        globalScopeHint.setPadding(0, dp(8), 0, dp(8)); globalSettings.addView(globalScopeHint);
        globalCategory = settingsUi.categoryChoices(new String[] {Language.text("阅读"), Language.text("控制手柄"), Language.text("PDF 文档"), Language.text("文字文档")}, 0); globalSettings.addView(globalCategory);
        View categoryDivider = new View(this); categoryDivider.setBackgroundColor(settingsUi.outline);
        LinearLayout.LayoutParams categoryDividerParams = new LinearLayout.LayoutParams(-1, dp(1)); categoryDividerParams.setMargins(0, dp(14), 0, dp(4));
        globalSettings.addView(categoryDivider, categoryDividerParams);
        globalReading = new LinearLayout(this); globalReading.setOrientation(LinearLayout.VERTICAL); globalSettings.addView(globalReading);
        globalText = new LinearLayout(this); globalText.setOrientation(LinearLayout.VERTICAL); globalSettings.addView(globalText);
        globalGrip = new LinearLayout(this); globalGrip.setOrientation(LinearLayout.VERTICAL); globalSettings.addView(globalGrip);
        globalPdf = new LinearLayout(this); globalPdf.setOrientation(LinearLayout.VERTICAL); globalSettings.addView(globalPdf);
        globalCategory.setOnCheckedChangeListener((group, id) -> updateSettingsCategories());
        LinearLayout language = settingsUi.settingsGroup(globalReading, "语言 / Language");
        ReaderUi.Choices languageChoices = settingsUi.choices(new String[] {"中文", "English"}, Language.isEnglish() ? 1 : 0);
        language.addView(languageChoices);
        languageChoices.setOnCheckedChangeListener((group, id) -> {
            if (id == -1) return;
            boolean english = languageChoices.selected() == 1;
            if (english == Language.isEnglish()) return;
            preferences.edit().putBoolean("ui.english", english).apply();
            recreate();
        });
        addReadingComfortControls();
        LinearLayout layout = settingsUi.settingsGroup(globalReading, Language.text("页面布局"));
        layoutModes = settingsUi.choices(new String[] {Language.text("跟随窗口"), Language.text("单页"), Language.text("双页")}, mode);
        layout.addView(layoutModes);
        layoutModes.setOnCheckedChangeListener((group, id) -> {
            if (!syncingGlobalSettings && id != -1) setReadingMode(layoutModes.selected());
        });
        globalPairing = settingsSwitch(Language.text("默认将首页单独放在右侧"));
        globalPairing.setChecked(preferences.getBoolean("cover", true)); layout.addView(globalPairing);
        globalPairing.setOnCheckedChangeListener((group, checked) -> {
            if (syncingGlobalSettings) return;
            preferences.edit().putBoolean("cover", checked).apply();
            if (!PagePairingPreferences.hasOverride(preferences, sourceKey)) applyGlobalPairing();
        });
        LinearLayout turnOptions = settingsUi.settingsGroup(globalReading, Language.text("翻页灵敏度"));
        LinearLayout sensitivityRow = row();
        ImageButton lessSensitive = settingsUi.icon("minus", Language.text("降低翻页灵敏度")); sensitivityRow.addView(lessSensitive);
        SeekBar sensitivity = new SeekBar(this); sensitivity.setMax(100); sensitivity.setKeyProgressIncrement(1);
        sensitivity.setProgress(preferences.getInt("turnSensitivity", TurnDrag.DEFAULT_SENSITIVITY));
        sensitivity.setProgressTintList(ColorStateList.valueOf(settingsUi.primary)); sensitivity.setProgressBackgroundTintList(ColorStateList.valueOf(settingsUi.tonal));
        sensitivity.setThumbTintList(ColorStateList.valueOf(settingsUi.primary)); sensitivity.setSplitTrack(false);
        LinearLayout.LayoutParams sensitivityParams = new LinearLayout.LayoutParams(0, dp(48), 1); sensitivityParams.setMargins(dp(8), 0, dp(8), 0);
        sensitivityRow.addView(sensitivity, sensitivityParams);
        ImageButton moreSensitive = settingsUi.icon("plus", Language.text("提高翻页灵敏度")); sensitivityRow.addView(moreSensitive); turnOptions.addView(sensitivityRow);
        TextView sensitivityValue = settingsUi.text("", 13, false); turnOptions.addView(sensitivityValue);
        Runnable updateSensitivity = () -> {
            int value = sensitivity.getProgress(); sensitivityValue.setText(value + Language.text(" / 100 · 越高越容易翻页"));
            sensitivity.setContentDescription(Language.text("翻页灵敏度，") + value + Language.text("，越高越容易翻页"));
            if (Build.VERSION.SDK_INT >= 30) sensitivity.setStateDescription(value + " / 100");
            lessSensitive.setEnabled(value > 0); moreSensitive.setEnabled(value < 100);
            book.setTurnSensitivity(value); preferences.edit().putInt("turnSensitivity", value).apply();
        };
        lessSensitive.setOnClickListener(view -> sensitivity.setProgress(sensitivity.getProgress() - 5));
        moreSensitive.setOnClickListener(view -> sensitivity.setProgress(sensitivity.getProgress() + 5));
        sensitivity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) { updateSensitivity.run(); }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        updateSensitivity.run();
        pdfOptions = new LinearLayout(this); pdfOptions.setOrientation(LinearLayout.VERTICAL); pdfOptions.setVisibility(View.GONE); panel.addView(pdfOptions);
        TextView pdfScopeHint = settingsUi.text(Language.text("以下设置只作用于当前 PDF。"), 13, false); pdfScopeHint.setPadding(0, dp(8), 0, dp(8)); pdfOptions.addView(pdfScopeHint);
        cropSettings = settingsUi.button(Language.text("裁边与页面比例"), true); cropSettings.setOnClickListener(view -> showCropSettings()); pdfOptions.addView(cropSettings, new LinearLayout.LayoutParams(-1, -2));
        Button scanAspectSettings = settingsUi.button(Language.text("扫描内容比例修正"), false); scanAspectSettings.setOnClickListener(view -> showScanAspect());
        LinearLayout.LayoutParams scanAspectButton = new LinearLayout.LayoutParams(-1, -2); scanAspectButton.topMargin = dp(8); pdfOptions.addView(scanAspectSettings, scanAspectButton);
        pdfFilterSettings = settingsUi.button(Language.text("扫描滤镜"), false); pdfFilterSettings.setOnClickListener(view -> showPdfFilter());
        LinearLayout.LayoutParams filterButton = new LinearLayout.LayoutParams(-1, -2); filterButton.topMargin = dp(8); pdfOptions.addView(pdfFilterSettings, filterButton);
        pdfSectionsSettings = settingsUi.button(Language.text("页眉与页脚"), false); pdfSectionsSettings.setOnClickListener(view -> showPdfSections());
        LinearLayout.LayoutParams sectionsButton = new LinearLayout.LayoutParams(-1, -2); sectionsButton.topMargin = dp(8); pdfOptions.addView(pdfSectionsSettings, sectionsButton);
        TextView helper = settingsUi.text(Language.text("裁边和页眉页脚按方向保存；扫描比例和滤镜横竖屏共用。原文档保持不变。"), 13, false); helper.setPadding(0, dp(8), 0, dp(16)); pdfOptions.addView(helper);
        Button resetPdf = settingsUi.button(Language.text("清除本书 PDF 设置"), false);
        resetPdf.setOnClickListener(view -> new AlertDialog.Builder(this).setTitle(Language.text("清除本书 PDF 设置"))
                .setMessage(Language.text("清除本书当前方向的裁边、页眉页脚设置，以及横竖屏共用的扫描比例和滤镜。滤镜将恢复原图，增强参数使用全局预设。"))
                .setNegativeButton(Language.text("取消"), null).setPositiveButton(Language.text("应用"), (dialog, which) -> {
                    SharedPreferences.Editor edit = preferences.edit();
                    PageSettingsPreferences.clear(edit, pageProfile());
                    PageSettingsPreferences.clearScanWidth(edit, sourceKey);
                    PdfSectionsPreferences.clear(edit, pageProfile());
                    PdfFilterPreferences.clear(edit, sourceKey); edit.apply(); renderCurrent();
                }).show());
        pdfOptions.addView(resetPdf, new LinearLayout.LayoutParams(-1, -2));
        textOptions = new TextSettingsView(this, settingsUi, textStyle, value -> {
            textStyle = value; TextStylePreferences.save(preferences, value);
            if (documentFormat.reflowable() && state != null) renderCurrent();
        });
        settingsUi.settingsGroup(globalText, Language.text("文字排版")).addView(textOptions);
        LinearLayout profiles = settingsUi.settingsGroup(globalGrip, Language.text("各屏幕的操控模式"));
        gripMatrix = new GripModeMatrix(settingsUi, preferences, this::setGripMode); profiles.addView(gripMatrix);
        addTrackballSlider(globalGrip, Language.text("手柄中心死区"), Language.text("越大越能过滤手指抖动，但需要推得更远；默认 10"),
                LensSizePreferences.trackballDeadZone(preferences), value -> LensSizePreferences.saveTrackballDeadZone(preferences, value));
        addTrackballSlider(globalGrip, Language.text("手柄移动速度"), Language.text("数值越高，轻推时移动越快"),
                LensSizePreferences.trackballSpeed(preferences), value -> LensSizePreferences.saveTrackballSpeed(preferences, value));
        int sizeRange = LensSizePreferences.MAX_TRACKBALL_SIZE - LensSizePreferences.MIN_TRACKBALL_SIZE;
        int sizeProgress = Math.round((LensSizePreferences.trackballSize(preferences) - LensSizePreferences.MIN_TRACKBALL_SIZE) * 100f / sizeRange);
        addTrackballSlider(globalGrip, Language.text("手柄大小"), Language.text("数值越高，手柄越大"), sizeProgress, value -> {
            LensSizePreferences.saveTrackballSize(preferences, LensSizePreferences.MIN_TRACKBALL_SIZE + Math.round(value * sizeRange / 100f));
            if (magnifier != null) magnifier.trackballSizeChanged();
        });
        LinearLayout placement = settingsUi.settingsGroup(globalGrip, Language.text("手柄位置"));
        positionGripButton = settingsUi.button(Language.text("调整手柄位置"), false);
        positionGripButton.setOnClickListener(view -> {
            if (magnifier == null || !magnifier.usesScreenWidth()) return;
            setControlsVisible(false);
            magnifier.positionTrackball();
        });
        LinearLayout.LayoutParams gripPositionParams = new LinearLayout.LayoutParams(-1, -2);
        gripPositionParams.topMargin = dp(8); placement.addView(positionGripButton, gripPositionParams);
        TextView positionHint = settingsUi.text(Language.text("开启固定放大区后，可拖动手柄到顺手的位置。"), 13, false);
        positionHint.setPadding(0, dp(8), 0, 0); placement.addView(positionHint);
        LinearLayout feedbackGroup = settingsUi.settingsGroup(globalReading, Language.text("声音与触感"));
        Switch pageSound = new Switch(this); pageSound.setText(Language.text("翻页音效")); pageSound.setTextSize(13); pageSound.setTextColor(settingsUi.ink);
        pageSound.setMinHeight(dp(48)); pageSound.setChecked(FeedbackPreferences.pageSound(preferences));
        pageSound.setOnCheckedChangeListener((button, checked) -> FeedbackPreferences.savePageSound(preferences, checked));
        feedbackGroup.addView(pageSound);
        Switch magnifierHaptic = new Switch(this); magnifierHaptic.setText(Language.text("放大镜移动震动")); magnifierHaptic.setTextSize(13); magnifierHaptic.setTextColor(settingsUi.ink);
        magnifierHaptic.setMinHeight(dp(48)); magnifierHaptic.setChecked(FeedbackPreferences.magnifierHaptic(preferences));
        magnifierHaptic.setOnCheckedChangeListener((button, checked) -> { FeedbackPreferences.saveMagnifierHaptic(preferences, checked); feedback.resetHaptics(); });
        feedbackGroup.addView(magnifierHaptic);
        addTrackballSlider(globalReading, Language.text("放大镜震动频率"), Language.text("数值越高，相同移动距离内的反馈越多"),
                FeedbackPreferences.hapticFrequency(preferences), value -> { FeedbackPreferences.saveHapticFrequency(preferences, value); feedback.resetHaptics(); });
        LinearLayout presets = settingsUi.settingsGroup(globalPdf, Language.text("扫描滤镜"));
        TextView globalPdfHint = settingsUi.text(Language.text("新打开的 PDF 默认显示原图。"), 13, false); presets.addView(globalPdfHint);
        globalFilter = settingsUi.button(Language.text("扫描滤镜预设"), false); globalFilter.setOnClickListener(view -> showPdfFilter(true));
        for (Button option : new Button[] {globalFilter}) {
            LinearLayout.LayoutParams optionParams = new LinearLayout.LayoutParams(-1, -2);
            optionParams.topMargin = dp(8); presets.addView(option, optionParams);
        }
        updateSettingsCategories();
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            // Transient system bars must not resize the book or cancel a turn.
            int left = 0, topInset = 0, right = 0, bottom = 0;
            if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
                left = insets.getDisplayCutout().getSafeInsetLeft(); topInset = insets.getDisplayCutout().getSafeInsetTop();
                right = insets.getDisplayCutout().getSafeInsetRight(); bottom = insets.getDisplayCutout().getSafeInsetBottom();
            }
            bookCutoutLeft = left; bookCutoutTop = topInset; bookCutoutRight = right; bookCutoutBottom = bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets safe = insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                left = Math.max(left, safe.left); topInset = Math.max(topInset, safe.top);
                right = Math.max(right, safe.right); bottom = Math.max(bottom, safe.bottom);
            } else {
                left = Math.max(left, insets.getStableInsetLeft()); topInset = Math.max(topInset, insets.getStableInsetTop());
                right = Math.max(right, insets.getStableInsetRight()); bottom = Math.max(bottom, insets.getStableInsetBottom());
            }
            safeLeft = left; safeTop = topInset; safeRight = right; safeBottom = bottom;
            syncMagnifierGeometry(); updateBookBounds(); updateChromeBounds();
            return insets;
        });
        setContentView(root); applyImmersiveMode(); root.requestApplyInsets();
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    () -> { if (!handleReaderBack()) finish(); });
        }
        String requested = getIntent().getBooleanExtra(LibraryActivity.EXTRA_DEMO, false)
                ? "demo" : getIntent().getStringExtra(LibraryActivity.EXTRA_URI);
        if (saved != null) requested = saved.getString("readerDocument", requested);
        if (requested == null) requested = preferences.getString("source", "demo");
        openDocument("demo".equals(requested) ? null : Uri.parse(requested), true);
    }
    private void showRecentBooks() {
        List<LibraryStore.Book> recent = LibraryCatalog.select(library.all(), LibraryCatalog.Filter.RECENT, "", false, null);
        recent.removeIf(item -> item.uri.equals(sourceKey));
        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(Language.text("切换最近阅读"));
        if (recent.isEmpty()) builder.setMessage(Language.text("暂无其他最近阅读的书。"));
        else {
            String[] labels = new String[recent.size()];
            for (int i = 0; i < recent.size(); i++) {
                LibraryStore.Book item = recent.get(i);
                labels[i] = item.title + (item.pages > 0 ? Language.text(" · 第 ") + (item.page + 1) + Language.text(" 页") : "");
            }
            builder.setItems(labels, (dialog, index) -> {
                String nextSource = recent.get(index).uri;
                openDocument(Uri.parse(nextSource), true);
            });
        }
        ui.styleDialog(builder.setNegativeButton(Language.text("关闭"), null).show(), 480);
    }
    private void addReadingComfortControls() {
        LinearLayout volume = settingsUi.settingsGroup(globalReading, Language.text("音量键"));
        String[] keyModes = {Language.text("调音量"), Language.text("减键下一页"), Language.text("加键下一页")};
        ReaderUi.Choices keys = settingsUi.choices(keyModes, preferences.getInt("volumeKeyMode", 1));
        volume.addView(keys);
        keys.setOnCheckedChangeListener((group, id) ->
                preferences.edit().putInt("volumeKeyMode", keys.selected()).apply());

        LinearLayout brightness = settingsUi.settingsGroup(globalReading, Language.text("阅读窗口亮度"));
        Switch follow = settingsSwitch(Language.text("跟随系统亮度"));
        follow.setChecked(preferences.getBoolean("brightnessSystem", true)); brightness.addView(follow);
        TextView value = settingsUi.text("", 13, false);
        SeekBar slider = new SeekBar(this); slider.setMin(1); slider.setMax(100);
        slider.setProgress(preferences.getInt("readerBrightness", 50)); slider.setContentDescription(Language.text("阅读亮度"));
        slider.setProgressTintList(ColorStateList.valueOf(settingsUi.primary));
        slider.setThumbTintList(ColorStateList.valueOf(settingsUi.primary));
        brightness.addView(slider, new LinearLayout.LayoutParams(-1, dp(48))); brightness.addView(value);
        Runnable refresh = () -> {
            int visibility = follow.isChecked() ? View.GONE : View.VISIBLE;
            slider.setVisibility(visibility); value.setVisibility(visibility);
            value.setText(Language.text("亮度 ") + slider.getProgress() + "%");
            applyReaderBrightness();
        };
        follow.setOnCheckedChangeListener((box, checked) -> {
            preferences.edit().putBoolean("brightnessSystem", checked).apply(); refresh.run();
        });
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) { }
            public void onStopTrackingTouch(SeekBar bar) { }
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) { preferences.edit().putInt("readerBrightness", progress).apply(); refresh.run(); }
            }
        });
        refresh.run();
    }
    private void applyReaderBrightness() {
        WindowManager.LayoutParams attributes = getWindow().getAttributes();
        attributes.screenBrightness = preferences.getBoolean("brightnessSystem", true)
                ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : preferences.getInt("readerBrightness", 50) / 100f;
        getWindow().setAttributes(attributes);
    }
    private void applyOrientation() {
        setRequestedOrientation(orientationMode == 1 ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE :
                orientationMode == 2 ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
    }
    private void applyImmersiveMode() {
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams attributes = getWindow().getAttributes();
            attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(attributes);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }
    private void setControlsVisible(boolean visible) {
        if (book == null || controls == null) return;
        if (!visible) cancelPageScrub();
        book.interrupt(); controlsVisible = visible;
        controls.animate().cancel(); controls.setAlpha(1); controls.setTranslationY(0);
        controls.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) {
            if (firstToolsButton != null && state != null) {
                readerRoot.removeView(firstToolsButton); firstToolsButton = null;
                preferences.edit().putBoolean("toolsDiscovered", true).apply();
                Toast.makeText(this, Language.text("下次轻点屏幕中央即可打开阅读工具"), Toast.LENGTH_SHORT).show();
            }
            updateQuickModes();
            positionGripButton.setEnabled(magnifier != null && magnifier.usesScreenWidth());
            if (!pageScrub.active()) seekTouching = false;
            controlsScroll.smoothScrollTo(0, 0);
            if (ValueAnimator.areAnimatorsEnabled()) {
                controls.setAlpha(0); controls.setTranslationY(dp(12));
                controls.animate().alpha(1).translationY(0).setDuration(160).start();
            }
        } else setSettingsExpanded(false);
        updateChromeBounds(); updateMagnifierButton();
        applyImmersiveMode();
    }
    private void setSettingsExpanded(boolean expanded) {
        setControlsPage(expanded ? 1 : 0);
    }
    /** 0 is quick controls, 1 global settings, 2 settings for the current PDF. */
    private void setControlsPage(int page) {
        if (settingsPanel == null || pdfOptions == null) return;
        controlsPage = page;
        boolean quick = page == 0;
        controlsTop.setVisibility(quick ? View.VISIBLE : View.GONE);
        settingsPanel.setVisibility(page == 1 ? View.VISIBLE : View.GONE);
        destinations.setVisibility(quick ? View.VISIBLE : View.GONE);
        pdfOptions.setVisibility(page == 2 ? View.VISIBLE : View.GONE);
        settingsHeader.setVisibility(quick ? View.GONE : View.VISIBLE);
        settingsHeaderTitle.setText(page == 2 ? Language.text("本书 PDF 设置") : Language.text("全局设置"));
        readingProgress.setVisibility(quick ? View.VISIBLE : View.GONE);
        navigation.setVisibility(quick ? View.VISIBLE : View.GONE);
        quickModes.setVisibility(quick ? View.VISIBLE : View.GONE);
        controlsScroll.smoothScrollTo(0, 0);

    }
    private void updateSettingsCategories() {
        if (globalCategory == null || globalPdf == null || globalFilter == null) return;
        globalReading.setVisibility(globalCategory.selected() == 0 ? View.VISIBLE : View.GONE);
        globalGrip.setVisibility(globalCategory.selected() == 1 ? View.VISIBLE : View.GONE);
        globalPdf.setVisibility(globalCategory.selected() == 2 ? View.VISIBLE : View.GONE);
        globalText.setVisibility(globalCategory.selected() == 3 ? View.VISIBLE : View.GONE);
        globalFilter.setEnabled(state != null);
        if (quickPdf != null) {
            boolean pdf = documentFormat == DocumentFormat.PDF;
            quickPdfColumn.setVisibility(pdf ? View.VISIBLE : View.GONE);
            quickPdf.setEnabled(state != null && pdf);
        }
        syncGlobalSettings();
    }
    private void setReadingMode(int value) {
        if (mode != value) { cancelPageScrub(); mode = value; preferences.edit().putInt("mode", value).apply(); renderCurrent(); }
        syncGlobalSettings(); updateQuickModes();
    }
    private void setGripMode(int profile, int value) {
        if (LensSizePreferences.trackballMode(preferences, profile) != value) {
            LensSizePreferences.saveTrackballMode(preferences, profile, value);
            if (magnifier != null && magnifier.currentScreenProfile() == profile) magnifier.trackballModeChanged();
        }
        syncGlobalSettings(); updateQuickModes();
    }
    private void syncGlobalSettings() {
        if (layoutModes == null || globalPairing == null) return;
        syncingGlobalSettings = true;
        try {
            if (layoutModes.selected() != mode) layoutModes.select(mode);
            globalPairing.setChecked(preferences.getBoolean("cover", true));
            if (gripMatrix != null && readerRoot.getWidth() > 0 && readerRoot.getHeight() > 0)
                gripMatrix.refresh(SplitViewport.screenProfile(readerRoot.getWidth(), readerRoot.getHeight()));
        } finally { syncingGlobalSettings = false; }
    }
    private void setBookPairing(boolean firstPageRight) {
        if (state == null || coverAlone == firstPageRight) return;
        cancelPageScrub(); coverAlone = firstPageRight; PagePairingPreferences.save(preferences, sourceKey, coverAlone);
        book.interrupt(); state.setCoverAlone(coverAlone); updateQuickModes(); renderCurrent();
    }
    private void applyGlobalPairing() {
        if (state == null) return;
        coverAlone = PagePairingPreferences.load(preferences, sourceKey);
        updateQuickModes();
        book.interrupt(); state.setCoverAlone(coverAlone); renderCurrent();
    }
    private void updateBookBounds() {
        if (book == null) return;
        FrameLayout.LayoutParams page = (FrameLayout.LayoutParams)book.getLayoutParams();
        boolean side = magnifier != null && magnifier.sideLayout(readerRoot.getWidth(), readerRoot.getHeight());
        book.setViewportMenuTap(side);
        int[] vertical = magnifier == null || side ? new int[] {bookCutoutTop, bookCutoutBottom} : magnifier.bookMargins(readerRoot.getWidth(), readerRoot.getHeight(), bookCutoutTop, bookCutoutBottom);
        int left = magnifier != null && magnifier.usesScreenWidth() ? 0 : bookCutoutLeft;
        if (side) {
            int rightEdge = readerRoot.getWidth() - bookCutoutRight;
            int height = readerRoot.getHeight() - vertical[0] - vertical[1];
            int fitted = SplitViewport.sideBookLeft(rightEdge, height, safeLeft + dp(100), dp(FixedSplitControls.DIVIDER_DP), sidePageRatio);
            left = magnifier.sideBookLeft(fitted, rightEdge - dp(160));
            if (left > fitted && sidePageRatio > 0) {
                int spareHeight = Math.max(0, height - Math.max(1, Math.round((rightEdge - left) / (2 * sidePageRatio))));
                vertical[0] += spareHeight / 2; vertical[1] += spareHeight - spareHeight / 2;
            }
        }
        int right = side ? bookCutoutRight : magnifier != null && magnifier.usesScreenWidth() ? 0 : bookCutoutRight;
        if (page.leftMargin != left || page.topMargin != vertical[0] || page.rightMargin != right || page.bottomMargin != vertical[1]) {
            if (page.leftMargin + page.rightMargin != left + right || page.topMargin + page.bottomMargin != vertical[0] + vertical[1])
                book.preservePageAspect();
            page.setMargins(left, vertical[0], right, vertical[1]); book.setLayoutParams(page);
        }
    }
    private boolean effectiveSingle() {
        return mode == 1 || mode == 0 && readerRoot.getWidth() / getResources().getDisplayMetrics().density < 600;
    }
    private void updateQuickModes() {
        if (quickLayout == null || quickGrip == null || readerRoot == null || readerRoot.getWidth() < 1 || readerRoot.getHeight() < 1) return;
        boolean single = effectiveSingle();
        int profile = SplitViewport.screenProfile(readerRoot.getWidth(), readerRoot.getHeight());
        int grip = LensSizePreferences.trackballMode(preferences, profile);
        boolean free = grip == LensSizePreferences.TRACKBALL_FREE || grip == LensSizePreferences.TRACKBALL_AUTO && single;
        syncGlobalSettings();
        syncingQuickModes = true;
        try { quickLayout.setChecked(!single); quickGrip.setChecked(!free); quickPairing.setChecked(coverAlone); }
        finally { syncingQuickModes = false; }
        quickLayout.setText(Language.text("双页阅读布局")); settingsUi.setButtonIcon(quickLayout, "spreadPages");
        quickLayout.setContentDescription(single ? Language.text("阅读布局，当前单页，切换为双页，全局生效") : Language.text("阅读布局，当前双页，切换为单页，全局生效"));
        quickGrip.setText(Language.text("双页放大操控")); settingsUi.setButtonIcon(quickGrip, "spreadAim");
        quickGrip.setContentDescription(free ? Language.text("放大镜操控，当前自由移动，切换为双页操控，应用于当前屏幕状态") : Language.text("放大镜操控，当前双页操控，切换为自由移动，应用于当前屏幕状态"));
        quickPairing.setText(Language.text("首页放在右侧")); settingsUi.setButtonIcon(quickPairing, "coverRight");
        quickPairing.setContentDescription((coverAlone ? Language.text("本书首页在右，点击切换到左页") : Language.text("本书首页在左，点击切换到右页")) + Language.text("；长按跟随全局默认"));
        quickPairing.setTooltipText(Language.text("点击切换本书首页位置，长按跟随全局默认"));
        quickPairing.setEnabled(state != null);
        boolean pdf = documentFormat == DocumentFormat.PDF;
        quickPdfColumn.setVisibility(pdf ? View.VISIBLE : View.GONE);
        quickPdf.setEnabled(state != null && pdf);
    }
    private void magnifierSplitChanged() {
        updateBookBounds(); updateChromeBounds();
        if (splitRenderPending && magnifier != null && !magnifier.resizingSplit()) {
            // The last movement may still be awaiting layout. onBookSizeChanged renders in that case.
            FrameLayout.LayoutParams bounds = (FrameLayout.LayoutParams)book.getLayoutParams();
            if (book.getHeight() == readerRoot.getHeight() - bounds.topMargin - bounds.bottomMargin &&
                    book.getWidth() == readerRoot.getWidth() - bounds.leftMargin - bounds.rightMargin) {
                splitRenderPending = false; renderCurrent();
            }
        }
    }
    private void updateChromeBounds() {
        if (readerRoot == null || controls == null || readerRoot.getWidth() == 0) return;
        FrameLayout.LayoutParams bookParams = (FrameLayout.LayoutParams)book.getLayoutParams();
        int readerTop = Math.max(safeTop, bookParams.topMargin), readerBottom = Math.max(safeBottom, bookParams.bottomMargin);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) controls.getLayoutParams();
        if (firstToolsButton != null) {
            FrameLayout.LayoutParams hint = (FrameLayout.LayoutParams) firstToolsButton.getLayoutParams();
            int left = safeLeft + dp(12), bottom = readerBottom + dp(12);
            if (hint.leftMargin != left || hint.bottomMargin != bottom) {
                hint.setMargins(left, 0, 0, bottom); firstToolsButton.setLayoutParams(hint);
            }
        }
        int width = Math.min(dp(560), Math.max(1, readerRoot.getWidth() - safeLeft - safeRight - dp(24)));
        if (params.width != width || params.bottomMargin != readerBottom + dp(12) || params.topMargin != readerTop + dp(12) ||
                params.leftMargin != safeLeft || params.rightMargin != safeRight) {
            params.width = width; params.setMargins(safeLeft, readerTop + dp(12), safeRight, readerBottom + dp(12)); controls.setLayoutParams(params);
        }
        if (status != null) {
            status.setMaxWidth(Math.min(dp(520), Math.max(1, readerRoot.getWidth() - safeLeft - safeRight - dp(24))));
            FrameLayout.LayoutParams notice = (FrameLayout.LayoutParams) status.getLayoutParams();
            int left = safeLeft + dp(12), top = readerTop + dp(12), right = safeRight + dp(12);
            if (notice.leftMargin != left || notice.topMargin != top || notice.rightMargin != right) {
                notice.setMargins(left, top, right, 0); status.setLayoutParams(notice);
            }
        }
        if (loadingNotice != null) {
            loadingMessage.setMaxWidth(Math.max(1, Math.min(dp(280), readerRoot.getWidth() - safeLeft - safeRight - dp(60))));
            FrameLayout.LayoutParams notice = (FrameLayout.LayoutParams) loadingNotice.getLayoutParams();
            int gravity = (controlsVisible ? Gravity.TOP : Gravity.BOTTOM) | Gravity.RIGHT;
            int left = safeLeft + dp(8), top = readerTop + dp(12), right = safeRight + dp(12), bottom = readerBottom + dp(12);
            if (notice.gravity != gravity || notice.leftMargin != left || notice.topMargin != top || notice.rightMargin != right || notice.bottomMargin != bottom) {
                notice.gravity = gravity; notice.setMargins(left, top, right, bottom); loadingNotice.setLayoutParams(notice);
            }
        }
        if (magnifierButton != null) {
            FrameLayout.LayoutParams button = (FrameLayout.LayoutParams) magnifierButton.getLayoutParams();
            int top = safeTop + dp(12), right = safeRight + dp(12);
            if (button.topMargin != top || button.rightMargin != right) {
                button.setMargins(0, top, right, 0); magnifierButton.setLayoutParams(button);
            }
        }
        positionJumpReturn(); positionPagePreview();
        syncMagnifierGeometry();
    }
    private void setLoading(boolean value) {
        book.setBusy(value); loadingNotice.setVisibility(value ? View.VISIBLE : View.GONE);
        if (value) { status.setText(""); status.setVisibility(View.GONE); }
    }
    private void showLoading(String message) { pauseJumpExpiry(); setLoading(true); loadingMessage.setText(message); }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused); if (focused) applyImmersiveMode();
    }
    @Override public void onBackPressed() {
        if (!handleReaderBack()) super.onBackPressed();
    }
    private boolean handleReaderBack() {
        if (controlsVisible && controlsPage != 0) { setControlsPage(0); return true; }
        if (controlsVisible) { setControlsVisible(false); return true; }
        if (magnifier != null) { closeMagnifier(); return true; }
        return false;
    }
    private void updateMagnifierButton() {
        if (magnifierButton == null || book == null) return;
        boolean visible = state != null && !controlsVisible && (magnifier == null || pullingMagnifier);
        if (firstToolsButton != null) firstToolsButton.setVisibility(
                visible && !pullingMagnifier && !book.isBusy() && book.isFrameReady() ? View.VISIBLE : View.GONE);
        magnifierButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        magnifierButton.setEnabled(visible && (pullingMagnifier || (!book.isBusy() && book.isFrameReady())));
    }
    private void openMagnifier() {
        if (state == null || book == null) return;
        float[] size = PageLayout.leaf(book.getWidth(), book.getHeight(), state.isSinglePage(), book.pageRatio());
        float x = book.getWidth() / 2f;
        if (!state.isSinglePage()) x += (state.focusedPage() == state.rightPage() ? 1 : -1) * size[0] / 2f;
        openMagnifierAt(book.getLeft() + x, book.getTop() + book.getHeight() / 2f);
    }
    private boolean openMagnifierAt(float targetX, float targetY) {
        if (magnifier != null || book == null || readerRoot == null) return false;
        book.interrupt(); PageSnapshot<Map<Integer, Bitmap>> snapshot = book.snapshot();
        if (snapshot == null) { Toast.makeText(this, Language.text("书页准备完成后可放大"), Toast.LENGTH_SHORT).show(); return false; }
        ReaderMagnifier created = null;
        try {
            created = new ReaderMagnifier(this, preferences, snapshot, book.getLeft(), book.getTop(), book.getWidth(), book.getHeight(),
                    safeLeft, safeTop, safeRight, safeBottom, bookCutoutTop, bookCutoutBottom, targetX, targetY, this::closeMagnifier, this::magnifierSplitChanged, feedback, book,
                    () -> documentFormat == DocumentFormat.PDF ? sidePageRatio : 0, readerRoot.getWidth(), readerRoot.getHeight(), displayedDetailLoader,
                    annotationLayer, this::toggleAnnotationMode, this::showAnnotations);
            if (!created.currentFixedFits(readerRoot.getWidth(), readerRoot.getHeight())) {
                created.close();
                Toast.makeText(this, Language.text("空间不足以保持书页宽度，请先裁边或选择悬浮放大镜"), Toast.LENGTH_LONG).show();
                return false;
            }
            readerRoot.setMotionEventSplittingEnabled(false);
            created.setElevation(dp(7)); readerRoot.addView(created, new FrameLayout.LayoutParams(-1, -1)); magnifier = created;
            if (created.usesScreenWidth()) magnifierSplitChanged();
            updateMagnifierButton();
            return true;
        } catch (RuntimeException | OutOfMemoryError error) {
            magnifier = null;
            if (created == null) snapshot.close(); else { readerRoot.removeView(created); created.close(); }
            readerRoot.setMotionEventSplittingEnabled(true);
            updateBookBounds();
            updateMagnifierButton();
            Toast.makeText(this, Language.text("放大镜暂不可用，请稍后重试"), Toast.LENGTH_SHORT).show();
            return false;
        }
    }
    private void syncMagnifierGeometry() {
        if (magnifier == null || book == null || readerRoot == null) return;
        // The book fills its parent inside these margins. Its measured bounds still describe the
        // previous placement when a mode switch requests layout for the book and lens together.
        FrameLayout.LayoutParams frame = (FrameLayout.LayoutParams)book.getLayoutParams();
        int width = readerRoot.getWidth() - frame.leftMargin - frame.rightMargin;
        int height = readerRoot.getHeight() - frame.topMargin - frame.bottomMargin;
        magnifier.updateGeometry(frame.leftMargin, frame.topMargin, width, height,
                safeLeft, safeTop, safeRight, safeBottom, bookCutoutTop, bookCutoutBottom);
    }
    private void closeMagnifier() {
        pendingMagnifierExcerpt = null;
        if (magnifier == null) return;
        annotationLayer.setMarking(false);
        splitRenderPending = false;
        ReaderMagnifier previous = magnifier; magnifier = null;
        if (readerRoot != null) { readerRoot.removeView(previous); readerRoot.setMotionEventSplittingEnabled(true); }
        previous.close();
        worker.execute(() -> { if (session != null) session.releaseDetailPage(); });
        updateBookBounds(); updateChromeBounds();
        pullingMagnifier = false; updateMagnifierButton();
    }
    private void refreshMagnifier() {
        if (magnifier == null || book == null) return;
        PageSnapshot<Map<Integer, Bitmap>> snapshot = book.snapshot();
        if (snapshot == null) return;
        ReaderMagnifier target = magnifier;
        if (target.replaceSnapshot(snapshot, displayedDetailLoader)) {
            // A crop can change the page geometry without changing split orientation.
            // Reconcile the book frame and magnifier against the newly presented snapshot.
            updateBookBounds(); updateChromeBounds();
        }
    }
    private void toggleAnnotationMode() {
        if (documentFormat == DocumentFormat.PDF && Build.VERSION.SDK_INT < 35) {
            Toast.makeText(this, Language.text("PDF 文字标记需要 Android 15 或更新版本"), Toast.LENGTH_LONG).show(); return;
        }
        boolean enabled = !annotationLayer.marking(); annotationLayer.setMarking(enabled);
        if (enabled) Toast.makeText(this, Language.text("在放大区或书页上拖动框选文字"), Toast.LENGTH_LONG).show();
    }
    private void refreshAnnotations() {
        annotations = annotationStore.load(sourceKey); refreshAnnotationPages(); annotationLayer.setMarks(annotations);
        if (magnifier != null) magnifier.invalidateAnnotations();
    }
    private void refreshAnnotationPages() {
        if (reflowOffsets == null) return;
        for (AnnotationStore.Mark note : annotations) {
            int offset = note.textOffset();
            if (offset >= 0) note.page = ReflowPages.pageForOffset(reflowOffsets, offset);
        }
    }
    private void selectAnnotation(Map<Integer, AnnotationLayer.Region> regions) {
        final int token = generation.get(); final String key = sourceKey;
        ArrayList<Integer> pages = new ArrayList<>(regions.keySet()); Collections.sort(pages);
        if (documentFormat.reflowable()) {
            ArrayList<AnnotationStore.Mark> selected = new ArrayList<>();
            for (int page : pages) {
                AnnotationLayer.Region region = regions.get(page);
                if (region.reflow == null) continue;
                AnnotationStore.Mark mark = region.reflow.select(page, region.touched, region.visible);
                if (mark != null) selected.add(mark);
            }
            showAnnotationSelection(selected, key, token); return;
        }
        if (Build.VERSION.SDK_INT < 35) return;
        worker.execute(() -> {
            ArrayList<AnnotationStore.Mark> selected = new ArrayList<>();
            try {
                for (int page : pages) {
                    if (generation.get() != token || session == null) return;
                    AnnotationLayer.Region region = regions.get(page);
                    PdfTextSelection.Result result = session.selectText(page, region.touched, region.visible, () -> generation.get() == token);
                    if (!result.text.isEmpty() && !result.lines.isEmpty()) selected.add(new AnnotationStore.Mark(page, result.text, "", result.lines));
                }
            } catch (RuntimeException error) {
                android.util.Log.w("FoldReader", "Could not select PDF text", error);
                runOnUiThread(() -> { if (generation.get() == token) Toast.makeText(this, Language.text("读取文字失败，请重试"), Toast.LENGTH_SHORT).show(); }); return;
            }
            runOnUiThread(() -> showAnnotationSelection(selected, key, token));
        });
    }
    private void showAnnotationSelection(List<AnnotationStore.Mark> selected, String key, int token) {
        if (generation.get() != token || isDestroyed() || !sourceKey.equals(key)) return;
        if (selected.isEmpty()) {
            Toast.makeText(this, documentFormat == DocumentFormat.PDF ? Language.text("未选中文字。请框住文字；图片扫描件需先 OCR") : Language.text("未选中文字，请框住文字后重试"), Toast.LENGTH_LONG).show(); return;
        }
        StringBuilder quote = new StringBuilder();
        for (AnnotationStore.Mark mark : selected) { if (quote.length() > 0) quote.append("\n\n"); quote.append(mark.text); }
        AnnotationDialogs.edit(this, ui, quote.toString(), "", false, comment -> {
            if (!sourceKey.equals(key)) return;
            for (AnnotationStore.Mark mark : selected) mark.comment = comment;
            annotationStore.save(key, selected); refreshAnnotations();
        }, null, null);
    }
    private void showAnnotations() {
        if (state == null) return;
        new NotesListDialog(this, ui, documentName, new ArrayList<>(annotations), this::openExcerpt,
                note -> AnnotationDialogs.edit(this, ui, note.text, note.comment, true,
                        comment -> { annotationStore.comment(note.id, comment); refreshAnnotations(); },
                        () -> { annotationStore.delete(note.id); refreshAnnotations(); }, this::showAnnotations))
                .show(this::exportAnnotations, (documentFormat != DocumentFormat.PDF || Build.VERSION.SDK_INT >= 35) ? () -> {
                    setControlsVisible(false);
                    if (magnifier == null) openMagnifier();
                    if (magnifier != null && !annotationLayer.marking()) toggleAnnotationMode();
                } : null);
    }
    private void openExcerpt(AnnotationStore.Mark note) {
        jumpToPage(note.page, note.textOffset()); setControlsVisible(false);
        if (magnifier != null) {
            pendingMagnifierExcerpt = note;
            aimMagnifierAtExcerpt();
        }
    }
    private void aimMagnifierAtExcerpt() {
        AnnotationStore.Mark note = pendingMagnifierExcerpt;
        if (note == null || magnifier == null || state == null || book.isBusy() || !book.isFrameReady()) return;
        pendingMagnifierExcerpt = null;
        int page = pageForLocation(note.page, note.textOffset());
        if (state.focusedPage() != page) return;
        RectF anchor = annotationLayer.excerptAnchor(note, page);
        if (anchor != null) magnifier.aimAtExcerpt(page, anchor.centerX(), anchor.centerY());
    }
    private void exportAnnotations(List<AnnotationStore.Mark> chosen) {
        if (chosen.isEmpty()) return;
        pendingExport = new ArrayList<>(chosen); pendingExportTitle = documentName; pendingExportSource = sourceKey;
        String name = documentName.replaceAll("[\\\\/:*?\"<>|]", "_");
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/markdown")
                .putExtra(Intent.EXTRA_TITLE, name + Language.text(" - 阅读笔记.md"));
        try { startActivityForResult(intent, EXPORT_NOTES); }
        catch (android.content.ActivityNotFoundException error) {
            pendingExport = null; pendingExportSource = null; Toast.makeText(this, Language.text("找不到保存文件的应用"), Toast.LENGTH_LONG).show();
        }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != EXPORT_NOTES) return;
        List<AnnotationStore.Mark> selected = pendingExport; String title = pendingExportTitle;
        pendingExport = null; pendingExportTitle = null; pendingExportSource = null;
        if (result != RESULT_OK || data == null || data.getData() == null || selected == null) return;
        Uri destination = data.getData();
        previewWorker.execute(() -> {
            try {
                try (OutputStream stream = getContentResolver().openOutputStream(destination);
                     OutputStreamWriter out = new OutputStreamWriter(stream, StandardCharsets.UTF_8)) {
                    out.write("# " + title.replace('\n', ' ').replace('\r', ' ') + "\n\n");
                    for (AnnotationStore.Mark note : selected) {
                        out.write(Language.text("## 第 ") + (note.page + 1) + Language.text(" 页\n\n"));
                        for (String line : note.text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)) out.write("> " + line + "\n");
                        if (!note.comment.isEmpty()) out.write(Language.text("\n批注：") + note.comment + "\n");
                        out.write("\n---\n\n");
                    }
                }
                runOnUiThread(() -> Toast.makeText(this, Language.text("笔记已导出"), Toast.LENGTH_SHORT).show());
            } catch (Exception error) {
                runOnUiThread(() -> Toast.makeText(this, Language.text("导出失败，请重新选择保存位置"), Toast.LENGTH_LONG).show());
            }
        });
    }
    private void loadMagnifierTile(int token, Map<Integer, PdfDetail> pdfPages, MagnifierTile tile, BooleanSupplier wanted, Consumer<Bitmap> completion) {
        final BooleanSupplier active = () -> wanted.getAsBoolean() && generation.get() == token;
        worker.execute(() -> {
            Bitmap result = null;
            try {
                if (active.getAsBoolean()) {
                    if (pdfPages == null) result = reflowSession.renderTile(tile, active);
                    else result = session.renderTile(tile, pdfPages.get(tile.page), active);
                }
            } catch (Exception | OutOfMemoryError error) {
                if (active.getAsBoolean()) android.util.Log.w("FoldReader", "Could not render document detail", error);
            }
            Bitmap image = result;
            runOnUiThread(() -> {
                if (active.getAsBoolean()) completion.accept(image);
                else { if (image != null) image.recycle(); completion.accept(null); }
            });
        });
    }
    private void addTrackballSlider(LinearLayout parent, String label, String hint, int initial, java.util.function.IntConsumer save) {
        LinearLayout body = settingsUi.settingsGroup(parent, label);
        LinearLayout controls = row();
        ImageButton less = settingsUi.icon("minus", Language.text("降低") + label); controls.addView(less);
        SeekBar slider = new SeekBar(this); slider.setMax(100); slider.setKeyProgressIncrement(1);
        slider.setProgressTintList(ColorStateList.valueOf(settingsUi.primary));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(settingsUi.tonal));
        slider.setThumbTintList(ColorStateList.valueOf(settingsUi.primary)); slider.setSplitTrack(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(48), 1);
        params.setMargins(dp(8), 0, dp(8), 0); controls.addView(slider, params);
        ImageButton more = settingsUi.icon("plus", Language.text("提高") + label); controls.addView(more); body.addView(controls);
        TextView status = settingsUi.text("", 13, false); body.addView(status);
        Runnable refresh = () -> {
            int value = slider.getProgress();
            status.setText(value + " / 100 · " + hint);
            slider.setContentDescription(label + "，" + value + "，" + hint);
            if (Build.VERSION.SDK_INT >= 30) slider.setStateDescription(value + " / 100");
            less.setEnabled(value > 0); more.setEnabled(value < 100);
        };
        less.setOnClickListener(view -> slider.setProgress(slider.getProgress() - 5));
        more.setOnClickListener(view -> slider.setProgress(slider.getProgress() + 5));
        slider.setProgress(initial); refresh.run();
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) { save.accept(progress); refresh.run(); }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
    }
    private LinearLayout row() {
        LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.HORIZONTAL); view.setGravity(Gravity.CENTER_VERTICAL); return view;
    }
    private Button toolbarButton(String label, String description, Runnable action) {
        Button button = settingsUi.button(label, false);
        button.setBackground(settingsUi.toggleBackground(false));
        button.setPadding(dp(6), dp(4), dp(6), dp(4));
        button.setMinWidth(dp(48)); button.setContentDescription(description);
        button.setOnClickListener(view -> action.run());
        return button;
    }
    private void addIcon(LinearLayout row, View icon, boolean gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(48), dp(48));
        if (gap) params.leftMargin = dp(8); row.addView(icon, params);
    }
    private void addQuickButton(LinearLayout row, View button, boolean gap) {
        boolean vertical = row.getOrientation() == LinearLayout.VERTICAL;
        LinearLayout.LayoutParams params = vertical ? new LinearLayout.LayoutParams(-1, -2) : new LinearLayout.LayoutParams(0, -2, 1);
        if (gap) { if (vertical) params.topMargin = dp(8); else params.leftMargin = dp(8); }
        row.addView(button, params);
    }
    private LinearLayout quickColumn(View control) {
        LinearLayout column = new LinearLayout(this); column.setOrientation(LinearLayout.VERTICAL);
        column.addView(control, new LinearLayout.LayoutParams(-2, -2)); return column;
    }
    private void syncQuickPdfWidth() {
        if (quickPairing == null || quickPdf == null || quickPdfColumn == null || quickPdfColumn.getVisibility() != View.VISIBLE) return;
        int width = Math.min(quickPairing.getWidth(), quickPdfColumn.getWidth());
        if (width <= 0) return;
        android.view.ViewGroup.LayoutParams params = quickPdf.getLayoutParams();
        if (params.width != width) { params.width = width; quickPdf.setLayoutParams(params); }
    }
    private void updateQuickGrid(int width) {
        if (width <= 0) return;
        boolean stacked = width < dp(360 * Math.max(1f, getResources().getConfiguration().fontScale));
        if (quickStacked != null && quickStacked == stacked) return;
        quickStacked = stacked;
        for (LinearLayout row : new LinearLayout[] {quickFirst, quickSecond}) {
            row.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            for (int i = 0; i < row.getChildCount(); i++) {
                LinearLayout.LayoutParams params = stacked ? new LinearLayout.LayoutParams(-1, -2) : new LinearLayout.LayoutParams(0, -2, 1);
                if (i > 0) { if (stacked) params.topMargin = dp(8); else params.leftMargin = dp(8); }
                row.getChildAt(i).setLayoutParams(params);
            }
        }
    }
    private Switch quickSwitch() {
        Switch toggle = new Switch(this); toggle.setTextSize(12); toggle.setTextColor(settingsUi.ink);
        toggle.setGravity(Gravity.CENTER_VERTICAL); toggle.setMinHeight(dp(48)); toggle.setMinimumWidth(0);
        toggle.setPadding(dp(3), 0, dp(3), 0); toggle.setSwitchPadding(dp(4)); toggle.setSwitchMinWidth(dp(32));
        toggle.setShowText(false); toggle.setBackground(settingsUi.toggleBackground(false));
        toggle.setThumbTintList(new ColorStateList(new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}}, new int[] {settingsUi.primary, settingsUi.outline}));
        toggle.setTrackTintList(new ColorStateList(new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}}, new int[] {settingsUi.primary, settingsUi.outline}));
        return toggle;
    }
    private Switch settingsSwitch(String label) {
        Switch toggle = quickSwitch(); toggle.setTextSize(13); toggle.setText(label); toggle.setPadding(0, 0, 0, 0);
        toggle.setTextColor(new ColorStateList(new int[][] {new int[] {-android.R.attr.state_enabled}, new int[] {}}, new int[] {settingsUi.secondary, settingsUi.ink}));
        return toggle;
    }
    private Button button(String text) {
        return ui.button(text, false);
    }
    private void openDocument(Uri uri, boolean restore) {
        closeMagnifier();
        sidePageRatio = 0;
        clearJumpHistory(); hidePagePreview();
        previewPdfFile = null;
        savePosition(); setControlsVisible(false); book.interrupt(); state = null; book.setState(null); book.setPages(new HashMap<>()); showLoading(Language.text("正在准备书页…"));
        reflowOffsets = null; reflowLastFocus = -1; reflowOpened = false; documentFormat = DocumentFormat.PDF;
        updateSettingsCategories();
        title.setText(uri == null ? Language.text("翻书示例") : Language.text("正在打开书籍")); updateControls();
        final int token = generation.incrementAndGet();
        final String key = uri == null ? "demo" : uri.toString();
        requestedSource = key;
        worker.execute(() -> {
            if (generation.get() != token) return;
            File staged = null;
            try {
                if (session != null) { session.close(); session = null; }
                if (reflowSession != null) { reflowSession.close(); reflowSession = null; }
                final LibraryStore.Book savedBook = uri == null ? null : library.find(key);
                String name = Language.text("原创示例 · 真实 PDF");
                if (uri == null) {
                    staged = File.createTempFile("fold-demo-", ".pdf", getCacheDir());
                    DemoPdf.create(staged);
                } else {
                    try (InputStream input = LibraryAccess.open(getApplicationContext(), savedBook, uri)) {
                        staged = DocumentFiles.copy(input, getCacheDir(), () -> generation.get() == token, ".bin");
                    }
                    name = savedBook == null ? Language.text("本地 PDF") : savedBook.title;
                    try (Cursor cursor = getContentResolver().query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                        if (cursor != null && cursor.moveToFirst()) { String found = cursor.getString(0); if (found != null && !found.trim().isEmpty()) name = found; }
                    } catch (RuntimeException ignored) { }
                }
                if (generation.get() != token) return;
                String mime = "";
                if (uri != null) try { mime = getContentResolver().getType(uri); } catch (RuntimeException ignored) { }
                DocumentFormat chosen = uri == null ? DocumentFormat.PDF : savedBook == null ? DocumentFormat.identify(name, mime) : library.format(key);
                if (chosen == DocumentFormat.UNKNOWN) throw new IOException("不支持此文件格式");
                final File thumbnailSource = chosen == DocumentFormat.PDF ? staged : null;
                if (chosen == DocumentFormat.PDF) session = new PdfSession(staged);
                else reflowSession = new ReflowSession(staged, chosen, () -> generation.get() == token);
                staged = null;
                final DocumentFormat format = chosen;
                final int count = format.reflowable() ? 1 : session.pageCount(); final String label = name;
                if (count < 1) throw new java.io.IOException(Language.text("文档没有页面"));
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) return;
                    sourceKey = key; documentName = label; coverAlone = PagePairingPreferences.load(preferences, key);
                    annotationLayer.setMarking(false); annotationLayer.setDetails(null); refreshAnnotations();
                    previewPdfFile = thumbnailSource;
                    documentFormat = format;
                    reflowOffsets = null; reflowLastFocus = -1; reflowOpened = false;
                    reflowAnchor = restore ? preferences.getInt(reflowKey(key), 0) : 0;
                    state = new SpreadState(count, coverAlone); updateSettingsCategories();
                    updateQuickModes();
                    int initial = key.equals("demo") && count > 2 ? 1 : 0;
                    if (format.reflowable()) initial = 0;
                    else if (restore && savedBook != null) initial = savedBook.page;
                    else if (restore && key.equals(preferences.getString("source", ""))) initial = preferences.getInt("page", initial);
                    state.jumpTo(initial);
                    if (uri != null && !format.reflowable()) library.opened(key, label, state.focusedPage(), count, System.currentTimeMillis());
                    book.setState(state); title.setText(label); title.setContentDescription(label + Language.text("，切换最近阅读")); renderCurrent();
                    if (format == DocumentFormat.EPUB) Toast.makeText(this, Language.text("EPUB 文字试读：插图、复杂样式和固定版式暂不支持"), Toast.LENGTH_LONG).show();
                });
            } catch (Exception | OutOfMemoryError error) {
                if (session != null) { session.close(); session = null; }
                if (reflowSession != null) { reflowSession.close(); reflowSession = null; }
                String message = error.getMessage();
                final String detail = message != null && (message.startsWith("EPUB") || message.startsWith("暂不支持") || message.startsWith("文本") || message.startsWith("文件不像") || message.startsWith("不支持")) ? message : Language.text("无法打开此文档，请重新选择书籍或打开示例。");
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) return;
                    status.setText(Language.documentError(detail)); status.setVisibility(View.VISIBLE); title.setText(Language.text("打开失败")); setLoading(false); updateControls(); setControlsVisible(true); setSettingsExpanded(true);
                });
            } finally { if (staged != null) staged.delete(); }
        });
    }
    private void renderCurrent() { renderCurrent(false); }
    private void renderCurrent(boolean jumping) {
        if (state == null || book == null || book.getWidth() <= 0 || book.getHeight() <= 0 || isDestroyed()) return;
        if (documentFormat.reflowable()) { renderReflow(jumping); return; }
        book.interrupt();
        boolean single = mode == 1 || (mode == 0 && readerRoot.getWidth() / getResources().getDisplayMetrics().density < 600);
        if (single != state.isSinglePage()) state.setSinglePage(single);
        final String profile = pageProfile();
        final PageLayout.Settings pageSettings = loadPageSettings(profile);
        final PdfPageSections.Settings sections = loadPdfSections(profile);
        final PdfImageFilter.Settings filter = PdfFilterPreferences.load(preferences, sourceKey);
        boolean side = magnifier != null && magnifier.sideLayout(readerRoot.getWidth(), readerRoot.getHeight());
        book.setPageRatio(side && sidePageRatio > 0 ? sidePageRatio : PdfPageSections.effectiveRatio(sections, pageSettings.ratio));
        final int width = book.rasterWidth(), height = book.rasterHeight();
        final int aspectPage = state.leftPage() >= 0 ? state.leftPage() : state.rightPage();
        final int first = Math.max(0, (state.leftPage() < 0 ? -1 : state.leftPage()) - 2);
        final int last = Math.min(state.pageCount - 1, (state.leftPage() < 0 ? -1 : state.leftPage()) + 3);
        final int token = generation.incrementAndGet();
        showLoading(jumping ? Language.text("正在跳转…") : Language.text("正在准备书页…")); updateControls(); savePosition();
        worker.execute(() -> {
            if (generation.get() != token || session == null) return;
            try {
                PdfSession.RenderedSpread result = session.renderSpread(first, last, aspectPage, width, height,
                        pageSettings, sections, filter, () -> generation.get() == token);
                float resultAspect = result.contentRatio > 0
                        ? SplitViewport.pageRatio(pageSettings.ratio, sections.enabled, result.contentRatio) : 0;
                runOnUiThread(() -> {
                    try {
                        if (generation.get() != token || isDestroyed()) return;
                        boolean activeSide = magnifier != null && magnifier.sideLayout(readerRoot.getWidth(), readerRoot.getHeight());
                        if (resultAspect > 0 && Float.compare(resultAspect, sidePageRatio) != 0) {
                            sidePageRatio = resultAspect;
                            if (magnifier != null && magnifier.usesScreenWidth() && !activeSide) {
                                if (!magnifier.currentFixedFits(readerRoot.getWidth(), readerRoot.getHeight())) {
                                    closeMagnifier();
                                    Toast.makeText(this, Language.text("裁边后空间不足以保持书页宽度，已关闭固定放大区"), Toast.LENGTH_LONG).show();
                                    renderCurrent(); return;
                                }
                                FrameLayout.LayoutParams before = (FrameLayout.LayoutParams)book.getLayoutParams();
                                int oldTop = before.topMargin, oldBottom = before.bottomMargin;
                                magnifier.contentRatioChanged();
                                FrameLayout.LayoutParams after = (FrameLayout.LayoutParams)book.getLayoutParams();
                                if (after.topMargin != oldTop || after.bottomMargin != oldBottom) return;
                            }
                            if (activeSide) {
                                int oldMargin = ((FrameLayout.LayoutParams)book.getLayoutParams()).leftMargin;
                                updateBookBounds();
                                if (((FrameLayout.LayoutParams)book.getLayoutParams()).leftMargin == oldMargin) renderCurrent();
                                return;
                            }
                        }
                        Map<Integer, PdfDetail> details = result.details;
                        displayedDetailLoader = (tile, wanted, done) -> loadMagnifierTile(token, details, tile, wanted, done);
                        annotationLayer.setDetails(details);
                        readyGate.await(token);
                        book.setPages(result.images.retain(), result.bodies);
                        finishReadyFrame();
                    } finally { result.close(); }
                });
            } catch (Exception | OutOfMemoryError error) {
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) return;
                    status.setText(Language.text("书页暂时无法显示，可切换布局重试或重新选择 PDF。")); status.setVisibility(View.VISIBLE);
                    setLoading(false); book.setBusy(true); updateControls(); setControlsVisible(true); setSettingsExpanded(true); armJumpExpiry();
                });
            }
        });
    }
    private void renderReflow(boolean jumping) {
        noteReflowFocus(); book.interrupt();
        final boolean single = mode == 1 || (mode == 0 && readerRoot.getWidth() / getResources().getDisplayMetrics().density < 600);
        book.setPageRatio(0);
        float[] leaf = PageLayout.leaf(book.getWidth(), book.getHeight(), single, 0);
        int[] raster = PageLayout.raster(leaf[0], leaf[1]); final int width = raster[0], height = raster[1];
        float rasterScale = width / leaf[0];
        final float font = Math.max(1, textStyle.size * getResources().getDisplayMetrics().scaledDensity * rasterScale);
        final int padding = Math.max(0, Math.round(dp(18) * rasterScale));
        final int paper = textStyle.paperColor(ui.surface), ink = textStyle.inkColor(ui.surface, ui.ink), anchor = reflowAnchor;
        final String family = textStyle.family(); final float spacing = textStyle.lineSpacing();
        final int token = generation.incrementAndGet();
        showLoading(jumping ? Language.text("正在跳转…") : Language.text("正在准备书页…")); updateControls();
        worker.execute(() -> {
            if (generation.get() != token || reflowSession == null) return;
            try {
                int[] pages = reflowSession.configure(width, height, font, padding, paper, ink, family, spacing, () -> generation.get() == token);
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) return;
                    boolean changedLayout = reflowOffsets != pages || state.pageCount != pages.length || state.isSinglePage() != single;
                    reflowOffsets = pages; refreshAnnotationPages();
                    if (changedLayout) {
                        cancelPageScrub(); state = new SpreadState(pages.length, coverAlone); state.setSinglePage(single);
                        state.jumpTo(ReflowPages.pageForOffset(pages, anchor)); reflowLastFocus = state.focusedPage(); book.setState(state);
                    }
                    if (!reflowOpened && !"demo".equals(sourceKey)) {
                        library.opened(sourceKey, documentName, state.focusedPage(), pages.length, System.currentTimeMillis()); reflowOpened = true;
                    }
                    savePosition(); updateControls();
                    final int first = Math.max(0, (state.leftPage() < 0 ? -1 : state.leftPage()) - 2);
                    final int last = Math.min(state.pageCount - 1, (state.leftPage() < 0 ? -1 : state.leftPage()) + 3);
                    worker.execute(() -> {
                        if (generation.get() != token || reflowSession == null) return;
                        Map<Integer, Bitmap> result = new HashMap<>();
                        Map<Integer, ReflowDetail> details = new HashMap<>();
                        try {
                            for (int page = first; page <= last; page++) {
                                if (generation.get() != token) { recycle(result); return; }
                                result.put(page, reflowSession.render(page, width, height, () -> generation.get() == token));
                                details.put(page, reflowSession.detail(page));
                            }
                            Bitmap blankPaper = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
                            blankPaper.eraseColor(paper); result.put(-1, blankPaper);
                            runOnUiThread(() -> {
                                if (generation.get() != token || isDestroyed()) { recycle(result); return; }
                                displayedDetailLoader = (tile, wanted, done) -> loadMagnifierTile(token, null, tile, wanted, done);
                                annotationLayer.setReflowDetails(details);
                                readyGate.await(token); book.setPages(result); finishReadyFrame();
                            });
                        } catch (Exception | OutOfMemoryError error) { recycle(result); reflowError(token); }
                    });
                });
            } catch (Exception | OutOfMemoryError error) { reflowError(token); }
        });
    }
    private void reflowError(int token) {
        runOnUiThread(() -> {
            if (generation.get() != token || isDestroyed()) return;
            status.setText(Language.text("文字书页暂时无法排版，可调整布局或重新选择文件。")); status.setVisibility(View.VISIBLE);
            setLoading(false); book.setBusy(true); updateControls(); setControlsVisible(true); setSettingsExpanded(true); armJumpExpiry();
        });
    }
    private void finishReadyFrame() {
        if (book == null || !readyGate.complete(generation.get(), book.isFrameReady())) return;
        setLoading(false); status.setText(""); status.setVisibility(View.GONE);
        if (!preferences.getBoolean("fullscreenHintShown", false)) {
            Toast.makeText(this, Language.text("轻点屏幕中间显示工具栏，可选择横屏"), Toast.LENGTH_LONG).show();
            preferences.edit().putBoolean("fullscreenHintShown", true).apply();
        }
        updateControls();
        refreshMagnifier();
        aimMagnifierAtExcerpt();
        updateJumpReturn(); armJumpExpiry();
    }
    private void waitForReadyFrame() {
        if (state == null || book.isBusy() || book.isFrameReady()) return;
        if (magnifier != null && magnifier.resizingSplit()) { splitRenderPending = true; return; }
        readyGate.await(generation.get()); showLoading(Language.text("正在准备书页…")); updateControls();
    }
    private static void recycle(Map<Integer, Bitmap> images) { for (Bitmap image : images.values()) image.recycle(); }
    private String screenOrientation() {
        if (readerRoot == null || readerRoot.getWidth() <= 0 || readerRoot.getHeight() <= 0)
            return PageLayout.orientationKey(book.getWidth(), book.getHeight());
        return SplitViewport.orientationKey(readerRoot.getWidth(), readerRoot.getHeight(), bookCutoutLeft, bookCutoutTop, bookCutoutRight, bookCutoutBottom);
    }
    private String pageProfile() {
        // A magnifier split must not switch a portrait book to the landscape crop profile.
        return "page." + sourceKey.length() + ":" + sourceKey + "." + screenOrientation() + ".";
    }
    private String globalPageProfile() { return PageSettingsPreferences.globalProfile(screenOrientation()); }
    private PageLayout.Settings loadPageSettings(String key) {
        return PageSettingsPreferences.loadBook(preferences, key).withScanWidth(PageSettingsPreferences.scanWidth(preferences, sourceKey));
    }
    private PdfPageSections.Settings loadPdfSections(String key) {
        return PdfSectionsPreferences.load(preferences, key);
    }
    private void showCropSettings() { showCropSettings(false); }
    private void showCropSettings(boolean global) {
        if (state == null || book.getWidth() <= 0 || book.getHeight() <= 0) return;
        book.interrupt();
        final String profile = global ? globalPageProfile() : pageProfile();
        final int token = generation.get(), page = state.focusedPage();
        final CropDialog editor = new CropDialog(this, loadPageSettings(profile), book.getWidth(), book.getHeight(), state.isSinglePage(), loadPdfSections(profile).enabled,
                (global ? PdfImageFilter.defaults() : PdfFilterPreferences.load(preferences, sourceKey)).enabled(),
                "landscape".equals(screenOrientation()) ? Language.text("横屏") : Language.text("竖屏"), page + 1, value -> {
                    PageSettingsPreferences.save(preferences, profile, value);
                    setControlsVisible(false); renderCurrent();
                });
        cropDialog = editor;
        if (global && documentFormat != DocumentFormat.PDF) { editor.previewUnavailable(); return; }
        worker.execute(() -> {
            if (!editor.isOpen() || generation.get() != token || session == null) return;
            try {
                PdfSession.Preview preview = session.preview(page);
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) { preview.image.recycle(); editor.previewFailed(); }
                    else editor.setPreview(preview);
                });
            } catch (Exception | OutOfMemoryError error) { runOnUiThread(editor::previewFailed); }
        });
    }
    private void showScanAspect() {
        if (state == null || documentFormat != DocumentFormat.PDF || book.getWidth() <= 0 || book.getHeight() <= 0) return;
        book.interrupt();
        final String key = sourceKey, profile = pageProfile();
        final int token = generation.get(), page = state.focusedPage();
        final PageLayout.Settings settings = loadPageSettings(profile);
        final PdfPageSections.Settings sections = loadPdfSections(profile);
        final PdfImageFilter.Settings filter = PdfFilterPreferences.load(preferences, key);
        final ScanAspectDialog editor = new ScanAspectDialog(this, settings, sections, book.getWidth(), book.getHeight(),
                readerRoot.getHeight(), state.isSinglePage(), page + 1, value -> {
                    PageSettingsPreferences.saveScanWidth(preferences, key, value);
                    setControlsVisible(false); renderCurrent();
                });
        scanAspectDialog = editor;
        worker.execute(() -> {
            if (!editor.isOpen() || generation.get() != token || session == null) return;
            try {
                PdfSession.Preview value = session.preview(page);
                PdfSectionsDialog.PreparedPreview prepared;
                try { prepared = PdfSectionsDialog.preparePreview(value, settings, page, filter); }
                catch (RuntimeException | OutOfMemoryError error) { value.image.recycle(); throw error; }
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) { prepared.image.recycle(); editor.previewFailed(); }
                    else editor.setPreview(prepared);
                });
            } catch (Exception | OutOfMemoryError error) { runOnUiThread(editor::previewFailed); }
        });
    }
    private void showPdfSections() { showPdfSections(false); }
    private void showPdfSections(boolean global) {
        if (state == null || book.getWidth() <= 0 || book.getHeight() <= 0) return;
        book.interrupt();
        final String profile = global ? globalPageProfile() : pageProfile(); final int token = generation.get(), page = state.focusedPage();
        final PageLayout.Settings pageSettings = loadPageSettings(profile);
        final PdfImageFilter.Settings filter = global ? PdfImageFilter.defaults() : PdfFilterPreferences.load(preferences, sourceKey);
        final PdfSectionsDialog editor = new PdfSectionsDialog(this, loadPdfSections(profile), pageSettings,
                book.getWidth(), book.getHeight(), state.isSinglePage(),
                "landscape".equals(screenOrientation()) ? Language.text("横屏") : Language.text("竖屏"), page + 1, value -> {
                    PdfSectionsPreferences.save(preferences, profile, value);
                    setControlsVisible(false); renderCurrent();
                });
        sectionsDialog = editor;
        if (global && documentFormat != DocumentFormat.PDF) { editor.previewUnavailable(); return; }
        worker.execute(() -> {
            if (!editor.isOpen() || generation.get() != token || session == null) return;
            try {
                PdfSession.Preview value = session.preview(page);
                PdfSectionsDialog.PreparedPreview prepared;
                try { prepared = PdfSectionsDialog.preparePreview(value, pageSettings, page, filter); }
                catch (RuntimeException | OutOfMemoryError error) { value.image.recycle(); throw error; }
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) { prepared.image.recycle(); editor.previewFailed(); }
                    else editor.setPreview(prepared);
                });
            } catch (Exception | OutOfMemoryError error) { runOnUiThread(editor::previewFailed); }
        });
    }
    private void showPdfFilter() { showPdfFilter(false); }
    private void showPdfFilter(boolean global) {
        if (state == null || book.getWidth() <= 0 || book.getHeight() <= 0) return;
        book.interrupt();
        final String source = sourceKey, profile = global ? globalPageProfile() : pageProfile(); final int token = generation.get(), page = state.focusedPage();
        final PageLayout.Settings pageSettings = loadPageSettings(profile);
        final PdfImageFilter.Settings globalColor = PdfFilterPreferences.globalPreset(preferences, 1), globalGray = PdfFilterPreferences.globalPreset(preferences, 2);
        final PdfImageFilter.Settings color = global ? globalColor : PdfFilterPreferences.bookPreset(preferences, source, 1);
        final PdfImageFilter.Settings gray = global ? globalGray : PdfFilterPreferences.bookPreset(preferences, source, 2);
        final int initial = global ? 1 : PdfFilterPreferences.load(preferences, source).mode;
        final PdfFilterDialog editor = new PdfFilterDialog(this, initial, color, gray,
                global ? PdfFilterPreferences.defaultPreset(1) : globalColor, global ? PdfFilterPreferences.defaultPreset(2) : globalGray,
                book.getHeight(), page + 1, global, (mode, colorDraft, grayDraft, colorChanged, grayChanged) -> {
                    if (global) PdfFilterPreferences.savePresets(preferences, colorDraft, grayDraft);
                    else PdfFilterPreferences.saveBook(preferences, source, mode, colorDraft, grayDraft, colorChanged, grayChanged);
                    setControlsVisible(false); renderCurrent();
                });
        filterDialog = editor;
        if (global && documentFormat != DocumentFormat.PDF) { editor.previewUnavailable(); return; }
        worker.execute(() -> {
            if (!editor.isOpen() || generation.get() != token || session == null) return;
            try {
                PdfSession.Preview value = session.preview(page);
                PdfFilterDialog.PreparedPreview prepared = PdfFilterDialog.preparePreview(value, pageSettings, page);
                runOnUiThread(() -> {
                    if (generation.get() != token || isDestroyed()) { prepared.release(); editor.previewFailed(); }
                    else editor.setPreview(prepared);
                });
            } catch (Exception | OutOfMemoryError error) { runOnUiThread(editor::previewFailed); }
        });
    }
    private void updateControls() {
        if (previous == null) return;
        bookmarksButton.setEnabled(state != null && (!documentFormat.reflowable() || reflowOffsets != null));
        notesButton.setEnabled(state != null);
        boolean ready = state != null && !book.isBusy() && !pageScrub.active();
        updateMagnifierButton();
        updateQuickModes();
        cropSettings.setEnabled(state != null); pdfSectionsSettings.setEnabled(state != null); pdfFilterSettings.setEnabled(state != null);
        previous.setEnabled(ready && state.canTurn(-1)); next.setEnabled(ready && state.canTurn(1)); position.setEnabled(ready);
        readingProgress.setEnabled(state != null && state.pageCount > 1);
        if (state == null) { position.setText("—"); readingProgress.setMax(0); readingProgress.setProgress(0); return; }
        int left = state.leftPage(), right = state.rightPage();
        String range = left < 0 ? Integer.toString(right + 1) : right < 0 ? Integer.toString(left + 1) : (left + 1) + "–" + (right + 1);
        readingProgress.setMax(state.pageCount - 1); readingProgress.setKeyProgressIncrement(1);
        if (pageScrub.active()) showScrubTarget(readingProgress.getProgress());
        else {
            position.setText(Language.text("跳页  ") + range + " / " + state.pageCount); position.setContentDescription(Language.text("第 ") + range + Language.text(" 页，共 ") + state.pageCount + Language.text(" 页，点击跳页或管理书签"));
            readingProgress.setProgress(state.focusedPage()); updateSeekDescription(state.focusedPage());
        }
        book.setContentDescription(documentName + Language.text("，第 ") + range + Language.text(" 页。双击显示或收起工具栏，也可向前或向后翻页。"));
    }
    private void showScrubTarget(int page) {
        if (state == null) return;
        position.setText(Language.text("跳至 ") + (page + 1) + " / " + state.pageCount);
        position.setContentDescription(Language.text("目标第 ") + (page + 1) + Language.text(" 页，共 ") + state.pageCount + Language.text(" 页，松开后跳转"));
        updateSeekDescription(page);
    }
    private void updateSeekDescription(int page) {
        String value = Language.text("第 ") + (page + 1) + Language.text(" 页，共 ") + state.pageCount + Language.text(" 页");
        readingProgress.setContentDescription(Language.text("拖动选择页码，松开后跳转。") + value);
        if (Build.VERSION.SDK_INT >= 30) readingProgress.setStateDescription(value);
    }
    private void requestPagePreview(int page) {
        if (state == null || !pageScrub.active() || pagePreview == null || page < 0 || page >= state.pageCount) return;
        if (pagePreviews.request(page)) {
            pagePreviewImage.setImageDrawable(null); pagePreviewLabel.setText(Language.text("第 ") + (page + 1) + Language.text(" 页 · 预览中"));
        }
        pagePreview.setVisibility(View.VISIBLE); positionPagePreview(); schedulePagePreview();
    }
    private void schedulePagePreview() {
        if (readerRoot == null || previewScheduled || !pagePreviews.canBegin() || !pageScrub.active()) return;
        previewScheduled = true; readerRoot.postDelayed(startPreview, 100);
    }
    private void dispatchPagePreview() {
        previewScheduled = false;
        if (!pageScrub.active() || state == null || book == null || book.getWidth() < 1 || book.getHeight() < 1) return;
        final PagePreviewState.Request request = pagePreviews.begin(); if (request == null) return;
        final SpreadState requestedState = state; final int token = generation.get(); final boolean text = documentFormat.reflowable();
        final File pdfSource = previewPdfFile;
        float[] leaf = PageLayout.leaf(book.getWidth(), book.getHeight(), state.isSinglePage(), book.pageRatio());
        float scale = Math.min(Math.min(dp(112), 320) / leaf[0], Math.min(dp(140), 400) / leaf[1]);
        final int width = Math.max(1, Math.round(leaf[0] * scale)), height = Math.max(1, Math.round(leaf[1] * scale));
        final java.util.function.BooleanSupplier active = () -> pagePreviews.current(request) && generation.get() == token;
        try {
            if (!text) pdfPreviewStarted = true;
            (text ? worker : previewWorker).execute(() -> {
                Bitmap image = null;
                try {
                    if (active.getAsBoolean()) {
                        if (text && reflowSession != null) image = reflowSession.render(request.page, width, height, active);
                        else if (!text && pdfSource != null) {
                            if (thumbnailSession == null || !thumbnailSession.matches(pdfSource)) {
                                closeThumbnailSession(); thumbnailSession = new PdfThumbnailSession(pdfSource);
                            }
                            if (active.getAsBoolean()) image = thumbnailSession.render(request.page, width, height, active);
                        }
                    }
                } catch (Exception | OutOfMemoryError ignored) { }
                final Bitmap result = image;
                runOnUiThread(() -> {
                    boolean valid = !isDestroyed() && state == requestedState && pageScrub.active() && active.getAsBoolean();
                    if (valid) {
                        pagePreviewImage.setImageBitmap(result);
                        pagePreviewLabel.setText(Language.text("第 ") + (request.page + 1) + Language.text(" 页") + (result == null ? Language.text(" · 无预览") : text ? "" : Language.text(" · 原页")));
                    } else if (result != null) result.recycle();
                    boolean again = pagePreviews.finish(request);
                    if (again && !isDestroyed() && pageScrub.active()) schedulePagePreview();
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException stopped) { if (!text) pdfPreviewStarted = false; pagePreviews.finish(request); }
    }
    private void closeThumbnailSession() {
        if (thumbnailSession != null) { try { thumbnailSession.close(); } catch (RuntimeException ignored) { } thumbnailSession = null; }
    }
    private void hidePagePreview() {
        pagePreviews.hide();
        if (readerRoot != null) readerRoot.removeCallbacks(startPreview);
        previewScheduled = false;
        if (pdfPreviewStarted) {
            pdfPreviewStarted = false;
            try { previewWorker.execute(this::closeThumbnailSession); } catch (java.util.concurrent.RejectedExecutionException ignored) { }
        }
        if (pagePreviewImage != null) pagePreviewImage.setImageDrawable(null);
        if (pagePreview != null) pagePreview.setVisibility(View.GONE);
    }
    private void positionPagePreview() {
        if (readerRoot == null || pagePreview == null || readingProgress == null || pagePreview.getVisibility() != View.VISIBLE ||
                readerRoot.getWidth() <= 0 || readingProgress.getWidth() <= 0) return;
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams)pagePreview.getLayoutParams();
        FrameLayout.LayoutParams page = (FrameLayout.LayoutParams)book.getLayoutParams();
        int readerTop = Math.max(safeTop, page.topMargin), readerBottom = Math.max(safeBottom, page.bottomMargin);
        int desiredWidth = Math.min(dp(124), Math.max(1, readerRoot.getWidth() - safeLeft - safeRight - dp(16)));
        int desiredHeight = Math.min(dp(174), Math.max(1, readerRoot.getHeight() - readerTop - readerBottom - dp(16)));
        if (params.width != desiredWidth || params.height != desiredHeight) {
            params.width = desiredWidth; params.height = desiredHeight; pagePreview.setLayoutParams(params);
        }
        int[] root = new int[2], bar = new int[2]; readerRoot.getLocationOnScreen(root); readingProgress.getLocationOnScreen(bar);
        int width = desiredWidth, height = desiredHeight;
        float fraction = readingProgress.getMax() == 0 ? 0 : pagePreviews.page() / (float)readingProgress.getMax();
        float track = Math.max(0, readingProgress.getWidth() - readingProgress.getPaddingLeft() - readingProgress.getPaddingRight());
        float target = bar[0] - root[0] + readingProgress.getPaddingLeft() + fraction * track;
        float minX = safeLeft + dp(8), maxX = Math.max(minX, readerRoot.getWidth() - safeRight - dp(8) - width);
        float minY = readerTop + dp(8), maxY = Math.max(minY, readerRoot.getHeight() - readerBottom - dp(8) - height);
        float above = bar[1] - root[1] - height - dp(8), below = bar[1] - root[1] + readingProgress.getHeight() + dp(8);
        float y = above >= minY ? above : below <= maxY ? below : Math.max(minY, Math.min(maxY, above));
        pagePreview.setX(Math.max(minX, Math.min(maxX, target - width / 2f))); pagePreview.setY(Math.max(minY, Math.min(maxY, y)));
    }
    private void pauseJumpExpiry() {
        if (jumpHistory.expire(SystemClock.uptimeMillis())) updateJumpReturn();
        jumpHistory.pause(); if (readerRoot != null) readerRoot.removeCallbacks(expireJump);
    }
    private void armJumpExpiry() {
        if (!jumpHistory.active() || readerRoot == null || pageScrub.active() || seekTouching ||
                (pageDialog != null && pageDialog.isShowing()) || (book != null && book.isBusy() && loadingNotice != null && loadingNotice.getVisibility() == View.VISIBLE)) return;
        readerRoot.removeCallbacks(expireJump); jumpHistory.arm(SystemClock.uptimeMillis()); readerRoot.postDelayed(expireJump, JumpHistory.IDLE_MS);
    }
    private void expireJumpHistory() { if (jumpHistory.expire(SystemClock.uptimeMillis())) updateJumpReturn(); }
    private void clearJumpHistory() {
        if (readerRoot != null) readerRoot.removeCallbacks(expireJump);
        jumpHistory.clear(); updateJumpReturn();
    }
    private void updateJumpReturn() {
        if (jumpReturnButton == null) return;
        JumpHistory.Origin origin = jumpHistory.origin();
        if (origin == null || state == null) { jumpReturnButton.setVisibility(View.GONE); return; }
        int page = pageForLocation(origin.page, origin.textOffset);
        jumpReturnButton.setText(Language.text("回到第 ") + (page + 1) + Language.text(" 页"));
        jumpReturnButton.setContentDescription(Language.text("回到本次连续跳转前的第 ") + (page + 1) + Language.text(" 页"));
        jumpReturnButton.setVisibility(View.VISIBLE); positionJumpReturn();
    }
    private void positionJumpReturn() {
        if (readerRoot == null || jumpReturnButton == null || jumpReturnButton.getVisibility() != View.VISIBLE || readerRoot.getWidth() <= 0) return;
        int height = jumpReturnButton.getHeight() > 0 ? jumpReturnButton.getHeight() : dp(48);
        int maxWidth = Math.max(dp(48), readerRoot.getWidth() - safeLeft - safeRight - dp(24));
        if (jumpReturnButton.getMaxWidth() != maxWidth) jumpReturnButton.setMaxWidth(maxWidth);
        FrameLayout.LayoutParams page = (FrameLayout.LayoutParams)book.getLayoutParams();
        int readerTop = Math.max(safeTop, page.topMargin), readerBottom = Math.max(safeBottom, page.bottomMargin);
        float minY = readerTop + dp(8), maxY = Math.max(minY, readerRoot.getHeight() - readerBottom - height - dp(8));
        float y = controlsVisible && controls != null && controls.getHeight() > 0 ? controls.getY() - height - dp(8) : maxY;
        jumpReturnButton.setX(safeLeft + dp(12)); jumpReturnButton.setY(Math.max(minY, Math.min(maxY, y)));
    }
    private void returnToJumpOrigin() {
        JumpHistory.Origin origin = jumpHistory.take();
        if (readerRoot != null) readerRoot.removeCallbacks(expireJump);
        updateJumpReturn(); if (origin == null || state == null) return;
        navigateToPage(pageForLocation(origin.page, origin.textOffset), origin.textOffset);
    }
    private int pageForLocation(int page, int textOffset) {
        return textOffset >= 0 && documentFormat.reflowable() && reflowOffsets != null ?
                ReflowPages.pageForOffset(reflowOffsets, textOffset) : Math.max(0, Math.min(state.pageCount - 1, page));
    }
    private void navigateToPage(int target, int textOffset) {
        pendingMagnifierExcerpt = null;
        book.interrupt();
        boolean changed = PageScrub.jump(state, target);
        if (textOffset >= 0 && documentFormat.reflowable() && reflowOffsets != null) {
            reflowAnchor = textOffset; reflowLastFocus = state.focusedPage();
        }
        if (changed || (book.isBusy() && loadingNotice.getVisibility() != View.VISIBLE)) renderCurrent(true);
        else { savePosition(); updateControls(); }
    }
    private void cancelPageScrub() {
        if (pageScrub.active()) { pageScrub.cancel(); seekTouching = false; hidePagePreview(); updateControls(); armJumpExpiry(); }
    }
    private void jumpToPage(int page) {
        jumpToPage(page, -1);
    }
    private void jumpToPage(int page, int textOffset) {
        if (state == null) return;
        jumpHistory.expire(SystemClock.uptimeMillis());
        int target = pageForLocation(page, textOffset);
        if (target != state.focusedPage()) {
            noteReflowFocus(); pauseJumpExpiry();
            jumpHistory.record(state.focusedPage(), documentFormat.reflowable() && reflowOffsets != null ? reflowAnchor : -1);
        }
        navigateToPage(target, textOffset);
        updateJumpReturn(); armJumpExpiry();
    }
    private void jumpDialog() {
        if (state == null) return;
        pauseJumpExpiry();
        book.interrupt();
        LinearLayout content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(dp(24), dp(8), dp(24), dp(8));
        ReaderUi.Choices unit = settingsUi.choices(new String[] {Language.text("页码"), Language.text("百分比")}, 0);
        content.addView(unit);
        TextView hint = ui.text("", 14, false); hint.setPadding(0, dp(8), 0, dp(8)); content.addView(hint);
        EditText input = new EditText(this); ui.field(input); input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER); content.addView(input);
        Runnable describe = () -> {
            boolean percent = unit.selected() == 1;
            int current = state.focusedPage();
            long progress = state.pageCount == 1 ? 100 : Math.round(current * 100.0 / (state.pageCount - 1));
            hint.setText(percent ? Language.text("当前位置 ") + progress + Language.text("% · 可输入 0–100") :
                    Language.text("当前第 ") + (current + 1) + Language.text(" 页 · 共 ") + state.pageCount + Language.text(" 页"));
            input.setHint(percent ? Language.text("百分比（%）") : Language.text("页码"));
            input.setContentDescription(percent ? Language.text("目标百分比") : Language.text("目标页码"));
        };
        unit.setOnCheckedChangeListener((group, id) -> { input.setText(""); input.setError(null); describe.run(); });
        describe.run();
        ScrollView scroll = new ScrollView(this); scroll.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(Language.text("跳转位置")).setView(scroll)
                .setNegativeButton(Language.text("取消"), null).setNeutralButton(Language.text("本书书签"), (unused, which) -> showBookmarks())
                .setPositiveButton(Language.text("前往"), null).create();
        dialog.setOnShowListener(ignored -> {
            ui.styleDialog(dialog, 420);
            Runnable go = () -> {
                boolean percent = unit.selected() == 1;
                int min = percent ? 0 : 1, max = percent ? 100 : state.pageCount;
                try {
                    int value = Integer.parseInt(input.getText().toString().trim());
                    if (value < min || value > max) throw new NumberFormatException();
                    int page = percent ? (int)Math.round((state.pageCount - 1) * (value / 100.0)) : value - 1;
                    jumpToPage(page); dialog.dismiss(); setControlsVisible(false);
                } catch (NumberFormatException invalid) {
                    input.setError(Language.text("请输入 ") + min + "–" + max + Language.text(" 之间的整数"));
                }
            };
            input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
            input.setOnEditorActionListener((view, action, event) -> {
                if (action != android.view.inputmethod.EditorInfo.IME_ACTION_GO) return false;
                go.run(); return true;
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> go.run());
        }); dialog.setOnDismissListener(ignored -> armJumpExpiry()); pageDialog = dialog; dialog.show();
    }
    private void showBookmarks() {
        if (state == null || (documentFormat.reflowable() && reflowOffsets == null)) return;
        BookBookmarks bookmarks = new BookBookmarks(preferences, sourceKey, reflowOffsets);
        bookmarks.show(this, ui, state, anchor -> {
            if (documentFormat.reflowable()) jumpToPage(0, anchor); else jumpToPage(anchor);
            setControlsVisible(false);
        }, dialog -> pageDialog = dialog);
    }
    private static String reflowKey(String source) { return "reflow." + source.length() + ":" + source + ".offset"; }
    private void noteReflowFocus() {
        if (!documentFormat.reflowable() || reflowOffsets == null || state == null) return;
        int focus = Math.max(0, Math.min(reflowOffsets.length - 1, state.focusedPage()));
        if (focus != reflowLastFocus) { reflowAnchor = reflowOffsets[focus]; reflowLastFocus = focus; }
    }
    private void savePosition() {
        if (state != null && preferences != null) {
            if (documentFormat.reflowable() && reflowOffsets == null) return;
            noteReflowFocus();
            SharedPreferences.Editor edit = preferences.edit().putString("source", sourceKey).putInt("page", state.focusedPage());
            if (documentFormat.reflowable()) edit.putInt(reflowKey(sourceKey), reflowAnchor);
            edit.apply();
            if (library != null && !"demo".equals(sourceKey)) library.saveProgress(sourceKey, state.focusedPage(), state.pageCount);
        }
    }
    @Override protected void onResume() {
        super.onResume();
        if (feedback != null) feedback.resume();
        if (book != null) {
            book.onReaderResume();
            waitForReadyFrame();
        }
    }
    @Override protected void onPause() { if (feedback != null) feedback.pause(); clearJumpHistory(); hidePagePreview(); closeMagnifier(); cancelPageScrub(); if (book != null) book.onReaderPause(); savePosition(); super.onPause(); }
    @Override protected void onSaveInstanceState(Bundle bundle) {
        savePosition();
        if (requestedSource != null) bundle.putString("readerDocument", requestedSource);
        if (pendingExport != null) {
            long[] ids = new long[pendingExport.size()];
            for (int i = 0; i < ids.length; i++) ids[i] = pendingExport.get(i).id;
            bundle.putLongArray("noteExportIds", ids); bundle.putString("noteExportSource", pendingExportSource);
            bundle.putString("noteExportTitle", pendingExportTitle);
        }
        super.onSaveInstanceState(bundle);
    }
    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        if (book == null) return; // The launcher may be finishing after opening the library.
        cancelPageScrub(); book.interrupt(); applyImmersiveMode(); book.requestApplyInsets(); book.post(this::renderCurrent);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        int mode = preferences == null ? 0 : preferences.getInt("volumeKeyMode", 1);
        if (mode != 0 && state != null && !controlsVisible &&
                (key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_UP)) {
            boolean forward = (key == KeyEvent.KEYCODE_VOLUME_DOWN) == (mode == 1);
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) book.turn(forward ? 1 : -1);
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    @Override protected void onDestroy() {
        if (feedback != null) feedback.close();
        clearJumpHistory(); hidePagePreview();
        closeMagnifier();
        if (cropDialog != null && cropDialog.isOpen()) cropDialog.dismiss();
        if (scanAspectDialog != null && scanAspectDialog.isOpen()) scanAspectDialog.dismiss();
        if (sectionsDialog != null && sectionsDialog.isOpen()) sectionsDialog.dismiss();
        if (filterDialog != null && filterDialog.isOpen()) filterDialog.dismiss();
        if (pageDialog != null && pageDialog.isShowing()) pageDialog.dismiss();
        if (annotationStore != null) annotationStore.close();
        generation.incrementAndGet(); if (book != null) book.release();
        worker.execute(() -> {
            if (session != null) { session.close(); session = null; }
            if (reflowSession != null) { reflowSession.close(); reflowSession = null; }
        }); worker.shutdown(); previewWorker.shutdown();
        super.onDestroy();
    }
}
