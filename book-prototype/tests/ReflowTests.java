// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

public final class ReflowTests {
    private static int checks;
    private static void yes(boolean condition) { checks++; if (!condition) throw new AssertionError("check " + checks); }
    private static String decode(byte[] bytes) throws IOException { return TextSource.read(new ByteArrayInputStream(bytes), 10000, () -> true); }
    private static void entry(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name)); zip.write(content.getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
    }
    private static File epub(String extraMeta, boolean encrypted) throws IOException {
        File file = Files.createTempFile("fold-epub-test", ".epub").toFile();
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
            entry(zip, "META-INF/container.xml", "<container xmlns='urn:oasis:names:tc:opendocument:xmlns:container'><rootfiles><rootfile full-path='OPS/book.opf'/></rootfiles></container>");
            entry(zip, "OPS/book.opf", "<package xmlns='http://www.idpf.org/2007/opf'><metadata>" + extraMeta + "</metadata><manifest>" +
                    "<item id='one' href='text/caf%C3%A9.xhtml' media-type='application/xhtml+xml'/>" +
                    "<item id='two' href='../two.xhtml' media-type='application/xhtml+xml'/>" +
                    "<item id='other' href='ignored.xhtml' media-type='application/xhtml+xml'/></manifest>" +
                    "<spine><itemref idref='two'/><itemref idref='other' linear='no'/><itemref idref='one'/></spine></package>");
            entry(zip, "OPS/text/café.xhtml", "<html><body>第一章</body></html>");
            entry(zip, "two.xhtml", "<html><body>第二章</body></html>");
            if (encrypted) entry(zip, "META-INF/encryption.xml", "<encryption/>");
        }
        return file;
    }
    public static void main(String[] args) throws Exception {
        yes(DocumentFormat.identify("中文.TXT", "application/octet-stream") == DocumentFormat.TEXT);
        yes(DocumentFormat.identify("README.markdown", null) == DocumentFormat.MARKDOWN);
        yes(DocumentFormat.identify("没有扩展名", "application/epub+zip") == DocumentFormat.EPUB);
        yes(DocumentFormat.identify("没有扩展名", "application/x-markdown") == DocumentFormat.MARKDOWN);
        yes(DocumentFormat.identify("pic.png", "image/png") == DocumentFormat.UNKNOWN);
        yes(DocumentFormat.sniff(new ByteArrayInputStream("%PDF-1.7".getBytes(StandardCharsets.US_ASCII))) == DocumentFormat.PDF);
        yes(DocumentFormat.sniff(new ByteArrayInputStream("not a book".getBytes(StandardCharsets.US_ASCII))) == DocumentFormat.UNKNOWN);
        ByteArrayOutputStream zipBytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(zipBytes)) {
            byte[] decoy = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII); java.util.zip.CRC32 crc = new java.util.zip.CRC32(); crc.update(decoy);
            ZipEntry file = new ZipEntry("decoy"); file.setMethod(ZipEntry.STORED); file.setSize(decoy.length); file.setCompressedSize(decoy.length); file.setCrc(crc.getValue());
            zip.putNextEntry(file); zip.write(decoy); zip.closeEntry(); entry(zip, "META-INF/container.xml", "<container/>");
        }
        yes(DocumentFormat.sniff(new ByteArrayInputStream(zipBytes.toByteArray())) == DocumentFormat.EPUB);
        ByteArrayOutputStream largeZip = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(largeZip)) {
            zip.putNextEntry(new ZipEntry("large")); zip.write(new byte[2 * 1024 * 1024 + 1]); zip.closeEntry();
            entry(zip, "META-INF/container.xml", "<container/>");
        }
        yes(DocumentFormat.sniff(new ByteArrayInputStream(largeZip.toByteArray())) == DocumentFormat.UNKNOWN);
        TextReadingStyle styles = TextReadingStyle.defaults(18);
        yes(styles.family().equals("serif") && styles.lineSpacing() == 1.35f);
        yes(styles.withFont(1).family().equals("sans-serif") && styles.withFont(2).family().equals("monospace"));
        yes(styles.withPaper(1).paperColor(0xffffffff) == 0xfff5ebd6);
        yes(styles.withPaper(3).inkColor(0xffffffff, 0xff000000) == TextReadingStyle.LIGHT_INK);
        yes(TextReadingStyle.contrast(0xffffffff, 0xff000000) > 20.9);
        yes(TextReadingStyle.hex(TextReadingStyle.parseHex("#f5ebd6")).equals("#F5EBD6"));
        boolean badColor = false; try { TextReadingStyle.parseHex("#+FFFFF"); } catch (IllegalArgumentException expected) { badColor = true; } yes(badColor);
        yes(styles.withSpacing(Integer.MAX_VALUE).spacing == 200 && styles.withSize(-100).size == 14);
        yes(decode("中文\r\n下一行".getBytes(StandardCharsets.UTF_8)).equals("中文\n下一行"));
        yes(decode("中文".getBytes(Charset.forName("GB18030"))).equals("中文"));
        byte[] utf16 = "中文".getBytes(StandardCharsets.UTF_16); yes(decode(utf16).equals("中文"));
        boolean rejected = false;
        try { decode(new byte[] {0,0,1,2,3,4}); } catch (IOException expected) { rejected = true; } yes(rejected);
        rejected = false;
        try { TextSource.read(new ByteArrayInputStream(new byte[11]), 10, () -> true); } catch (IOException expected) { rejected = true; } yes(rejected);
        rejected = false;
        try { TextSource.read(new ByteArrayInputStream(new byte[] {1}), 10, () -> false); } catch (InterruptedIOException expected) { rejected = true; } yes(rejected);
        String markdown = MarkdownHtml.convert("# 标题\n普通 **重点** 和 `代码`\n\n<script>\n</script>\n\n- 列表");
        yes(markdown.contains("<h1>标题</h1>") && markdown.contains("<b>重点</b>") && markdown.contains("<tt>代码</tt>"));
        yes(markdown.contains("&lt;script&gt;") && markdown.contains("• 列表"));
        String prose = MarkdownHtml.convert("第一行\n第二行\n\n下一段\n1. 有序\n+ 无序\n> 引用\n~~~java\n<x> **原样**\n~~~");
        yes(prose.contains("<p>第一行 第二行</p><p>下一段</p>"));
        yes(prose.contains("<p>1. 有序</p>") && prose.contains("<p>• 无序</p>") && prose.contains("<blockquote><p>引用</p></blockquote>"));
        yes(prose.contains("<p><tt>&lt;x&gt;&#160;**原样**</tt></p>"));
        String inline = MarkdownHtml.convert("*斜体* _强调_ **粗体** snake_case \\*原样* `a<b`\n\n```\n未闭合");
        yes(inline.contains("<i>斜体</i>") && inline.contains("<i>强调</i>") && inline.contains("<b>粗体</b>"));
        yes(inline.contains("snake_case") && inline.contains("*原样*") && inline.contains("<tt>a&lt;b</tt>") && inline.endsWith("</tt></p>"));
        String rich = MarkdownHtml.convert("## 标题 ##\n\n[文字链接](https://example.com) ![示意](image.png) ~~删除~~ **粗体含 *斜体***\n\n- [x] 完成\n- [ ] 待办\n\n| 名称 | 内容 |\n| --- | --- |\n| 一 | 二 |\n\n```java\n  int x = 1;\n  x++;\n```");
        yes(rich.contains("<h2>标题</h2>") && rich.contains("<u>文字链接</u>") && !rich.contains("https://example.com"));
        yes(rich.contains("[图片：示意]") && rich.contains("<strike>删除</strike>") && rich.contains("<b>粗体含 <i>斜体</i></b>"));
        yes(rich.contains("<p>☑ 完成</p>") && rich.contains("<p>☐ 待办</p>"));
        yes(rich.contains("<b>名称</b>&#160; · &#160;<b>内容</b>") && rich.contains("<p>一&#160; · &#160;二</p>"));
        yes(rich.contains("<tt>&#160;&#160;int&#160;x&#160;=&#160;1;<br>&#160;&#160;x++;</tt>") && !rich.contains("```"));
        String nested = MarkdownHtml.convert("3. 第一项\n   - 子项 **强调**\n4. 第二项\n\n文本  \n硬换行\n\n    缩进代码\n    第二行");
        yes(nested.contains("<p>3. 第一项</p>") && nested.contains("<p>4. 第二项</p>") && nested.contains("&#160;&#160;• 子项 <b>强调</b>"));
        yes(nested.contains("文本<br>硬换行") && nested.contains("<tt>缩进代码<br>第二行</tt>"));
        String safeInline = MarkdownHtml.convert("甲<br>乙 <u>下划线</u> <code>代码</code> <img src=x onerror=alert(1)>");
        yes(safeInline.contains("甲<br>乙") && safeInline.contains("<u>下划线</u>") && safeInline.contains("<tt>代码</tt>"));
        yes(safeInline.contains("&lt;img src=x onerror=alert(1)&gt;"));
        String placeholderMarkdown = "Before ![alt](image.png) after";
        String placeholderEpub = "<p>Before</p><img src='x'><svg><path/></svg><p>after</p>";
        String chineseMarkdown = MarkdownHtml.convert(placeholderMarkdown);
        String chineseEpub = EpubMarkup.clean(placeholderEpub);
        Language.setEnglish(true);
        String englishMarkdown = MarkdownHtml.convert(placeholderMarkdown);
        String englishEpub = EpubMarkup.clean(placeholderEpub);
        yes(englishMarkdown.contains("[🖼:alt]") && englishMarkdown.length() == chineseMarkdown.length());
        yes(englishEpub.contains("[image…]") && englishEpub.contains("[vector …]") && englishEpub.length() == chineseEpub.length());
        Language.setEnglish(false);
        String clean = EpubMarkup.clean("<HEAD><title>隐藏</title></HEAD><p>正文</p><img alt='a > b' src='x'><svg><path/></svg><script>隐藏</script>");
        yes(clean.contains("正文") && clean.contains("[插图暂不支持]") && clean.contains("[矢量插图暂不支持]") && !clean.contains("隐藏"));
        DocumentBuilderFactory androidLike = new DocumentBuilderFactory() {
            private final DocumentBuilderFactory delegate = DocumentBuilderFactory.newInstance();
            public DocumentBuilder newDocumentBuilder() throws ParserConfigurationException { delegate.setNamespaceAware(isNamespaceAware()); return delegate.newDocumentBuilder(); }
            public void setAttribute(String name, Object value) { throw new IllegalArgumentException(name); }
            public Object getAttribute(String name) { throw new IllegalArgumentException(name); }
            public void setFeature(String name, boolean value) throws ParserConfigurationException { throw new ParserConfigurationException(name); }
            public boolean getFeature(String name) throws ParserConfigurationException { throw new ParserConfigurationException(name); }
        };
        yes(EpubText.xml("<root xmlns='urn:test'><child/></root>", androidLike).getElementsByTagNameNS("*", "child").getLength() == 1);
        rejected = false;
        try { EpubText.xml("<!DOCTYPE root [<!ENTITY x SYSTEM 'file:///secret'>]><root>&x;</root>", androidLike); } catch (IOException expected) { rejected = true; } yes(rejected);
        int[] tops = {0,10,30,45,50}; int[] starts = ReflowPages.lineStarts(tops, 30);
        yes(Arrays.equals(starts, new int[] {0,2}));
        yes(ReflowPages.pageForOffset(new int[] {0,12,27,40}, 26) == 1);
        yes(ReflowPages.pageForOffset(new int[] {0,12,27,40}, 40) == 3);
        yes(ReflowPages.pageForOffset(new int[] {0,12,27,40}, 100) == 3);
        Random random = new Random(23);
        for (int run = 0; run < 200; run++) {
            int count = 1 + random.nextInt(100), height = 20 + random.nextInt(100); int[] lines = new int[count + 1];
            for (int i = 0; i < count; i++) lines[i+1] = lines[i] + 1 + random.nextInt(height);
            int[] breaks = ReflowPages.lineStarts(lines, height); yes(breaks[0] == 0);
            for (int i = 0; i < breaks.length; i++) {
                int end = i + 1 < breaks.length ? breaks[i+1] : count;
                yes(end > breaks[i] && lines[end] - lines[breaks[i]] <= height);
                if (end < count) yes(lines[end+1] - lines[breaks[i]] > height);
            }
        }
        File book = epub("", false);
        try {
            try (InputStream in = new FileInputStream(book)) { yes(DocumentFormat.sniff(in) == DocumentFormat.EPUB); }
            List<String> chapters = EpubText.read(book, () -> true);
            yes(chapters.size() == 2 && chapters.get(0).contains("第二章") && chapters.get(1).contains("第一章"));
            yes(EpubText.resolve("OPS/book.opf", "text/caf%C3%A9.xhtml#part").equals("OPS/text/café.xhtml"));
            rejected = false; try { EpubText.resolve("OPS/book.opf", "../../outside.xhtml"); } catch (IOException expected) { rejected = true; } yes(rejected);
            rejected = false; try { EpubText.resolve("OPS/book.opf", "https://example.com/a"); } catch (IOException expected) { rejected = true; } yes(rejected);
        } finally { book.delete(); }
        for (File unsupported : new File[] {epub("<meta property='rendition:layout'>pre-paginated</meta>", false), epub("", true)}) {
            try { rejected = false; try { EpubText.read(unsupported, () -> true); } catch (IOException expected) { rejected = true; } yes(rejected); }
            finally { unsupported.delete(); }
        }
        System.out.println("PASS " + checks + " format, encoding, Markdown, EPUB spine and pagination checks");
    }
}
