# 双页阅读 / Two Page Reader

<img align="right" src="book-prototype/demo/icon.png" width="76" alt="双页阅读">

双页阅读是一款为折叠屏设计的 Android 离线阅读器。展开手机，两页 PDF 并排摊开。**你读到哪几行，就把哪几行放大。**

An offline Android reader for foldables. Keep both pages in view and read the small print with one thumb.

[下载 APK / Download APK](https://github.com/TachyonAgnes/two-page-reader/releases/download/v0.1.80-prototype/fold-reader-v0.1.80-prototype.apk) · [使用指南 / Guide](book-prototype/README.md) · [版本说明 / Release notes](https://github.com/TachyonAgnes/two-page-reader/releases/tag/v0.1.80-prototype)

永久免费、开源。书和笔记都留在手机上。<br>
Free forever and open source. Your books and notes stay on your device.

## 读完左页，向右一拨 / One thumb, both pages

**按住右下角的圆形手柄，往下轻推。** 取景框从左页顶端一路往下走，框里的字放大显示在上方。想多看一会儿，松手就停。

读到左页最后一行，**向右拨一下再松手**，正好接上右页第一行。读完右页，再向右拨一次，就翻到下一组。

Gently push down on the round control at the bottom right. Release to pause. At the end of the left page, **nudge right and release** to start at the top of the right page. Nudge right again to turn the page.

<p align="center">
  <img src="book-prototype/demo/reading-path.gif" width="544" alt="按住右下角的手柄往下推，读完左页后向右拨，从右页第一行继续。Hold down to read the left page, then nudge right to start the right page.">
</p>

打开双页 PDF，长按右上角的放大镜，选「顶部固定」或「底部固定」，就能这样读。如果取景框能往任意方向移动，轻点屏幕中央，打开「双页放大操控」。

To try it, open a PDF spread, hold the magnifier at the top right and dock it above or below the book. If the frame moves freely, tap the center and turn on **Spread magnifier control**.

## 合上手机，接着读右页 / Keep your place when you fold

读到右页的《河对岸的灯》，把手机合起来。外屏上还是第 3 页。双页摊开时，阅读器会记住放大镜正在看的那一页。

Pages 2 and 3 are open together. Move the magnifier to page 3 and fold the phone. The cover screen opens on page 3, right where the next part of the story begins.

<p align="center">
  <img src="book-prototype/demo/fold-right-page.gif" width="510" alt="放大右边的第 3 页，合回单页后继续看第 3 页。The cover screen keeps page 3 in view.">
</p>

## 双栏 PDF，只摘想要的那一栏 / Highlight one column at a time

把取景框对准左栏，点笔形按钮，**从框内开始划**。这一笔划过了栏线，摘录里只留下左栏的两行字。读完还能把摘录和批注一起导出成 Markdown。

Frame the left column, tap the pen and **start the stroke inside the frame**. Even when the drag crosses into the next column, only the text inside the frame is saved. Add a note now and export the passages and notes together as Markdown later.

<p align="center">
  <img src="book-prototype/demo/one-column.gif" width="504" alt="从左栏框内起笔，划过栏线，只保存框内的原文。A stroke that crosses the gutter saves only the framed column.">
</p>

PDF 选字需要 Android 15 或更新版本，以及文字层或 OCR 识别结果。<br>
PDF selection requires Android 15 or later and a text or OCR layer.

## 功能与演示 | Features and demos

扫描书白边太宽，可以裁一裁。字被拉扁了，可以单独调回原来的比例。放大时，阅读器会带着这些设置和滤镜，从原文档把这几行字重新画一遍。

也可以读 TXT、Markdown 和 EPUB 正文。书库右上角可以切换中文和 English。

Crop wide margins or correct stretched lettering. The magnifier renders each passage from the document with your page adjustments and filters applied. You can also read TXT, Markdown and the text of EPUB books. Use the switch at the top right of the library to change languages.

[手柄 / Controller](book-prototype/demo/control.md) · [放大镜 / Magnifier](book-prototype/demo/magnifier.md) · [翻页与书签 / Navigation](book-prototype/demo/pages.md) · [PDF](book-prototype/demo/pdf.md) · [划线和摘录 / Notes](book-prototype/demo/notes.md) · [文字排版 / Typography](book-prototype/demo/text.md) · [书库 / Library](book-prototype/demo/library.md) · [阅读手感 / Preferences](book-prototype/demo/comfort.md)

<sub>录屏来自 Android 15 模拟器，折叠演示通过切换窗口尺寸录制。Recorded on an Android 15 emulator. The fold is simulated by resizing the reading window. [验证记录 / Test notes](book-prototype/VALIDATION.md)</sub>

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
