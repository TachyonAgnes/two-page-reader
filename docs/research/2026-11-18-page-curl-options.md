# 纸张翻页方案调研（2026-11-18）

建议优先验证 **eschao/android-PageFlip 的 Java / OpenGL ES 2.0 实现**，以 harism/android-pagecurl 作为低网格数量的对照。推荐来自源码与接入条件分析，尚无 Find N5 帧率、功耗或实际视觉对比结论。本次仅调研，未替换应用渲染器。

## 当前效果的问题

检查版本：`adfce8176292c3908878ecd84c983554d61a4af2`。

- `book-prototype/src/io/github/tachyonagnes/foldreader/BookView.java:136`：将翻动页在屏幕上的轮廓整体偏移并填充半透明黑色，形成硬边投影；没有按纸面高度投射到下层纸面，也没有随距离变化的柔化。
- 同文件第 142 行给整页均匀叠暗色；第 146 行书脊渐变基本固定。这会弱化局部卷曲的明暗层次。
- `TurnGeometry.java:9` 使用整页进度控制旋转和弯曲；不使用手指纵向位置决定卷曲轴。第 30 行以 50% 进度整体切换正背面，无法表现卷曲纸面不同部分同时露出正背面的情况。
- 翻到约 90 度时，当前轮廓趋近一条线，用同一屏幕轮廓模拟投影也趋近消失。这是几何关系上的问题，单调阴影透明度难以解决。

这些是静态源码结论与几何推断；没有将推断当作新的设备截图或性能测量。Canvas 本身可以硬件加速，不能仅凭“换 OpenGL”就保证更快。

## 候选对比

