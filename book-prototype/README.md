# 折页：Find N5 翻书原型

原生 Android 交互验证版，应用 ID `io.github.tachyonagnes.foldreader.prototype`。它与 MJ PDF 可以同时安装。

这是 **纸张翻动原型**，还不是集成完成的 MJ PDF 修改版。打开的 PDF 在手机本地渲染，应用不申请联网权限，不修改原文件。PDF 内容按原版面等比例显示，纸张背面来自下一 PDF 页，不镜像伪造。

## 试读

1. 安装 `build/fold-reader-prototype.apk`，打开“折页 · 翻书原型”。
2. 展开 Find N5，自动模式按窗口可用宽度切换；也可以选择“双页翻书”。
3. 示例默认从左 2、右 3 开始。拖动右页向左，观察第 3 页正面、第 4 页背面和露出的第 5 页。
4. 松手会完成翻页或回弹；从左向右拖动翻回去。左右按钮、边缘轻点或音量键也能翻页。
5. 点击“打开 PDF”选择本地文件；点击页码跳页。“封面单独”切换两种配页规则。

示例 PDF 为原创生成的 8 页文档。它只是验收页序与动作的材料，不是预先绘制的假阅读界面。原型在缓存目录保存当前外部 PDF 的本地副本；应用清理缓存会移除该副本，原文件不受影响。

## 目前范围

- 纸张弯曲、透视、正反面切换、中缝阴影、拖动完成/取消和反向翻动。
- 封面单独、首两页配对、奇偶页与尾页空位、跳页。
- 单页/双页/自动窗口布局，阅读页码恢复。
- Android 系统文件选择器、阅读按钮、基础无障碍翻页动作、移除动画设置。

尚未实现：MJ PDF 书库/搜索/批注集成，双指放大与单页聚焦，密码输入，裁白边，Jetpack 折叠传感器与可调中缝。自动模式目前按 600 dp 窗口宽度判断，不声称已经完成 Find N5 真机适配。无密码文字和扫描 PDF 可供试读；无法打开的文件会提示重新选择。

纸张面积暂统一为 A 系列纵向比例，其他页面比例会留白以保持完整内容。后续正式集成需根据 PDF 页面尺寸改进排版。

## 构建与测试（Windows PowerShell）

需要 JDK 17、Android SDK Platform 35、Build Tools 35.0.0。脚本优先使用 `JAVA_HOME` 和 `ANDROID_HOME`，也支持参数指定路径。

```powershell
.\book-prototype\test.ps1 -JavaHome 'C:\path\to\jdk-17'
.\book-prototype\build.ps1 -JavaHome 'C:\path\to\jdk-17' -SdkRoot 'C:\path\to\android-sdk'
```

构建采用 aapt2、javac、d8、zipalign 和 apksigner，运行时不额外依赖第三方库。签名密钥在本机 `build/prototype-debug.jks` 生成，已被 Git 忽略；这是测试签名，不能用来更新上游 MJ PDF。

`test.ps1` 检查真实页序、正反面、边界、取消/提交、单/双页切换与弯曲几何。APK 构建脚本会验证签名。运行验证记录见 [VALIDATION.md](VALIDATION.md)。

## 许可与来源

本原型新增代码使用 GPL-3.0-or-later，与本仓库原始许可声明共同保留。整个仓库来自 MJ PDF `V3.1.0`，详见 [FORK.md](../FORK.md)。向他人分发 APK 时，应同时提供对应版本完整源码和构建说明。
