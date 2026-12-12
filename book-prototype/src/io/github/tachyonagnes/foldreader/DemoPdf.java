// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Original demonstration content, generated into an actual eight-page PDF. */
public final class DemoPdf {
    private DemoPdf() { }
    public static void create(File file) throws IOException {
        String[] titles = {"纸页之间", "打开一本书", "纸的正面", "纸的背面", "下一幅画面", "把书翻回来", "自己的 PDF", "最后一页"};
        String[] captions = {"双页仿真翻书 · 原创示例", "左页和右页，共享一道中缝。", "从右侧向左拖动这一页。", "翻过第 3 页，这一面落在左边。", "右侧露出第 5 页，页序自然向前。", "从左向右拖动，回到上一组页面。", "从书库的「添加」打开自己的 PDF。", "末页之后停止，不重复也不跳页。"};
        PdfDocument document = new PdfDocument();
        Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        try {
            for (int i = 0; i < titles.length; i++) {
                PdfDocument.Page page = document.startPage(new PdfDocument.PageInfo.Builder(420, 594, i + 1).create());
                // White inner pages make the crop preview useful; keep the tinted cover as a fallback example.
                Canvas canvas = page.getCanvas(); canvas.drawColor(i == 0 ? Color.rgb(252, 250, 245) : Color.WHITE);
                ink.setColor(Color.rgb(48, 77, 63)); ink.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                ink.setTextSize(13); canvas.drawText("双页阅读  /  阅读实验", 32, 48, ink);
                ink.setTextSize(34); ink.setTypeface(Typeface.create("serif", Typeface.NORMAL));
                canvas.drawText(titles[i], 32, 120, ink);
                ink.setTextSize(16); ink.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                canvas.drawText(captions[i], 32, 159, ink);
                ink.setColor(Color.rgb(219, 227, 211)); canvas.drawRect(32, 208, 388, 422, ink);
                ink.setColor(Color.rgb(50, 81, 65)); ink.setTextSize(120);
                canvas.drawText(String.format(java.util.Locale.ROOT, "%02d", i + 1), 126, 365, ink);
                ink.setTextSize(13); ink.setColor(Color.rgb(70, 73, 66));
                canvas.drawText("每一面都是独立 PDF 页面，保留真实排版。", 32, 466, ink);
                canvas.drawText("左右滑动翻页，轻点中央打开阅读工具。", 32, 490, ink);
                ink.setColor(Color.rgb(145, 151, 137)); ink.setStrokeWidth(.7f);
                canvas.drawLine(32, 540, 388, 540, ink);
                ink.setTextSize(12); canvas.drawText("原创示例 · 用于验证翻页与页码", 32, 564, ink);
                canvas.drawText(Integer.toString(i + 1), 374, 564, ink);
                document.finishPage(page);
            }
            try (FileOutputStream stream = new FileOutputStream(file)) { document.writeTo(stream); }
        } finally { document.close(); }
    }
}
