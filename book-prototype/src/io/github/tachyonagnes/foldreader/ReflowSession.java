// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.text.Html;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.function.BooleanSupplier;
import java.util.ArrayList;

/** Worker-owned text layout; rendered pages share the same layout at all raster resolutions. */
final class ReflowSession implements Closeable {
    private final File cachedFile;
    private final CharSequence content;
    private StaticLayout layout;
    private TextPaint textPaint;
    private int width, height, inset, paper, ink;
    private float textSize, lineSpacing;
    private String family;
    private int[] startLines = {0}, offsets = {0};

    ReflowSession(File file, DocumentFormat format, BooleanSupplier active) throws IOException {
        cachedFile = file; CharSequence value;
        if (format == DocumentFormat.EPUB) {
            SpannableStringBuilder book = new SpannableStringBuilder();
            for (String html : EpubText.read(file, active)) {
                if (!active.getAsBoolean()) throw new InterruptedIOException("阅读内容已更换");
                String clean = EpubMarkup.clean(html);
                if (book.length() > 0) book.append("\n\n");
                book.append(Html.fromHtml(clean, Html.FROM_HTML_MODE_COMPACT));
            }
            for (ForegroundColorSpan span : book.getSpans(0, book.length(), ForegroundColorSpan.class)) book.removeSpan(span);
            for (BackgroundColorSpan span : book.getSpans(0, book.length(), BackgroundColorSpan.class)) book.removeSpan(span);
            value = book;
        } else {
            String text;
            try (FileInputStream in = new FileInputStream(file)) { text = TextSource.read(in, TextSource.LIMIT, active); }
            value = format == DocumentFormat.MARKDOWN ? Html.fromHtml(MarkdownHtml.convert(text), Html.FROM_HTML_MODE_COMPACT) : text;
        }
        content = value.length() == 0 ? Language.text("（空文档）") : value;
    }
    int[] configure(int width, int height, float textSize, int padding, int paper, int ink,
                    String family, float lineSpacing, BooleanSupplier active) throws IOException {
        if (!active.getAsBoolean()) throw new InterruptedIOException("阅读内容已更换");
        int safePadding = Math.max(0, Math.min(padding, Math.max(0, Math.min(width, height) / 4)));
        if (layout != null && this.width == width && this.height == height && this.inset == safePadding &&
                this.textSize == textSize && this.lineSpacing == lineSpacing && this.family.equals(family)) {
            this.paper = paper; this.ink = ink; textPaint.setColor(ink); return offsets;
        }
        TextPaint paint = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.SUBPIXEL_TEXT_FLAG);
        paint.setColor(ink); paint.setTextSize(textSize); paint.setTypeface(Typeface.create(family, Typeface.NORMAL));
        StaticLayout next = StaticLayout.Builder.obtain(content, 0, content.length(), paint, Math.max(1, width - safePadding * 2))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(0, lineSpacing).build();
        if (!active.getAsBoolean()) throw new InterruptedIOException("阅读内容已更换");
        int[] tops = new int[next.getLineCount() + 1];
        for (int i = 0; i < tops.length; i++) tops[i] = next.getLineTop(i);
        int[] lines = ReflowPages.lineStarts(tops, Math.max(1, height - safePadding * 2));
        int[] nextOffsets = new int[lines.length];
        for (int i = 0; i < lines.length; i++) nextOffsets[i] = next.getLineStart(lines[i]);
        layout = next; textPaint = paint; this.width = width; this.height = height; this.inset = safePadding; this.textSize = textSize;
        this.family = family; this.lineSpacing = lineSpacing;
        this.paper = paper; this.ink = ink; startLines = lines; offsets = nextOffsets; return offsets;
    }
    Bitmap render(int page, int targetWidth, int targetHeight, BooleanSupplier active) throws IOException {
        return renderRegion(page, targetWidth, targetHeight, 0, 0, targetWidth, targetHeight, active);
    }
    ReflowDetail detail(int page) {
        ArrayList<ReflowDetail.Glyph> glyphs = new ArrayList<>();
        int first = startLines[page], end = page + 1 < startLines.length ? startLines[page + 1] : layout.getLineCount();
        int pageTop = layout.getLineTop(first);
        for (int line = first; line < end; line++) {
            float top = inset + layout.getLineTop(line) - pageTop;
            float bottom = Math.min(height - inset, inset + layout.getLineBaseline(line) + Math.max(1, textSize * .1f) - pageTop);
            int lineEnd = layout.getLineEnd(line);
            for (int i = layout.getLineStart(line); i < lineEnd;) {
                int next = Math.min(lineEnd, i + Character.charCount(Character.codePointAt(content, i)));
                String text = content.subSequence(i, next).toString();
                if (!"\n".equals(text) && !"\r".equals(text)) {
                    float a = inset + layout.getPrimaryHorizontal(i);
                    float b = inset + (next == lineEnd && line + 1 < layout.getLineCount() && layout.getLineStart(line + 1) == next ?
                            (layout.getParagraphDirection(line) < 0 ? layout.getLineLeft(line) : layout.getLineRight(line)) : layout.getPrimaryHorizontal(next));
                    float left = Math.max(inset, Math.min(a, b)), right = Math.min(width - inset, Math.max(a, b));
                    if (right > left && bottom > top) glyphs.add(new ReflowDetail.Glyph(i, next, line,
                            text, new android.graphics.RectF(left, top, right, bottom)));
                }
                i = next;
            }
        }
        return new ReflowDetail(width, height, glyphs);
    }
    Bitmap renderTile(MagnifierTile tile, BooleanSupplier active) throws IOException {
        return renderRegion(tile.page, tile.pageWidth, tile.pageHeight, tile.left, tile.top, tile.width, tile.height, active);
    }
    private Bitmap renderRegion(int page, int pageWidth, int pageHeight, int left, int top,
                                int targetWidth, int targetHeight, BooleanSupplier active) throws IOException {
        if (layout == null || page < 0 || page >= startLines.length) throw new IOException("文字书页尚未准备完成");
        if (!active.getAsBoolean()) throw new InterruptedIOException("阅读内容已更换");
        Bitmap image = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888);
        try {
            image.eraseColor(paper); Canvas canvas = new Canvas(image);
            canvas.translate(-left, -top);
            canvas.scale(pageWidth / (float)width, pageHeight / (float)height);
            int endLine = page + 1 < startLines.length ? startLines[page + 1] : layout.getLineCount();
            int pageBottom = inset + layout.getLineTop(endLine) - layout.getLineTop(startLines[page]);
            canvas.clipRect(inset, inset, width - inset, Math.min(height - inset, pageBottom));
            canvas.translate(inset, inset - layout.getLineTop(startLines[page])); layout.draw(canvas);
            if (!active.getAsBoolean()) throw new InterruptedIOException("阅读内容已更换");
            return image;
        } catch (RuntimeException | IOException | OutOfMemoryError error) { image.recycle(); throw error; }
    }
    @Override public void close() { layout = null; textPaint = null; cachedFile.delete(); }
}
