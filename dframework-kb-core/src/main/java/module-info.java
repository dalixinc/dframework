/**
 * Knowledge Base's engine, with no user interface: the articles copied from the Image 7 knowledge base
 * ({@code dalixinc/image7-knowledge-base}), and a reader for the Markdown they're written in. The Swing and JavaFX
 * plugins both build on it.
 */
module com.dframework.kb {
    requires transitive com.dframework.core;

    exports com.dframework.kb;
}
