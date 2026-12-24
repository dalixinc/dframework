package com.dframework.kb;

import java.util.List;

/** A block of an article: a heading, a paragraph, a list, a code block, a table, or a dividing line. */
public sealed interface Block {

    /**
     * A heading, level 1 to 6. {@code anchor} is the name GitHub gives it, such as
     * {@code 1-how-java-releases-work}, so the article's own links ({@code #…}) find it.
     */
    record Heading(int level, List<Inline> text, String anchor) implements Block {
        public Heading {
            text = List.copyOf(text);
        }

        /** The heading's text alone, with no formatting. */
        public String plainText() {
            return Inline.plain(text);
        }
    }

    /** A paragraph. */
    record Paragraph(List<Inline> text) implements Block {
        public Paragraph {
            text = List.copyOf(text);
        }
    }

    /** A bulleted or numbered list; a numbered one counts from {@code start}. */
    record ListBlock(boolean ordered, int start, List<ListItem> items) implements Block {
        public ListBlock {
            items = List.copyOf(items);
        }
    }

    /** One item of a list, with any lists inside it. */
    record ListItem(List<Inline> text, List<ListBlock> children) {
        public ListItem {
            text = List.copyOf(text);
            children = List.copyOf(children);
        }
    }

    /**
     * A block of code, as written, with the language its fence named ({@code java}, {@code bash}, {@code mermaid},
     * …) or an empty string.
     */
    record CodeBlock(String language, String code) implements Block {

        /** True for a Mermaid diagram, which is shown as its source. */
        public boolean isDiagram() {
            return language.equalsIgnoreCase("mermaid");
        }
    }

    /** A table: a header row and the rows under it, every row as wide as the header. */
    record Table(List<List<Inline>> header, List<List<List<Inline>>> rows) implements Block {
        public Table {
            header = header.stream().map(List::copyOf).toList();
            rows = rows.stream().map(row -> row.stream().map(List::copyOf).toList()).toList();
        }
    }

    /** A dividing line ({@code ---}). */
    record Rule() implements Block {
    }
}
