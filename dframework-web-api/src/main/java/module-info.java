/**
 * DFramework Web's local API, with no user interface: what the browser version
 * can ask the desktop demos for when they serve it, on this computer only.
 * Today that is Local dig (DNS Dig's engine), Certificate Inspector's host
 * check and Signature Manager's keyring list, each run through the desktop
 * Cartridge's own engine. The demos hand it to {@code WebLauncher}, which
 * answers it beside the app's files.
 */
module com.dframework.webapi {
    requires transitive com.dframework.dig;
    requires com.dframework.certs;
    requires com.dframework.sig;
    requires transitive jdk.httpserver;

    exports com.dframework.webapi;
}
