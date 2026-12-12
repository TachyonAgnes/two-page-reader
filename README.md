# 双页阅读 | Two-Page Reader

<img src="book-prototype/demo/icon.png" width="84" alt="双页阅读 / Two-Page Reader">

适合手机外屏和展开屏的本地 Android 阅读器。PDF 可以像纸书一样双页翻阅，也可以切到单页。支持 TXT、Markdown 和 EPUB 文字试读。

A local Android reader for phone and unfolded screens. Read PDFs as a two-page spread or one page at a time. Also opens TXT, Markdown and EPUB text previews.

[下载测试版 APK / Download APK](https://github.com/TachyonAgnes/find-n5-reader/releases/download/v0.1.78-prototype/fold-reader-v0.1.78-prototype.apk) · [版本说明 / Release notes](https://github.com/TachyonAgnes/find-n5-reader/releases/tag/v0.1.78-prototype) · [详细使用指南 / Detailed guide](book-prototype/README.md)

仓库目前为私有，下载时请登录有权限的 GitHub 账号。界面默认使用中文。书库右上角点 **English** 切到英文，点 **中文** 切回来。阅读中也可在 **全局设置 → 阅读 → 语言 / Language** 切换。

Sign in with a GitHub account that can access the private repository. The app starts in Chinese. Tap **English** in the library to switch, or **中文** to switch back. The same setting is available under **Global settings → Reading → 语言 / Language**.

## 功能与演示 | Features and demos

书库里的「添加」可以打开翻书示例或导入本地书籍。开始读书后，轻点屏幕中央打开阅读工具，右上角是放大镜。以下为 Android 15 模拟器实录，点击 GIF 可查看操作。

Use **Add** in the library to open the sample book or import a local file. Tap the center of a page for reading tools. The magnifier is at the top right. Each GIF shows an interaction recorded on an Android 15 emulator.

| 功能 | Feature | 演示 / Demo |
| --- | --- | --- |
| 中英文切换 | Switch the UI between Chinese and English | [阅读设置 / Reader](book-prototype/demo/language.gif) · [书库 / Library](book-prototype/demo/shelf-language.gif) |
| 添加和打开文件、格式筛选与收藏 | Import and open files, filter by format and mark favorites | [书库 / Library](book-prototype/demo/library.gif) · [直接打开 / Open after import](book-prototype/demo/import-open.gif) |
| 选择并导入整个文件夹 | Import a folder through the system picker | [GIF](book-prototype/demo/folder-import.gif) |
| 书名搜索、排序、阅读状态与移除 | Search titles, sort, set reading status and remove a book | [GIF](book-prototype/demo/library-actions.gif) |
| 最近阅读、换书和恢复进度 | Recent books, switching books and resuming a reading position | [续读 / Resume](book-prototype/demo/text-and-progress.gif) · [换书 / Switch books](book-prototype/demo/switch-book.gif) · [折叠续读 / Fold and resume](book-prototype/demo/fold-resume.gif) |
| 单页和双页的纸张翻动 | Paper-like page turns in both layouts | [双页 / Spread](book-prototype/demo/turn.gif) · [单页 / Single](book-prototype/demo/single-turn.gif) |
| 单双页切换和首页位置 | Switch page layouts and choose the first-page side | [GIF](book-prototype/demo/layout.gif) |
| 跟随系统或锁定横竖屏 | Follow system orientation or lock it | [GIF](book-prototype/demo/orientation.gif) |
| 拖动进度条、看预览并返回原页 | Scrub with page previews and return to the starting page | [GIF](book-prototype/demo/scrub-return.gif) |
| 按页码或百分比跳转 | Jump to a page number or percentage | [页码 / Page](book-prototype/demo/exact-jump.gif) · [百分比 / Percent](book-prototype/demo/jump.gif) |
| 保存书签并回到原文 | Save and return to a bookmark | [PDF](book-prototype/demo/bookmarks.gif) · [文字书折叠续读 / Text across fold](book-prototype/demo/reflow-bookmark.gif) |
| 音量键翻页和阅读亮度 | Use volume keys to turn pages and set reading brightness | [GIF](book-prototype/demo/comfort.gif) |
| 翻页灵敏度、音效和震动频率 | Adjust turn sensitivity, sound and haptic frequency | [GIF](book-prototype/demo/reading-settings.gif) |
| 拖动和调整悬浮放大镜 | Move and resize the floating magnifier | [GIF](book-prototype/demo/floating-lens.gif) |
| 双指调整放大倍率 | Pinch to change the lens magnification | [GIF](book-prototype/demo/pinch-zoom.gif) |
| 固定放大区的停靠、尺寸和跨页取景 | Dock, resize and drag the magnifier target across the spread | [GIF](book-prototype/demo/fixed-lens.gif) |
| 长条屏横屏使用左侧放大区 | Dock the magnifier on the left of a wide landscape screen | [GIF](book-prototype/demo/side-dock.gif) |
| 用圆形手柄移动取景、切换左右页和翻页 | Move the magnifier target, switch sides and turn pages with the controller | [GIF](book-prototype/demo/controller.gif) |
| 为四种屏幕状态选择手柄模式，调整死区、速度、大小和位置 | Choose controls by screen state and tune controller movement, size and placement | [模式 / Modes](book-prototype/demo/controller-settings.gif) · [调节 / Tuning](book-prototype/demo/grip-tuning.gif) |
| 原页、自动裁边、手动裁边与奇偶页镜像 | Original page, automatic crop, manual crop and mirrored margins | [手动裁边 / Manual](book-prototype/demo/crop.gif) · [裁边与纸色 / Crop and paper](book-prototype/demo/tinted-crop.gif) |
| 自动计算或手动指定书页宽高比 | Fit to the screen or enter a custom page ratio | [GIF](book-prototype/demo/page-ratio.gif) |
| 修正扫描内容的横向比例 | Correct scan proportions | [GIF](book-prototype/demo/scan-ratio.gif) |
| 切分页眉页脚，分别调整留白 | Separate PDF headers and footers and tune the margins | [GIF](book-prototype/demo/header-footer.gif) |
| 预览并调整彩色或灰度滤镜 | Preview and tune color or grayscale filters | [GIF](book-prototype/demo/scan-filter.gif) |
| 保存全局彩色与灰度滤镜预设 | Set global color and grayscale filter presets | [GIF](book-prototype/demo/filter-presets.gif) |
| 框选、划线、写批注并查找摘录 | Select text, highlight, add notes and search excerpts | [保存摘录 / Save an excerpt](book-prototype/demo/annotations.gif) · [双栏取景框 / Two-column frame](book-prototype/demo/column-scope.gif) |
| 筛选、编辑、复制和导出摘录 | Filter, edit, copy and export excerpts | [GIF](book-prototype/demo/excerpts-export.gif) |
| 打开 TXT 并更改纸色 | Open TXT and change the paper color | [GIF](book-prototype/demo/text-and-progress.gif) |
| Markdown 排版、字号、行距、字体和颜色 | Read Markdown and adjust text size, spacing, font and colors | [排版 / Typography](book-prototype/demo/markdown.gif) · [颜色 / Color](book-prototype/demo/text-and-progress.gif) |
| EPUB 文字试读 | Preview EPUB text | [GIF](book-prototype/demo/epub.gif) |

PDF 的页面调整与批注保存在应用内。放大区按当前设置从文档重新渲染。PDF 选字要求 Android 15 或以上以及文字层或 OCR 层。EPUB 提供文字试读。完整的 EPUB 排版、插图和 Markdown 链接交互仍待支持。应用按窗口比例推断屏幕状态。操作与兼容性详见使用指南。 [详细使用指南](book-prototype/README.md) · [验证记录](book-prototype/VALIDATION.md)

PDF adjustments and notes are stored in the app. The magnifier renders from the document with the current page settings. PDF text selection requires Android 15 or newer and a text or OCR layer. EPUB support is a text preview. Full EPUB styling and illustrations and interactive Markdown links are still pending. Screen profiles are estimated from the window dimensions. [Detailed guide](book-prototype/README.md) · [Validation notes](book-prototype/VALIDATION.md)

## 源码与来源 | Source and credits

双页阅读是从 MJ PDF v3.1.0 源码和历史发展出的独立 Android 应用，构建脚本位于 `book-prototype`。许可证、提交历史和上游来源见仓库说明。下方保留 MJ PDF 的原始介绍。 [来源与许可](FORK.md) · [构建方法](book-prototype/README.md#构建与测试windows-powershell)

Two-Page Reader is a standalone Android app developed from the MJ PDF v3.1.0 source and history. Its build scripts are in `book-prototype`. The original MJ PDF project information follows below. [Source and license](FORK.md) · [Build instructions](book-prototype/README.md#构建与测试windows-powershell)

---

<div align="center">

<img src="assets/logo/logo.webp" width="110" alt="MJ PDF logo"/>

**MJ PDF** is a fast, simple, powerful and totally private PDF reader made by [Mudlej](https://mudlej.com).

[![License: GPLv3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Version](https://img.shields.io/badge/Version-3.1.0-2ea44f.svg)](change_log.md)
[![API](https://img.shields.io/badge/API-23%2B-brightgreen.svg)](https://developer.android.com/about/versions/marshmallow)
[![IzzyOnDroid](https://img.shields.io/endpoint?url=https://apt.izzysoft.de/fdroid/api/v1/shield/com.gitlab.mudlej.MjPdfReader)](https://apt.izzysoft.de/fdroid/index/apk/com.gitlab.mudlej.MjPdfReader)

</div>

<div align="center">

<a href="https://mudlej.com/projects/mj-pdf"><img src="assets/buttons/official_page.png" height="88" alt="The official MJ PDF page on mudlej.com"/></a>

<br/>

<a href="https://apt.izzysoft.de/fdroid/index/apk/com.gitlab.mudlej.MjPdfReader"><img src="assets/buttons/izzy.png" height="60" alt="Get it on IzzyOnDroid"/></a>
<a href="https://mudlej.com/mj-pdf.apk"><img src="assets/buttons/direct_apk.png" height="60" alt="Direct APK download"/></a>
<a href="https://gitlab.com/mudlej_android/mj_pdf_reader"><img src="assets/buttons/gitlab.png" height="60" alt="Source code on GitLab"/></a>
<a href="https://github.com/mudlej/mj_pdf/"><img src="assets/buttons/github.png" height="60" alt="GitHub mirror"/></a>

<sub>F-Droid main repo and Play Store are not available for now, see the <a href="https://mudlej.com/projects/mj-pdf#faq">FAQ</a>.</sub>

</div>

## Screenshots
| Home | Library | Highlight & Select |
|:-:|:-:|:-:|
| <img src="assets/screenshots/home_recent.webp" alt="Home" width="250"/> | <img src="assets/screenshots/home_library.webp" alt="Library" width="250"/> | <img src="assets/screenshots/selection_highlight.webp" alt="Highlight and select text" width="250"/> |
| **Dark Mode** | **Reader Menu** | **Share Quotes** |
| <img src="assets/screenshots/reader_dark.webp" alt="Dark mode" width="250"/> | <img src="assets/screenshots/reader_menu.webp" alt="Reader menu" width="250"/> | <img src="assets/screenshots/quote_share.webp" alt="Share quotes as images" width="250"/> |

More screenshots are in the [MJ PDF Gallery](http://mudlej.com/projects/mj-pdf/supplements/gallery/).

## What's new in 3.1
Version 3.1 is a correctness and stability release: a few new reading options, much safer saving and backups, and a long list of fixes.

- Single Page Mode shows one full page per screen and turns pages like a book, with taps on the screen edges flipping the page.
- Pick a page fit policy: fit pages by width, by height, or show the whole page.
- One Reading Mode setting gathers continuous, horizontal, single page, and dual page.
- Search happens without leaving the document, and results wrap around at both ends.
- Files shared by other apps ask before a copy is kept, or always keep one, your choice.
- Saving is far safer: every write is verified, failed saves keep a rescue copy, and saved files no longer grow.
- Documents are identified more reliably, so two similar files never share reading history.
- The theme toggle stays visible when the PDF theme follows the system, and lets you pick a theme on the spot.
- Dozens of fixes across search, gestures, backups, rotation, and right to left reading.

The full list is in the [changelog](change_log.md). Coming from 2.x? See what 3.0 added on the [v3.0 release page](http://mudlej.com/projects/mj-pdf/supplements/v3.0.0-release/).

## MJ PDF Features

**Library**
- Home screen with three tabs: Recent, Library, and Folders.
- Continue reading right where you left off, with a detailed reading history.
- Reading statuses: to-read, reading, on-hold, completed, abandoned.
- Cover grid or list view, with adjustable grid size and sorting.
- The Folders tab is a real file manager with breadcrumbs and SD-card support.
- Search every PDF on your device.
- Reading progress and statuses survive file moves and renames.

**Reader**
- Fast, simple, and very lightweight.
- Dark mode for the app and for the PDF itself.
- True full screen with configurable buttons, reading progress, time, and page info.
- Rotate, brightness bar, auto-scroll with adjustable speed, zoom lock, screenshots.
- Dual page mode that pairs pages like an open book.
- Single Page Mode and a page fit policy: by width, by height, or whole page.
- Hide PDF margins to make the page fill your screen.
- Right-to-left reading with automatic detection.
- Open password-protected PDFs and online PDFs through links.
- Share and print PDFs. Open multiple instances at the same time.
- Mouse wheel and mouse button support, volume-key page turning.

**Highlights, signatures, and forms**
- Highlight text and save the highlights into the PDF file.
- Attach notes to highlights, browse them in My Notes and My Highlights pages.
- Edit highlights that already exist in the document.
- Draw a handwritten signature once, reuse it anywhere, saved as sharp vector strokes.
- Fill PDF forms.
- Select text inline with copy, share, web-search, translate, and dictionary actions.
- Share quotes as images, with the book's name and a choice of themes.

**Search and navigation**
- Very fast and powerful search with live streaming results.
- Next and previous result navigation from inside the reader.
- A page for the full Table of Contents, with search.
- A page for all the links embedded in the PDF.
- User bookmarks with custom names and chapter context.
- Browser-like back and forward navigation history.

**Text Mode**
- Read any PDF like an e-book.
- Text reflow, multiple fonts, themes, and adjustable line length.

**Privacy**
- Open source with total privacy.
- No data collection, no ads, no tracking.
- Incognito mode that saves nothing about what you read.
- Shared files can be kept as private copies so they reopen reliably: always, or ask each time.

## Permissions and privacy
This app does not collect any data.
The following permissions are required to provide specific features in the app:
* *Internet*: For opening PDFs through links
* *Storage / all-files access*: For scanning, opening, and managing the PDFs on your device

Exodus privacy reports a tracker in MJ PDF. That is ACRA, the crash reporter, and it does **NOT** send anything unless you explicitly press SEND on the dialog that appears after a crash. Its configuration is [in the code](app/src/main/java/com/gitlab/mudlej/MjPdfReader/App.kt), and there is more detail in the [FAQ](https://mudlej.com/projects/mj-pdf#faq).

## How to build
```sh
git clone https://gitlab.com/mudlej_android/mj_pdf_reader.git
cd mj_pdf_reader
./gradlew assembleDebug
```

That is enough for the app itself, since prebuilt native libraries are included.

- To set up a build environment from a fresh Linux install, see [SETUP.md](SETUP.md).
- To rebuild the native libraries (PDFium, FreeType, libpng, and the JNI bridge), use the scripts in [build_dependencies](build_dependencies/). Since 3.0.0, PDFium is built from source and optimized for speed instead of size, which fixed a years-old rendering slowdown.
- After editing `mainJNILib.cpp`, go to `PdfiumAndroid/src/main/jni` and run `ndk-build`. Every future build will use the generated libs.

The repository is three modules:

| Module | Role |
|---|---|
| `app` | The MJ PDF application |
| `AndroidPdfViewer` | MJ PDF's viewer library: rendering, gestures, text selection, highlights |
| `PdfiumAndroid` | MJ PDF's bindings to the PDFium engine |

## Contributing
- **Bugs and requests**: open an issue on [GitLab](https://gitlab.com/mudlej_android/mj_pdf_reader/-/issues). If you do not have a GitLab account, use the [GitHub mirror](https://github.com/mudlej/mj_pdf/).
- **Translations**: MJ PDF is available in 15 languages: Arabic, Chinese, Dutch, English, French, German, Hindi, Italian, Persian, Polish, Portuguese (Brazil), Russian, Spanish, Ukrainian and Turkish. To add or improve one, edit `app/src/main/res/values-<lang>/strings.xml` and open a merge request.

## Authors and acknowledgment
- MJ PDF is made by [Mudlej](https://mudlej.com). The full story is on the [official page](https://mudlej.com/projects/mj-pdf).
- MJ PDF v1 and v2 were based on PDF Viewer Plus by Gokul Swaminathan ([@JavaCafe01](https://github.com/JavaCafe01)), who discontinued his app and recommended MJ PDF as its replacement. The app in v3.0.0 since been entirely rewritten.
- [@barteksc](https://github.com/barteksc) wrote the original viewer and PDFium binding libraries that MJ PDF's PDF stack grew from.
- Credits to [@Derekelkins](https://github.com/Derekelkins) for adding the ability to remember the last opened page to the original app.
- Big thanks to [Bnyro](https://gitlab.com/Bnyro) (LibreTube's dev) for helping me with the colors and the migration to M3. (MJ PDF v2.1)
- Community translators brought the app to 15 languages.

## License
MJ PDF uses the GPLv3 license. The original app (PDF Viewer Plus) was under the MIT license.
