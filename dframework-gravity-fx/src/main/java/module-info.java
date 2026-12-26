/**
 * General Relativity for JavaFX: a visual tutorial under Tutorials on the Outlook bar, after Orbits. The engine,
 * which draws the pictures and graphs, is {@code com.dframework.gravity}, shared with the Swing plugin; the drawing
 * panel and the How it works window are Special Relativity's.
 */
module com.dframework.gravity.fx {
    requires com.dframework.fx;
    requires com.dframework.gravity;
    requires com.dframework.relativity.fx;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.gravity.fx.GravityPlugin;
}
