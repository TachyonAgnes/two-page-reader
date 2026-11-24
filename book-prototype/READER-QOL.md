# 折叠屏阅读中的十个日常细节

v0.1.66 中，轻点书页中央 →「书签」→「回到第 N 页」可返回保存的位置。点放大镜横条或阅读面板上的「摘录」，可按原文和批注搜索。四套手柄操控方式在「全局设置 → 控制手柄」中选择。[书签](evidence/v0.1.66-bookmarks.png) · [摘录](evidence/v0.1.66-excerpts.png) · [手柄矩阵](evidence/v0.1.66-grip-matrix.png)

对照 v0.1.63 的原型实现，选取翻书、查资料和整理摘录时会反复遇到的操作。参考资料来自阅读器官方功能说明和用户手册。下表描述的是操作路径和交互差异，未对不同应用计时或测量耗电。

| 场景 | 成熟阅读器的做法 | 折页 v0.1.63 的缺口 | v0.1.64 的改动 |
| --- | --- | --- | --- |
| 1. 收藏一张没有文字层的图表 | ReadEra 可以收藏页面并集中查看。[官方说明](https://readera.org/) | 只能记住上次进度，或通过选字创建划线。 | 点页码 → 本书书签。可分别标记跨页左、右两面，之后直接跳回或移除。PDF 按物理页保存，文字书按原文偏移保存。 |
| 2. 按大约位置跳读 | KOReader 的页码输入接受页数和百分比。[Skim Widget](https://koreader.rocks/user_guide/) | 可以拖预览或输入页码，想看约三分之二处仍要估算。 | 页码窗口可切为百分比。0% 对应首页，100% 对应末页，中间值取最近一页，跳转仍可返回原位。 |
| 3. 找出记得的半句话 | KOReader 支持搜索摘录和笔记。[官方手册](https://koreader.rocks/koreader-user-guide.pdf) | 本书的划线只能依次浏览。 | “本书笔记”同时匹配摘录和批注，随输入收窄结果。 |
| 4. 只回顾自己写过的想法 | KOReader 的标记列表可按类型筛选。[Bookmarks, highlights and notes](https://koreader.rocks/user_guide/) | 仅划线的段落与有批注的段落混在同一列表。 | “只看有批注的划线”可与关键词叠加。导出按钮显示当前结果中已选的数量。 |
| 5. 复制一段原文 | ReadEra 提供复制原文操作。[摘录说明](https://readera.org/) | 取出单段文字要导出文件或重新选字。 | 在笔记的更多菜单点“复制原文”，剪贴板只含摘录文字。 |
| 6. 把有出处的摘录发给别人 | Moon+ Reader 支持分享摘录和批注。[官方功能说明](https://www.moondownload.com/) | 发送单条摘录需要从导出文件另行整理。 | 系统分享面板一次带上原文、书名、当前排版页码及已有批注，由读者选接收方。 |
| 7. 在参考书与正文间来回切换 | KOReader 可从阅读中打开历史文档。ReadEra 也支持多文档切换。[KOReader 手册](https://koreader.rocks/user_guide/) · [ReadEra 多文档阅读](https://readera.org/) | 需要返回书库再找另一本。 | 点阅读面板内的书名，在最近读过的书中切换。先保存当前进度，再恢复所选书的位置。 |
| 8. 在混合书库里专找 EPUB | Librera 可按文件扩展名找书。[书库指南](https://librera.mobi/faq/main-app/) | 书名搜索和阅读状态筛选都已具备，格式只能逐行查看。 | 书库标签里可筛 PDF、EPUB、MD、TXT，同时保留书名和状态条件。按导入时识别的格式过滤。 |
| 9. 给侧键选顺手的行为 | Librera 和 Moon+ Reader 均支持实体键翻页。[Librera 阅读模式](https://librera.mobi/faq/reading-mode-vertical-book-musician/) · [Moon+ Reader](https://www.moondownload.com/) | 音量减固定前进，使用者无法改向或用它调音量。 | 全局阅读设置可选减键下一页、加键下一页或系统音量。保留老用户熟悉的默认方向。 |
| 10. 单独调暗阅读窗口 | Librera 可以跟随系统或手动调节亮度。[亮度说明](https://librera.mobi/faq/brightness-control-and-blue-light-filter/) | 阅读中需要改系统亮度，或逐本改滤镜。 | 全局阅读设置默认跟随系统，也可手动选择 1%–100%。亮度仅作用于阅读窗口，彩色和灰度预设仍各自独立。 |

阅读亮度和音量键用途在「全局设置 → 阅读」。在书库的「最近」或「书库」标签均可按文档格式筛选。
