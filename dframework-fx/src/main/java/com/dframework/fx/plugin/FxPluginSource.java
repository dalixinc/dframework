package com.dframework.fx.plugin;

import java.util.List;
import java.util.function.Consumer;

/**
 * Gives a host plugins that aren't classes of their own, such as the Cartridges built in Cartridge Builder, each made
 * from a file: JavaFX's {@code DPluginSource}. A host finds sources as it finds plugins, through
 * {@link java.util.ServiceLoader}: {@code provides com.dframework.fx.plugin.FxPluginSource} in a module, or
 * {@code META-INF/services/com.dframework.fx.plugin.FxPluginSource} on the class path. It needs a public
 * no-argument constructor.
 *
 * <p>{@link FxPluginHost#discover()} and {@link FxPluginHost#addInstalled} ask every source, each time they look, and
 * {@link com.dframework.core.plugin.PluginServices#findNewPlugins()} asks them again while the application runs.
 */
public interface FxPluginSource {

    /**
     * The plugins this source has now, as new instances each time, since a host may look more than once.
     *
     * @param skipped told, in a line each, about anything it has to leave out and why, such as a file it can't read
     */
    List<FxPlugin> plugins(Consumer<String> skipped);
}
