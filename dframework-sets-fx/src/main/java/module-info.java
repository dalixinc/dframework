/**
 * Sets and Numbers for JavaFX: the first lesson under Learning System on the Outlook bar. Everything but the screen is in
 * {@code com.dframework.sets}, which the Swing plugin uses too.
 */
module com.dframework.sets.fx {
    requires com.dframework.fx;
    requires com.dframework.sets;
    requires com.dframework.relativity.fx;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.sets.fx.SetsPlugin;
}
