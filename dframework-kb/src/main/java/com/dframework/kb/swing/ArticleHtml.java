package com.dframework.kb.swing;

import java.awt.Color;
import java.util.List;

import com.dframework.kb.Article;
import com.dframework.kb.Block;
import com.dframework.kb.Inline;
import com.dframework.kb.KnowledgeBaseInfo;

/**
 * An article as the simple HTML Swing's text panes show. Every piece of the article's text is escaped, so nothing in
 * it is read as HTML; only the markup made here is.
 */
final class ArticleHtml {

    /** The colours and text size an article is shown in, taken from the theme. */
    record Style(Color text, Color muted, Color link, Color codeBackground, Color border, int fontSize) {
    }

    private final Style style;
    private final boolean follows;
    private final StringBuilder out = new StringBuilder();

    private ArticleHtml(Style style, boolean follows) {
        this.style = style;
        this.follows = follows;
    }

    static String render(Article article, Style style) {
        return render(article, style, false);
    }

    /** {@code follows} is whether a link to somewhere else can be followed, rather than only shown. */
    static String render(Article article, Style style, boolean follows) {
        return new ArticleHtml(style, follows).document(article);
    }

    private String document(Article article) {
        int size = style.fontSize();
        out.append("<html><head><style>")
                .append("body { color: ").append(hex(style.text())).append("; font-size: ").append(size)
                .append("pt; margin: 4px 10px 12px 10px; }")
                .append("h1 { font-size: ").append(Math.round(size * 1.7)).append("pt; margin-top: 4px; margin-bottom: 6px; }")
                .append("h2 { font-size: ").append(Math.round(size * 1.4)).append("pt; margin-top: 16px; margin-bottom: 4px; }")
                .append("h3 { font-size: ").append(Math.round(size * 1.15)).append("pt; margin-top: 12px; margin-bottom: 4px; }")
                .append("h4, h5, h6 { font-size: ").append(size).append("pt; margin-top: 10px; margin-bottom: 4px; }")
                .append("p { margin-top: 4px; margin-bottom: 6px; }")
                .append("ul, ol { margin-top: 2px; margin-bottom: 6px; margin-left: 22px; }")
                .append("li { margin-bottom: 2px; }")
                .append("pre { font-family: monospaced; font-size: ").append(Math.max(8, size - 1))
                .append("pt; background-color: ").append(hex(style.codeBackground()))
                .append("; padding: 6px; margin-top: 4px; margin-bottom: 8px; }")
                .append("code { font-family: monospaced; }")
                .append("th { background-color: ").append(hex(style.codeBackground())).append("; text-align: left; }")
                .append("th, td { padding: 3px; }")
                .append("a { color: ").append(hex(style.text())).append("; text-decoration: none; }")
                .append("a.link { color: ").append(hex(style.link())).append("; text-decoration: underline; }")
                .append(".note { color: ").append(hex(style.muted())).append("; margin-bottom: 2px; }")
                .append("</style></head><body>");
        for (Block block : article.blocks()) {
            block(block);
        }
        return out.append("</body></html>").toString();
    }

    private void block(Block block) {
        switch (block) {
            case Block.Heading h -> {
                out.append("<h").append(h.level()).append("><a name=\"").append(escape(h.anchor())).append("\"></a>");
                inlines(h.text());
                out.append("</h").append(h.level()).append('>');
            }
            case Block.Paragraph p -> {
                out.append("<p>");
                inlines(p.text());
                out.append("</p>");
            }
            case Block.ListBlock l -> list(l);
            case Block.CodeBlock c -> {
                if (c.isDiagram()) {
                    out.append("<p class=\"note\"><i>").append(escape(KnowledgeBaseInfo.DIAGRAM_NOTE)).append("</i></p>");
                }
                out.append("<pre>").append(escape(c.code())).append("</pre>");
            }
            case Block.Table t -> table(t);
            case Block.Rule r -> out.append("<hr>");
        }
    }

    private void list(Block.ListBlock list) {
        String tag = list.ordered() ? "ol" : "ul";
        out.append('<').append(tag);
        if (list.ordered() && list.start() != 1) {
            out.append(" start=\"").append(list.start()).append('"');
        }
        out.append('>');
        for (Block.ListItem item : list.items()) {
            out.append("<li>");
            inlines(item.text());
            item.children().forEach(this::list);
            out.append("</li>");
        }
        out.append("</").append(tag).append('>');
    }

    private void table(Block.Table table) {
        out.append("<table border=\"1\" cellspacing=\"0\" cellpadding=\"3\" bordercolor=\"")
                .append(hex(style.border())).append("\">");
        out.append("<tr>");
        for (List<Inline> cell : table.header()) {
            out.append("<th>");
            inlines(cell);
            out.append("</th>");
        }
        out.append("</tr>");
        for (List<List<Inline>> row : table.rows()) {
            out.append("<tr>");
            for (List<Inline> cell : row) {
                out.append("<td valign=\"top\">");
                inlines(cell);
                out.append("</td>");
            }
            out.append("</tr>");
        }
        out.append("</table>");
    }

    private void inlines(List<Inline> inlines) {
        for (Inline inline : inlines) {
            switch (inline) {
                case Inline.Text t -> out.append(escape(t.text()));
                case Inline.Strong s -> {
                    out.append("<b>");
                    inlines(s.children());
                    out.append("</b>");
                }
                case Inline.Emphasis e -> {
                    out.append("<i>");
                    inlines(e.children());
                    out.append("</i>");
                }
                case Inline.Code c -> out.append("<code>").append(escape(c.code())).append("</code>");
                case Inline.Link l -> {
                    if (l.isInternal() || follows) {
                        out.append("<a class=\"link\" href=\"").append(escape(l.target())).append("\">");
                        inlines(l.children());
                        out.append("</a>");
                    } else {
                        // An address is shown, not followed: the article opens with no internet.
                        inlines(l.children());
                        out.append(" (").append(escape(l.target())).append(')');
                    }
                }
                case Inline.Break b -> out.append("<br>");
            }
        }
    }

    static String escape(String text) {
        StringBuilder s = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> s.append("&amp;");
                case '<' -> s.append("&lt;");
                case '>' -> s.append("&gt;");
                case '"' -> s.append("&quot;");
                default -> s.append(c);
            }
        }
        return s.toString();
    }

    private static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }
}
