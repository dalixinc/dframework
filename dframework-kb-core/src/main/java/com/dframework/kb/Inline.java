package com.dframework.kb;

import java.util.List;

/**
 * A piece of running text in an article: plain text, bold, italic, code, a link, or a line break. Text is always
 * text: nothing in an article is run or read as HTML.
 */
public sealed interface Inline {

    /** Plain text. */
    record Text(String text) implements Inline {
    }

    /** Bold ({@code **…**}). */
    record Strong(List<Inline> children) implements Inline {
        public Strong {
            children = List.copyOf(children);
        }
    }

    /** Italic ({@code *…*}). */
    record Emphasis(List<Inline> children) implements Inline {
        public Emphasis {
            children = List.copyOf(children);
        }
    }

    /** Code within a sentence ({@code `…`}). */
    record Code(String code) implements Inline {
    }

    /**
     * A link. {@code target} is as written: {@code #anchor} for a heading in the same article, or an address.
     */
    record Link(List<Inline> children, String target) implements Inline {
        public Link {
            children = List.copyOf(children);
        }

        /** True when it points at a heading in the same article. */
        public boolean isInternal() {
            return target.startsWith("#");
        }

        /** The heading's anchor, without the {@code #}; empty for an address. */
        public String anchor() {
            return isInternal() ? target.substring(1) : "";
        }
    }

    /** A line break within a paragraph. */
    record Break() implements Inline {
    }

    /** The text alone, with no formatting: for contents, anchors and searching. */
    static String plain(List<Inline> inlines) {
        StringBuilder out = new StringBuilder();
        for (Inline inline : inlines) {
            switch (inline) {
                case Text t -> out.append(t.text());
                case Strong s -> out.append(plain(s.children()));
                case Emphasis e -> out.append(plain(e.children()));
                case Code c -> out.append(c.code());
                case Link l -> out.append(plain(l.children()));
                case Break b -> out.append(' ');
            }
        }
        return out.toString();
    }
}
