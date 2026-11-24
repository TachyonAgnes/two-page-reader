# Find N5 Reader — 翻书原型

这是基于 MJ PDF `V3.1.0` 完整源码与提交历史的独立开发仓库。官方完整源码位于 GitLab，因此这里是导入仓库，不具有 GitHub 原生 fork 关系。为满足 GitHub 大文件限制，历史 ZIP 已迁入 Git LFS；原始历史备份、提交编号映射与许可见 [FORK.md](FORK.md)。

当前新增的 [Android 翻书原型](book-prototype/README.md) 支持本地 PDF、TXT、基础 Markdown 和 EPUB 文字试读，以及左右双页和围绕中缝翻动的纸张，例如 2–3 翻到 4–5。EPUB 插图、复杂样式及固定版式尚未支持。它可以独立安装，尚未接入 MJ PDF 完整阅读器。

下载 [v0.1.66 测试版 APK](https://github.com/TachyonAgnes/find-n5-reader/releases/download/v0.1.66-prototype/fold-reader-v0.1.66-prototype.apk)，或查看[版本说明](https://github.com/TachyonAgnes/find-n5-reader/releases/tag/v0.1.66-prototype)。仓库为私有仓库，下载前请登录有权限的 GitHub 账号。

回到书签时，轻点屏幕中央 →「书签」→ 在「已存书签」下点「回到第 N 页」。第一次使用可先在同一窗口保存当前页。[书签窗口](book-prototype/evidence/v0.1.66-bookmarks.png)

查找划线或批注，点阅读面板或放大镜横条上的「摘录」。绿色三横线可点按切换放大镜位置，拖动可调尺寸。「全局设置 → 控制手柄」按屏型与方向分别设置四种操控方案。[放大镜横条](book-prototype/evidence/v0.1.66-fixed-toolbar.png) · [手柄设置](book-prototype/evidence/v0.1.66-grip-matrix.png)

v0.1.64 加入逐页书签、按百分比跳转、最近阅读切换及书库格式筛选。本书笔记可以搜索、只看有批注的划线、复制和分享摘录。全局阅读设置可调整音量键方向和阅读窗口亮度。[十项体验改进与参考来源](book-prototype/READER-QOL.md)。

v0.1.63 可在全局设置中分别预设彩色和灰度增强的参数；新打开的 PDF 默认显示原图，选择增强模式时再使用对应预设。升级前已阅读且继承旧全局滤镜的书会保留原有显示效果。

v0.1.62 支持从放大区或书页框选文字、划线并添加批注；阅读工具栏的笔记入口支持按书查看、定位及批量导出 Markdown。PDF 选字限定在放大区实际显示的范围，以减少双栏文字误选。PDF 选字需要 Android 15 及文档自带的文字或 OCR 层；纯图片扫描件需先 OCR。文字书在调整字号后会重新定位划线。笔记保存在本机，原文件不会被修改。

v0.1.61 的悬浮镜片可以部分越过屏幕边缘，让中心光标对准靠边的文字。单指拖动镜片，双指捏合调整放大倍数。固定放大区从书页上的虚线框取景，拖动分区时会同步更新取景。按住虚线框可以跨过双页中缝。

“全局 → 阅读 → 声音与触感”可以分别开启翻页音效和放大镜移动震动，两个开关默认关闭。

普通长条屏或手机外屏横屏、使用双页和固定放大区时，放大区自动移到左侧，书页在右侧贴边排列。页面尺寸参考当前 PDF 的裁边后比例，取景框位于实际书页中。

阅读工具直接提供本书首页位置和 PDF 设置；详细设置均为全局设置，按阅读、控制手柄、PDF 文档和文字文档分类。裁边、页面比例和页眉页脚按书设置，扫描滤镜可分别设置全局参数预设。

长按右上角放大镜可选择悬浮、顶部固定或底部固定。固定放大区通常以 2 倍显示书页内容。双击圆形手柄，再把它拖到拇指顺手的位置。应用根据窗口形状识别单屏、展开屏和横竖方向，分别记住四种状态下的操控模式、手柄位置及手动设置的放大区高度。

按住圆形手柄轻推，保持偏移就能持续移动，回中或松手即停。双页操控下，向内拨动后松手切换左右页，在左页向左或右页向右拨动后松手可直接翻页。自由操控下可向四个方向移动，并在放大显示区双指捏合调整倍率。分隔线上的绿色手柄可调高度，长条屏横屏时可调左侧放大区的宽度。旁边的关闭键可收起放大区。

“全局设置 → 控制手柄”提供死区、移动速度和大小调节，以及调整位置的入口。左右切换根据松手时的方向和死区判断，不依赖拨动速度；拨回死区再松手可取消切换。

阅读工具栏的旋转图标可选择跟随系统、横屏或竖屏。在放大镜取景框内直接滑动可翻页，按住超过 0.1 秒后拖动可移动取景框。

悬浮放大镜的底边手柄可调高度。拖右下角的圆角握柄可调整宽高；缩小越界镜片时，中心会留在屏幕内。双指调整的倍率范围为 1–4 倍，默认 2 倍，松手后记住。三种放大镜均按窗口像素从原文档重新绘制细节，PDF 沿用本页滤镜、纸色和裁边，文字文档沿用当前排版。

双页操控下，前翻后取景框左上角对齐新左页正文开头，后翻则将右下角对齐新右页正文末尾。开启 PDF 页眉页脚分离后，自动定位使用正文边界，手指也可以把框拖到页眉或页脚查看。

固定分区会优先压缩排版生成的留白。进度条拖动时显示目标页预览，连续跳转后可一键回到最早的起点。PDF 裁边与页眉页脚设置在宽屏下提供左侧纵向预览。

当前仍为独立原型，尚未直接接入 MJ PDF 完整书库及其历史数据；新版仍需 Find N5 真机确认，详见 [验证记录](book-prototype/VALIDATION.md)。

以下保留上游 MJ PDF 的介绍，其功能和下载链接属于上游产品。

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
