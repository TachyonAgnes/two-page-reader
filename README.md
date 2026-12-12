# 双页阅读 / Two Page Reader

<img src="book-prototype/demo/icon.png" width="84" alt="双页阅读 / Two Page Reader">

双页阅读是一款为折叠屏打造的离线 Android 阅读器。展开时，PDF 左右各显示一页，可以像纸书一样沿中缝翻页。合回外屏，从当前页继续。

裁边、校正扫描比例和调整滤镜，方便在小屏上读扫描 PDF。悬浮或固定放大区从文档直接重绘。可以划线、批注、跳回原文，并批量导出 Markdown。也支持 TXT、Markdown 和 EPUB 文字试读。

Two Page Reader is an offline Android reader for foldables. Turn PDF spreads like paper pages on the unfolded screen, then fold to resume on the cover screen.

Crop scanned pages, correct scan proportions, apply filters, and magnify from the document itself. Highlight passages, add notes, jump back to the source, and export excerpts as Markdown. Also reads TXT and Markdown and offers an EPUB text preview.

**永久免费、开源 / Free forever and open source**

[下载 APK / Download APK](https://github.com/TachyonAgnes/two-page-reader/releases/download/v0.1.80-prototype/fold-reader-v0.1.80-prototype.apk) · [版本说明 / Release notes](https://github.com/TachyonAgnes/two-page-reader/releases/tag/v0.1.80-prototype) · [使用指南 / Guide](book-prototype/README.md)

<img src="book-prototype/demo/fold-resume.gif" width="420" alt="展开双页后合回单页续读 / Resume on the same page after folding">

界面默认使用中文。书库右上角可切换 **English / 中文**，阅读中也可在 **全局设置 → 阅读 → 语言** 切换。

The app starts in Chinese. Switch **English / 中文** in the library or under **Global settings → Reading → Language**.

## 功能与演示 | Features and demos

书库里的「添加」可以打开翻书示例或导入本地书籍。也可以在 Android 文件管理器的「打开方式」中选择双页阅读。开始读书后，轻点屏幕中央打开阅读工具，右上角是放大镜。以下为 Android 15 模拟器实录，点击 GIF 可查看操作。

Use **Add** in the library to open the sample book or import a local file. You can also choose Two Page Reader from **Open with** in the Android file manager. Tap the center of the screen for reading tools. The magnifier is at the top right. Each GIF shows an interaction recorded on an Android 15 emulator.

| 功能 | Feature | 演示 / Demo |
| --- | --- | --- |
| 中英文切换 | Switch the UI between Chinese and English | [阅读设置 / Reader](book-prototype/demo/language.gif) · [书库 / Library](book-prototype/demo/shelf-language.gif) |
| 添加和打开文件、格式筛选与收藏 | Import and open files, filter by format and mark favorites | [书库 / Library](book-prototype/demo/library.gif) · [直接打开 / Open after import](book-prototype/demo/import-open.gif) |
| 通过系统「打开方式」打开书籍并续读 | Open and resume a book through Android’s Open with menu | [GIF](book-prototype/demo/external-open.gif) |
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
| 框选、划线、写批注并查找摘录 | Select text, highlight, add notes and search excerpts | [保存摘录 / Save an excerpt](book-prototype/demo/annotations.gif) · [双栏取景框 / Two-column frame](book-prototype/demo/column-scope.gif) · [定位原文 / Locate excerpt](book-prototype/demo/excerpt-return.gif) |
| 筛选、编辑、复制和导出摘录 | Filter, edit, copy and export excerpts | [GIF](book-prototype/demo/excerpts-export.gif) |
| 打开 TXT 并更改纸色 | Open TXT and change the paper color | [GIF](book-prototype/demo/text-and-progress.gif) |
| Markdown 排版、字号、行距、字体和颜色 | Read Markdown and adjust text size, spacing, font and colors | [排版 / Typography](book-prototype/demo/markdown.gif) · [颜色 / Color](book-prototype/demo/text-and-progress.gif) |
| EPUB 文字试读 | Preview EPUB text | [GIF](book-prototype/demo/epub.gif) |

PDF 的页面调整与批注保存在应用内。放大区按当前设置从文档重新渲染。PDF 选字要求 Android 15 或以上以及文字层或 OCR 层。EPUB 提供文字试读。完整的 EPUB 排版、插图和 Markdown 链接交互仍待支持。应用按窗口比例推断屏幕状态。操作与兼容性详见使用指南。 [详细使用指南](book-prototype/README.md) · [验证记录](book-prototype/VALIDATION.md)

PDF adjustments and notes are stored in the app. The magnifier renders from the document with the current page settings. PDF text selection requires Android 15 or newer and a text or OCR layer. EPUB support is a text preview. Full EPUB styling and illustrations and interactive Markdown links are still pending. Screen profiles are estimated from the window dimensions. [Detailed guide](book-prototype/README.md) · [Validation notes](book-prototype/VALIDATION.md)

## 源码与来源 / Source and credits

双页阅读的 Android 代码和构建脚本在 `book-prototype/`。仓库保留上游历史、版权声明和第三方许可。 [构建方法 / Build instructions](book-prototype/README.md#构建与测试windows-powershell) · [来源记录 / Source history](FORK.md)

The Android app and build scripts are in `book-prototype/`. The repository retains upstream history, copyright notices, and third-party licenses.

| 项目 / Project | 用途 / Use | 许可 / License |
| --- | --- | --- |
| [MJ PDF v3.1.0](https://gitlab.com/mudlej_android/mj_pdf_reader/-/tree/V3.1.0) by Mudlej | 仓库的源码和提交历史起点 / Source and history this repository grew from | [GNU GPL v3](LICENSE) |
| [android-PageFlip](https://github.com/eschao/android-PageFlip) by eschao | 改编翻页引擎与着色器，使其适配单双页和折叠屏布局 / Adapted page-turn engine and shaders for single pages, spreads, and foldable layouts | [Apache-2.0](book-prototype/third-party/pageflip/LICENSE) · [改动 / Changes](book-prototype/third-party/pageflip/UPSTREAM.md) |
| [commonmark-java 0.24.0](https://github.com/commonmark/commonmark-java/tree/commonmark-parent-0.24.0) | Markdown 解析和扩展，使用原版依赖 / Unmodified Markdown parser and extensions | [BSD-2-Clause](book-prototype/third-party/commonmark/LICENSE.txt) |

双页阅读新增的应用代码采用 GPL-3.0-or-later。MJ PDF 的完整介绍与作者致谢可在原始 README 查阅。 [MJ PDF 原始 README / Original README](https://github.com/TachyonAgnes/two-page-reader/blob/V3.1.0/README.md)

New Two Page Reader application code uses GPL-3.0-or-later. [License](LICENSE)
