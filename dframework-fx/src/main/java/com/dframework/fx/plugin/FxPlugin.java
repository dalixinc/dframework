package com.dframework.fx.plugin;

import javafx.scene.Node;

import com.dframework.core.plugin.Plugin;

/**
 * A DFramework plugin for JavaFX hosts: the toolkit-neutral {@link Plugin}
 * (identity and lifecycle, shared with Swing's {@code DPlugin}) plus a JavaFX
 * view.
 *
 * <p>Found with {@link java.util.ServiceLoader}. On the module path, the
 * plugin's module declares
 * {@code provides com.dframework.fx.plugin.FxPlugin with ...}; on the class
 * path, a file {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}
 * names the class. Either way {@link FxPluginHost#discover()} picks it up.
 * The class needs a public no-argument constructor.
 *
 * <p>A plugin offered in both toolkits returns the same {@link #id()} from
 * its Swing and JavaFX classes, so the two share saved settings and audit
 * records.
 */
public interface FxPlugin extends Plugin {

    /**
     * Builds the plugin's user interface. Called once, on the JavaFX
     * application thread, when the user first opens the plugin. If it throws,
     * the host shows the error in place of the plugin and carries on.
     */
    Node createView(FxPluginContext context);
}
