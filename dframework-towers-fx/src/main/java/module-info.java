/**
 * Adding to Towers for JavaFX, under Learning System on the Outlook bar. Its screen is every lesson's, {@code com.dframework.learning.fx}, and
 * everything else is in {@code com.dframework.towers}, which the Swing plugin uses too.
 */
module com.dframework.towers.fx {
    requires com.dframework.learning.fx;
    requires com.dframework.towers;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.towers.fx.TowersPlugin;
}
