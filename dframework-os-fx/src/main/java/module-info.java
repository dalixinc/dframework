/**
 * OS Commander for JavaFX: what's in this computer and its operating system.
 * The engine is {@code com.dframework.os}, shared with the Swing plugin.
 */
module com.dframework.os.fx {
    requires com.dframework.fx;
    requires com.dframework.os;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.os.fx.OsPlugin;
}
