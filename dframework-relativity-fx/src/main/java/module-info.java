/**
 * Special Relativity for JavaFX: a visual tutorial under Tutorials on the Outlook bar. The engine, which draws the
 * pictures and graphs, is {@code com.dframework.relativity}, shared with the Swing plugin.
 */
module com.dframework.relativity.fx {
    requires com.dframework.fx;
    requires com.dframework.relativity;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.relativity.fx.RelativityPlugin;
}
