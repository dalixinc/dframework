package com.dframework.kb.fx;

import com.dframework.kb.KnowledgeArticle;

/**
 * A Knowledge Base entry's screen: where its article came from, and the article. An entry whose article isn't written
 * yet shows a note saying so.
 */
final class KnowledgeView extends ArticleView {

    private final KnowledgeArticle entry;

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
