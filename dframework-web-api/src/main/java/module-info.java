/**
 * DFramework Web's local API, with no user interface: what the browser version
 * can ask the desktop demos for when they serve it, on this computer only.
 * Today that is Local dig, DNS Dig run through its own engine. The demos hand
 * it to {@code WebLauncher}, which answers it beside the app's files.
 */
module com.dframework.webapi {
    requires transitive com.dframework.dig;
    requires transitive jdk.httpserver;

    exports com.dframework.webapi;
}
