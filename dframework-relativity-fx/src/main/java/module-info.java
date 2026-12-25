/**
 * Special Relativity for JavaFX: a visual tutorial under Tutorials on the Outlook bar. The engine, which draws the
 * pictures and graphs, is {@code com.dframework.relativity}, shared with the Swing plugin.
 */
module com.dframework.relativity.fx {
    requires transitive com.dframework.fx;
    requires transitive com.dframework.relativity;
    requires transitive javafx.controls;

    // The drawing panel and the How it works window, for Escape Velocity, the next tutorial.
    exports com.dframework.relativity.fx;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.relativity.fx.RelativityPlugin;
}
