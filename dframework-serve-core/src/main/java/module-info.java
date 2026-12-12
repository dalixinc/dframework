/**
 * The D Server's engine, with no user interface: serve a folder over HTTP
 * with the JDK's own file server (the one behind {@code jwebserver}), report
 * each request, and say what command would do the same. The Swing and JavaFX
 * plugins both build on it.
 */
module com.dframework.serve {
    requires transitive com.dframework.core;
    requires jdk.httpserver;

    exports com.dframework.serve;
}
