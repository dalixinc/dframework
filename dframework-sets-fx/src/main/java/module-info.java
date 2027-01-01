/**
 * Sets and Numbers for JavaFX, under Learning System on the Outlook bar. Its screen is every lesson's, {@code com.dframework.learning.fx}, and
 * everything else is in {@code com.dframework.sets}, which the Swing plugin uses too.
 */
module com.dframework.sets.fx {
    requires com.dframework.learning.fx;
    requires com.dframework.sets;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.sets.fx.SetsPlugin;
}