| 项目 | 源码核对结果 | 对本项目的判断 |
| --- | --- | --- |
| [eschao/android-PageFlip](https://github.com/eschao/android-PageFlip) · Apache-2.0 | ES 2.0；半圆柱卷曲；双页示例分别设置当前页、背面、下层页纹理；卷边和底部阴影分开绘制；可调整网格与阴影宽度 | 首选接入候选。现有 PDF 位图可供给纹理；需修改方向/双页判定，接入现有页序和两侧便捷手势 |
| [harism/android-pagecurl](https://github.com/harism/android-pagecurl) · Apache-2.0 | ES 1.0；动态细分卷曲区域；双面纹理；投影与自身阴影；示例按需绘制 | 适合作为低复杂度几何对照。README 的约 60 顶点是其示例配置，不能作为所有画质下的承诺；阴影仍为近似，作者也列出改进项 |
| [oleksandrbalan/pagecurl](https://github.com/oleksandrbalan/pagecurl) · Apache-2.0 | Compose；裁切、镜像并旋转当前内容作为背面，支持可配置模糊阴影 | 默认不满足下一张 PDF 页作为真实背面；双页页序还需重做。当前 Java Views 原型引入 Compose 也会增加接入成本 |
| [DimiVlachos/compose-lab 的 pageturn](https://github.com/DimiVlachos/compose-lab#page-turn-book-corepresentationcomponentspageturn) · MIT | 透视条带/楔形纸面、局部正背面判断、抓取位置和纸面明暗；接收书页图像 | 值得参考卷曲与纸面受光。它是演示组件集合，默认方形单页与书堆装饰不符合当前任意页比全屏要求；源码还遍历书堆，长 PDF 必须限制绘制页数 |
| [Nodlik/StPageFlip](https://github.com/Nodlik/StPageFlip) · MIT | 浏览器 Canvas / HTML，移动端和软硬页选项；有[在线演示](https://nodlik.github.io/StPageFlip/) | 适合作为可操作的效果参考。原生 PDF 工程若直接采用，需要 WebView 集成和额外手势/纹理传递评估 |
| [gl-transitions / InvertedPageCurl](https://github.com/gl-transitions/gl-transitions/blob/master/transitions/InvertedPageCurl.glsl) · 文件标注 BSD-3-Clause | 单片元着色器实现图片卷页转场；默认背面采样原图后转灰 | 可参考卷曲着色，但不是现成的双页交互引擎；需增加独立背面纹理、手势和书脊约束。全屏逐像素运算也不能直接推断比网格更快 |

补充筛选：eschao 的 [JNI 版本](https://github.com/eschao/android-PageFlip-JNI) 同样声明 Apache-2.0，但 README 未提供 Java/JNI 的可复现对照基准。不因 C++ 字样优先选择它；当前原型不依赖 NDK。也查看了 [pagecurl-cmp](https://github.com/Zeyad-37/pagecurl-cmp) 的项目说明，其 iOS 60 fps 声明不能作为 Find N5 的性能证据，未将其作为已验证的 Android 优选。

## 维护状态快照

以下为 GitHub API 查询到的默认分支最新提交日期，而非“仍被积极维护”的推断；证据缓存于忽略目录 `book-prototype/evidence/page-curl-research/repositories.json`。

| 仓库 | 日期（UTC） | 检查提交 |
| --- | --- | --- |
| eschao/android-PageFlip | 2024-04-11 | `6c361e0932c80c360fdf5f7de06963031e8c26d2` |
| eschao/android-PageFlip-JNI | 2017-09-13 | `52451dc52d45ff54fbd29b469ad1dbc310506385` |
| harism/android-pagecurl | 2012-06-06 | `7a2c8f152bb4f1b0de3b1aa72b3cb79e1fe8e3bd` |
| oleksandrbalan/pagecurl | 2024-02-09 | `a390c64508abfc45379070a40591ba3ed0cc686e` |
| Nodlik/StPageFlip | 2021-04-18 | `ab30ecc1d9f6d98de1a99b8e296469382f41c120` |

eschao 的 2024 提交修复横屏空白相关示例代码，不能据此称其为持续更新的现代 Android 库。接入应固定已审查源码与许可证，不直接照抄旧 Gradle / JitPack 配置。

## 为什么先验证 eschao

1. [DoublePagesRender](https://github.com/eschao/android-PageFlip/blob/6c361e0932c80c360fdf5f7de06963031e8c26d2/Sample/src/main/java/com/eschao/android/widget/sample/pageflip/DoublePagesRender.java) 明确使用 `setBackTexture` 和 `setSecondTexture`。可表达 2–3 翻到 4–5：3 是正面、4 是背面、5 是被露出的页。
2. [PageFlip.drawFlipFrame](https://github.com/eschao/android-PageFlip/blob/6c361e0932c80c360fdf5f7de06963031e8c26d2/PageFlip/src/main/java/com/eschao/android/widget/pageflip/PageFlip.java) 分别绘制卷曲正背面与两类阴影；阴影宽度与卷曲半径有关，比当前整张屏幕轮廓偏移有更多可调的局部关系。仍属于解析近似，不是物理光照模拟。
3. [PageFlipView](https://github.com/eschao/android-PageFlip/blob/6c361e0932c80c360fdf5f7de06963031e8c26d2/Sample/src/main/java/com/eschao/android/widget/sample/pageflip/PageFlipView.java) 使用 `RENDERMODE_WHEN_DIRTY`。这有利于静止阅读时让 CPU/GPU 空闲；[Android 文档](https://developer.android.com/reference/android/opengl/GLSurfaceView#setRenderMode(int)) 也说明了该模式的意义。它不是动画阶段高帧率的证明。

必要适配：`createPages()` 当前用 `surfaceW > surfaceH` 决定双页；必须改由应用的自动/单页/双页设置控制，竖屏也能双页。手势要复用我们已有的方向选择，映射到正确的物理书页。PDF 裁边、比例、页码、封面与方向配置继续由现有逻辑负责，渲染器只负责画纸张。

## 下一步验证建议

先在原生 APK 中提供当前效果与候选效果的对照，使用同一组带页码的 PDF 页面。不要在未比较前删除旧效果。

- 视觉：不同高度起手、左/右页、前/后翻、取消与落页；同一时间可见的正背面必须来自正确 PDF 页。阴影分为中缝接触阴影、卷曲自身阴影、下层页投影，检查它们随高度/曲率变化且不造成整页灰蒙。
- 渲染开销：位图在后台预取；纹理在 GL 线程准备和回收；拖动过程中只更新几何和绘制参数，避免重新渲染 PDF、重复上传纹理或分配大对象；静止时停绘。上下文重建、转屏和折叠后的纹理恢复必须验收。
- 真机测量：同分辨率、相同纹理、相同操作与刷新率，分别记录温缓存拖动、冷页首次翻动、快速连续翻页的帧时分布、掉帧、内存和温升。用系统 tracing/Perfetto 配合 GL 绘制标记核对，不能只以普通 View 的绘制数据代替 GL Surface 的结果。
- 帧预算按实际目标刷新率判断：60 Hz 约 16.7 ms，120 Hz 约 8.3 ms；这是预算，不是本次实测成绩。[Android 渲染性能文档](https://developer.android.com/topic/performance/issues/render) 说明了刷新率与帧预算及纹理上传开销。
- 内存需同时核算 CPU 位图与 GPU 纹理：例如六张 1200×1800 RGBA 位图本身约 49.4 MiB，另存同尺寸纹理还会增加预算，不能预渲染整本长 PDF。

本次未运行上游演示、未观看其视频，也未取得新原生截图；结论基于官方说明、许可证元数据与实际源码检查。可以优先接入验证，不能提前承诺“更真实且稳定 120 fps”。
