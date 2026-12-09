package com.dframework.fx.plugin;

import javafx.scene.Node;

import com.dframework.core.plugin.PluginServices;

/**
 * What the JavaFX host provides to a running {@link FxPlugin}: the
 * toolkit-neutral {@link PluginServices} (audit log, settings, AI assistant,
 * commands), plus the node hosting the plugin.
 */
public interface FxPluginContext extends PluginServices {

    /** The plugin this context belongs to. */
    @Override
    FxPlugin plugin();

    /**
     * The node hosting the plugin. Its window, {@code node().getScene().getWindow()},
     * is the owner for dialogs.
     */
    Node node();
}
