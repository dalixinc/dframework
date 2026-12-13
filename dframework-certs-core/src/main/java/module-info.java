/**
 * The Certificate Inspector's engine, with no user interface: connects to a
 * server over TLS, reads the certificate chain it sends, checks it the way
 * Java would, and describes each certificate: who it's for, who signed it
 * and when it expires. The Swing and JavaFX plugins both build on it.
 */
module com.dframework.certs {
    requires transitive com.dframework.core;

    exports com.dframework.certs;
}
