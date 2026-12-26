/**
 * Escape Velocity for JavaFX: a visual tutorial under Tutorials on the Outlook bar, after Special Relativity. The
 * engine, which draws the pictures and graph, is {@code com.dframework.escape}, shared with the Swing plugin; the
 * drawing panel and the How it works window are Special Relativity's.
 */
module com.dframework.escape.fx {
    requires com.dframework.fx;
    requires com.dframework.escape;
    requires com.dframework.relativity.fx;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.escape.fx.EscapePlugin;
}
