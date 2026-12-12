// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

public final class LanguageTests {
    public static void main(String[] args) {
        Language.setEnglish(false);
        assert Language.text("书库").equals("书库");
        Language.setEnglish(true);
        assert Language.text("书库").equals("Library");
        assert Language.text("回到第 ").equals("Back to page ");
        assert Language.text("untouched user text").equals("untouched user text");
        assert Language.documentError("EPUB 缺少资源：chapter.xhtml").equals("Missing EPUB resource: chapter.xhtml");
        assert Language.documentError("暂不支持此 EPUB 内容类型：image/png").equals("Unsupported EPUB content type: image/png");
        assert Language.documentError("不支持 EPUB XML 中的 DTD").equals("DTD declarations in EPUB XML are not supported");
        Language.setEnglish(false);
        assert Language.text("书库").equals("书库");
        System.out.println("PASS language switching and fallback");
    }
}
