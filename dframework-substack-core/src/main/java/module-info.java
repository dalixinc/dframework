/**
 * Substack RSS reader's engine, with no user interface: it turns a publication's address into its public feed's
 * address, reads public RSS feeds (no sign-in, no cookies), keeps the reader's list of publications and which are
 * hidden, filters the posts by subject, and turns a post's HTML into readable text. The Swing and JavaFX plugins
 * both build on it.
 */
module com.dframework.substack {
    requires transitive com.dframework.core;
    requires java.net.http;
    requires java.xml;

    exports com.dframework.substack;
}
