package com.dframework.core.plugin;

import java.util.Objects;

/**
 * A command a plugin offers through {@link PluginServices#addCommand}, held
 * in a toolkit-neutral form until a command palette shows it.
 *
 * @param pluginId the plugin that offered it
 * @param category grouping shown before the name, e.g. "DNS Dig"; may be {@code null}
 * @param name     what the user searches for and sees, e.g. "Run Lookup"
 * @param action   what to do when chosen
 */
public record PluginCommand(String pluginId, String category, String name, Runnable action) {

    public PluginCommand {
        Objects.requireNonNull(pluginId, "pluginId");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(action, "action");
    }
}
