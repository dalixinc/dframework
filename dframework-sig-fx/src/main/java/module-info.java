/**
 * Signature Manager for JavaFX: check a download's hash or its GPG signature.
 * The engine is {@code com.dframework.sig}, shared with the Swing plugin.
 */
module com.dframework.sig.fx {
    requires com.dframework.fx;
    requires com.dframework.sig;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.sig.fx.SigPlugin;
}
