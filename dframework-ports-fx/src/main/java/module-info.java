/**
 * Port Watch for JavaFX: who is listening on which port and who they're
 * talking to. The engine is {@code com.dframework.ports}, shared with the
 * Swing plugin.
 */
module com.dframework.ports.fx {
    requires com.dframework.fx;
    requires com.dframework.ports;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.ports.fx.PortsPlugin;
}
