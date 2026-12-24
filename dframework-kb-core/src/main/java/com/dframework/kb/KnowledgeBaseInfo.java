package com.dframework.kb;

/** What the Knowledge Base entries share, so its Swing and JavaFX plugins present them identically. */
public final class KnowledgeBaseInfo {

    /** The Outlook bar group the entries are listed under. */
    public static final String CATEGORY = "Knowledge Base";

    /** Where the articles are written and kept. */
    public static final String REPOSITORY = "dalixinc/image7-knowledge-base";

    /** What a diagram in an article is shown as. */
    public static final String DIAGRAM_NOTE = "A diagram, written in Mermaid. The article's page in "
            + REPOSITORY + " on GitHub shows it drawn.";

    private KnowledgeBaseInfo() {
    }
}
