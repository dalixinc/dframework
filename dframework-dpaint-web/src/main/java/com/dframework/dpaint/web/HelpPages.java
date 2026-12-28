package com.dframework.dpaint.web;

import com.dframework.dpaint.Help;
import com.dframework.kb.Block;
import com.dframework.kb.Inline;
import java.util.List;
import java.util.Map;

/** DPaint's help and the User Guide's chapter, for the page to draw: only words and what they are, with no HTML. */
final class HelpPages {

    private HelpPages() {
    }

    static Map<String, Object> pages() {
        return Map.of("title", Help.TITLE, "guideTitle", Help.GUIDE_TITLE,
                "topics", Help.topics().blocks().stream().map(HelpPages::block).toList(),
                "guide", Help.guide().blocks().stream().map(HelpPages::block).toList());
    }

    private static Map<String, Object> block(Block block) {
        return switch (block) {
            case Block.Heading h -> Map.of("kind", "heading", "level", h.level(), "anchor", h.anchor(), "text", words(h.text()));
            case Block.Paragraph p -> Map.of("kind", "paragraph", "text", words(p.text()));
            case Block.ListBlock l -> Map.of("kind", "list", "ordered", l.ordered(), "items", l.items().stream()
                    .map(item -> Map.of("text", words(item.text()),
                            "lists", item.children().stream().map(HelpPages::block).toList())).toList());
            case Block.CodeBlock c -> Map.of("kind", "code", "text", c.code());
            case Block.Table t -> Map.of("kind", "table", "header", row(t.header()),
                    "rows", t.rows().stream().map(HelpPages::row).toList());
            case Block.Rule r -> Map.of("kind", "rule");
        };
    }

    private static List<List<Map<String, Object>>> row(List<List<Inline>> cells) {
        return cells.stream().map(HelpPages::words).toList();
    }

    private static List<Map<String, Object>> words(List<Inline> inlines) {
        return inlines.stream().map(HelpPages::word).toList();
    }

    private static Map<String, Object> word(Inline inline) {
        return switch (inline) {
            case Inline.Text t -> Map.of("kind", "text", "text", t.text());
            case Inline.Code c -> Map.of("kind", "code", "text", c.code());
            case Inline.Strong s -> Map.of("kind", "strong", "children", words(s.children()));
            case Inline.Emphasis e -> Map.of("kind", "emphasis", "children", words(e.children()));
            case Inline.Link l -> Map.of("kind", "link", "to", l.target(), "children", words(l.children()));
            case Inline.Break b -> Map.of("kind", "break");
        };
    }
}
