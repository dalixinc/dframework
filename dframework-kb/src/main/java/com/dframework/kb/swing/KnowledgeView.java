package com.dframework.kb.swing;

import java.io.Serial;

import com.dframework.kb.KnowledgeArticle;

/**
 * A Knowledge Base entry's screen: where its article came from, and the article. An entry whose article isn't written
 * yet shows a note saying so.
 */
final class KnowledgeView extends ArticleView {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient KnowledgeArticle entry;

    KnowledgeView(KnowledgeArticle entry) {
        // The host's header already names the entry, and the article's first heading is its title.
        super(entry.read().orElse(null), entry.source(), null);
        this.entry = entry;
    }

    /** What it shows, for tests. */
    KnowledgeArticle entry() {
        return entry;
    }
}
