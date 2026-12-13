/**
 * The Certificate Inspector for JavaFX: a server's TLS certificate chain,
 * who signed what and when each expires. The engine is
 * {@code com.dframework.certs}, shared with the Swing plugin.
 */
module com.dframework.certs.fx {
    requires com.dframework.fx;
    requires com.dframework.certs;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.certs.fx.CertsPlugin;
}
