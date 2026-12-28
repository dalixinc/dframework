/**
 * Knowledge Base for JavaFX: entries listed under Knowledge Base on the Outlook bar, each opening an article from
 * the Image 7 knowledge base. The engine is {@code com.dframework.kb}, shared with the Swing plugins.
 */
module com.dframework.kb.fx {
    requires transitive com.dframework.fx;
    requires transitive com.dframework.kb;

    // ArticleView, which an application's own help can use.
    exports com.dframework.kb.fx;

    provides com.dframework.fx.plugin.FxPlugin with
            com.dframework.kb.fx.ControlMKnowledgePlugin,
            com.dframework.kb.fx.JavaKnowledgePlugin,
            com.dframework.kb.fx.SecurityKnowledgePlugin;
}
