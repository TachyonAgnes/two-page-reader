// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.Strikethrough;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemMarker;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.*;
import org.commonmark.parser.Parser;

/** CommonMark rendered with the subset of HTML that Android's text renderer understands. */
final class MarkdownHtml {
    private static final java.util.List<Extension> EXTENSIONS = Arrays.asList(
            TablesExtension.create(), StrikethroughExtension.create(), TaskListItemsExtension.create());
    private static final Parser PARSER = Parser.builder().extensions(EXTENSIONS).build();
    private MarkdownHtml() { }

    static String convert(String source) {
        Render render = new Render(); PARSER.parse(source).accept(render); return render.html.toString();
    }

    private static final class Render extends AbstractVisitor {
        final StringBuilder html = new StringBuilder();
        final Deque<Integer> ordered = new ArrayDeque<>();
        int depth;
        private void wrap(String tag, Node node) { html.append('<').append(tag).append('>'); visitChildren(node); html.append("</").append(tag).append('>'); }
        @Override public void visit(Paragraph node) { wrap("p", node); }
        @Override public void visit(Heading node) { wrap("h" + node.getLevel(), node); }
        @Override public void visit(StrongEmphasis node) { wrap("b", node); }
        @Override public void visit(Emphasis node) { wrap("i", node); }
        @Override public void visit(BlockQuote node) { wrap("blockquote", node); }
        @Override public void visit(Text node) { html.append(escape(node.getLiteral())); }
        @Override public void visit(SoftLineBreak node) { html.append(' '); }
        @Override public void visit(HardLineBreak node) { html.append("<br>"); }
        @Override public void visit(Code node) { html.append("<tt>").append(escape(node.getLiteral())).append("</tt>"); }
        @Override public void visit(FencedCodeBlock node) { codeBlock(node.getLiteral()); }
        @Override public void visit(IndentedCodeBlock node) { codeBlock(node.getLiteral()); }
        private void codeBlock(String value) {
            // Html.fromHtml does not preserve <pre> whitespace or line breaks.
            html.append("<p><tt>");
            String text = value.endsWith("\n") ? value.substring(0, value.length() - 1) : value;
            html.append(escape(text).replace("\t", "&#160;&#160;&#160;&#160;").replace(" ", "&#160;").replace("\n", "<br>"));
            html.append("</tt></p>");
        }
        @Override public void visit(Link node) { wrap("u", node); }
        @Override public void visit(Image node) {
            html.append(Language.text("[图片")); if (node.getFirstChild() != null) { html.append(Language.text("：")); visitChildren(node); } html.append(']');
        }
        @Override public void visit(ThematicBreak node) { html.append("<p>────────</p>"); }
        @Override public void visit(HtmlInline node) {
            String raw = node.getLiteral(), tag = raw.trim().toLowerCase(java.util.Locale.ROOT);
            // Only forward simple presentational tags; never pass through attributes or active markup.
            if (tag.equals("<br>") || tag.equals("<br/>") || tag.equals("<br />")) html.append("<br>");
            else if (tag.matches("</?(b|strong|i|em|u|s|strike|sub|sup|tt)>")) html.append(tag);
            else if (tag.equals("<del>") || tag.equals("</del>")) html.append(tag.charAt(1) == '/' ? "</strike>" : "<strike>");
            else if (tag.equals("<code>") || tag.equals("</code>")) html.append(tag.charAt(1) == '/' ? "</tt>" : "<tt>");
            else html.append(escape(raw));
        }
        @Override public void visit(HtmlBlock node) { html.append("<p>").append(escape(node.getLiteral()).replace("\n", "<br>")).append("</p>"); }
        @Override public void visit(BulletList node) { depth++; visitChildren(node); depth--; }
        @Override public void visit(OrderedList node) {
            depth++; ordered.push(node.getMarkerStartNumber() == null ? 1 : node.getMarkerStartNumber());
            visitChildren(node); ordered.pop(); depth--;
        }
        @Override public void visit(ListItem node) {
            boolean first = true;
            TaskListItemMarker task = null;
            for (Node child = node.getFirstChild(); child != null; child = child.getNext()) {
                if (child instanceof TaskListItemMarker) { task = (TaskListItemMarker)child; }
                else if (child instanceof Paragraph) {
                    html.append("<p>");
                    for (int i = 1; i < Math.min(depth, 8); i++) html.append("&#160;&#160;");
                    if (first) {
                        int number = 0;
                        if (node.getParent() instanceof OrderedList) { number = ordered.pop(); ordered.push(number + 1); }
                        if (task != null) html.append(task.isChecked() ? '☑' : '☐');
                        else if (node.getParent() instanceof OrderedList) html.append(number).append('.');
                        else html.append('•');
                        html.append(' '); first = false;
                    }
                    visitChildren(child); html.append("</p>");
                } else child.accept(this);
            }
        }
        @Override public void visit(CustomBlock node) { visitChildren(node); }
        @Override public void visit(CustomNode node) {
            if (node instanceof Strikethrough) wrap("strike", node);
            else if (node instanceof TaskListItemMarker) html.append(((TaskListItemMarker)node).isChecked() ? "☑ " : "☐ ");
            else if (node instanceof TableRow) wrap("p", node);
            else if (node instanceof TableCell) {
                if (node.getPrevious() != null) html.append("&#160; · &#160;");
                if (((TableCell)node).isHeader()) wrap("b", node); else visitChildren(node);
            } else visitChildren(node);
        }
    }
    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
