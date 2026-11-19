// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** Limited EPUB text extraction: follows the package spine, with no network or file extraction. */
final class EpubText {
    private EpubText() { }
    private static final class Item {
        final String href, type, properties;
        Item(String href, String type, String properties) { this.href = href; this.type = type; this.properties = properties; }
    }
    static List<String> read(File file, BooleanSupplier active) throws IOException {
        try (ZipFile zip = new ZipFile(file)) {
            if (zip.getEntry("META-INF/encryption.xml") != null) throw new IOException("暂不支持含加密资源的 EPUB");
            Document container = xml(read(zip, "META-INF/container.xml", 1024 * 1024, active));
            NodeList roots = container.getElementsByTagNameNS("*", "rootfile");
            if (roots.getLength() == 0) throw new IOException("EPUB 缺少书籍目录");
            String packagePath = resolve("", ((Element)roots.item(0)).getAttribute("full-path"));
            Document opf = xml(read(zip, packagePath, 4 * 1024 * 1024, active));
            NodeList meta = opf.getElementsByTagNameNS("*", "meta");
            for (int i = 0; i < meta.getLength(); i++) {
                Element e = (Element)meta.item(i);
                if ("rendition:layout".equals(e.getAttribute("property")) && "pre-paginated".equals(e.getTextContent().trim()))
                    throw new IOException("暂不支持固定版式 EPUB");
            }
            Map<String, Item> manifest = new HashMap<>(); NodeList items = opf.getElementsByTagNameNS("*", "item");
            for (int i = 0; i < items.getLength(); i++) {
                Element e = (Element)items.item(i);
                manifest.put(e.getAttribute("id"), new Item(e.getAttribute("href"), e.getAttribute("media-type"), e.getAttribute("properties")));
            }
            List<String> chapters = new ArrayList<>(); int total = 0; NodeList spine = opf.getElementsByTagNameNS("*", "itemref");
            if (spine.getLength() > 5000) throw new IOException("EPUB 章节过多");
            for (int i = 0; i < spine.getLength(); i++) {
                if (!active.getAsBoolean()) throw new java.io.InterruptedIOException("阅读内容已更换");
                Element ref = (Element)spine.item(i); if ("no".equalsIgnoreCase(ref.getAttribute("linear"))) continue;
                Item item = manifest.get(ref.getAttribute("idref"));
                if (item == null) throw new IOException("EPUB 阅读顺序不完整");
                if (item.properties.contains("rendition:layout-pre-paginated")) throw new IOException("暂不支持固定版式 EPUB");
                if (!"application/xhtml+xml".equals(item.type) && !"text/html".equals(item.type))
                    throw new IOException("暂不支持此 EPUB 内容类型：" + item.type);
                String chapter = read(zip, resolve(packagePath, item.href), 8 * 1024 * 1024, active);
                total += chapter.length(); if (total > TextSource.LIMIT) throw new IOException("EPUB 文字内容过大");
                chapters.add(chapter);
            }
            if (chapters.isEmpty()) throw new IOException("EPUB 没有可阅读的文字章节");
            return chapters;
        } catch (java.util.zip.ZipException invalid) { throw new IOException("EPUB 文件格式不正确", invalid); }
    }
    private static String read(ZipFile zip, String path, int limit, BooleanSupplier active) throws IOException {
        ZipEntry entry = zip.getEntry(path);
        if (entry == null || entry.isDirectory()) throw new IOException("EPUB 缺少资源：" + path);
        if (entry.getSize() > limit) throw new IOException("EPUB 内容过大");
        try (java.io.InputStream in = zip.getInputStream(entry)) { return TextSource.read(in, limit, active); }
    }
    private static Document xml(String text) throws IOException { return xml(text, DocumentBuilderFactory.newInstance()); }
    static Document xml(String text, DocumentBuilderFactory f) throws IOException {
        try {
            // Android's DOM factory may not support Xerces feature flags; reject DTDs before parsing.
            String upper = text.toUpperCase(Locale.ROOT);
            if (upper.contains("<!DOCTYPE") || upper.contains("<!ENTITY")) throw new IOException("不支持 EPUB XML 中的 DTD");
            f.setNamespaceAware(true); f.setExpandEntityReferences(false);
            try { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); } catch (javax.xml.parsers.ParserConfigurationException ignored) { }
            try { f.setFeature("http://xml.org/sax/features/external-general-entities", false); } catch (javax.xml.parsers.ParserConfigurationException ignored) { }
            try { f.setFeature("http://xml.org/sax/features/external-parameter-entities", false); } catch (javax.xml.parsers.ParserConfigurationException ignored) { }
            DocumentBuilder b = f.newDocumentBuilder(); b.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
            return b.parse(new InputSource(new StringReader(text)));
        } catch (Exception error) { throw new IOException("EPUB 目录格式不正确", error); }
    }
    static String resolve(String base, String href) throws IOException {
        try {
            URI ref = new URI(href.replace(" ", "%20"));
            if (ref.isAbsolute() || ref.getRawAuthority() != null || ref.getPath() == null || ref.getPath().startsWith("/") || ref.getPath().contains("\\"))
                throw new IOException("EPUB 使用了不支持的资源地址");
            String parent = base.contains("/") ? base.substring(0, base.lastIndexOf('/') + 1) : "";
            ArrayDeque<String> parts = new ArrayDeque<>();
            for (String part : (parent + ref.getPath()).split("/")) {
                if (part.isEmpty() || part.equals(".")) continue;
                if (part.equals("..")) { if (parts.isEmpty()) throw new IOException("EPUB 资源路径越界"); parts.removeLast(); }
                else parts.addLast(part);
            }
            if (parts.isEmpty()) throw new IOException("EPUB 资源地址为空");
            return String.join("/", parts);
        } catch (URISyntaxException invalid) { throw new IOException("EPUB 资源地址不正确", invalid); }
    }
}
