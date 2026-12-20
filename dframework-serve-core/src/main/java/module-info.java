/**
 * The D Server's engine, with no user interface: serve a folder over HTTP
 * with the JDK's own file server (the one behind {@code jwebserver}), report
 * each request, and say what command would do the same. The Swing and JavaFX
 * plugins both build on it.
 */
module com.dframework.serve {
    requires transitive com.dframework.core;
    // transitive: WebLauncher takes an HttpHandler for DFramework Web's local API.
    requires transitive jdk.httpserver;

    exports com.dframework.serve;
}
