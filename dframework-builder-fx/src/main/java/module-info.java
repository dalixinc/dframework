/**
 * Cartridge Builder for JavaFX: build a Cartridge from DFramework's widgets, wire it to a SQL or REST connector and
 * try it, then save it, which puts it on the Outlook bar. The engine is {@code com.dframework.builder}, shared with
 * the Swing builder, so a Cartridge built in either runs in both.
 */
module com.dframework.builder.fx {
    requires com.dframework.fx;
    requires com.dframework.builder;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.builder.fx.CartridgeBuilderPlugin;
    provides com.dframework.fx.plugin.FxPluginSource with com.dframework.builder.fx.BuiltCartridges;
}
