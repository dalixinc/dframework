package com.dframework.kb;

import java.util.List;
import java.util.Optional;

/** An article, read from Markdown: its title and its blocks. */
public record Article(String title, List<Block> blocks) {

    public Article {
        blocks = List.copyOf(blocks);
    }

    /** The headings for a contents list: levels 2 and 3, in order. */
    public List<Block.Heading> contents() {
        return blocks.stream()
                .filter(Block.Heading.class::isInstance)
                .map(Block.Heading.class::cast)
                .filter(h -> h.level() == 2 || h.level() == 3)
                .toList();
    }

    /** The heading with this anchor, if there is one. */
    public Optional<Block.Heading> heading(String anchor) {
        return blocks.stream()
                .filter(Block.Heading.class::isInstance)
                .map(Block.Heading.class::cast)
                .filter(h -> h.anchor().equals(anchor))
                .findFirst();
    }
}
