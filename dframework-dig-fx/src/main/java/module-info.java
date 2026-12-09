/**
 * DNS Dig for JavaFX: run dig lookups and see exactly what runs. The engine
 * is {@code com.dframework.dig}, shared with the Swing plugin.
 */
module com.dframework.dig.fx {
    requires com.dframework.fx;
    requires com.dframework.dig;
    requires atlantafx.base;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.dig.fx.DigPlugin;
}
