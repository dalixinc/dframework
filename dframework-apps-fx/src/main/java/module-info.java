/**
 * App Manager for JavaFX: see the apps and services you're running, and
 * quit, restart or reset one that's misbehaving. The engine is
 * {@code com.dframework.apps}, shared with the Swing plugin.
 */
module com.dframework.apps.fx {
    requires com.dframework.fx;
    requires com.dframework.apps;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.apps.fx.AppsPlugin;
}
