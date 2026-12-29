/** What every App Deck's web server shares in hosted mode, on the JDK's own HTTP server. */
module com.dframework.host {
    requires transitive com.dframework.core;
    requires transitive jdk.httpserver;

    exports com.dframework.host;
}
