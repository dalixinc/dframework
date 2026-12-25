package com.dframework.core.plugin;

import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;

import com.dframework.core.ai.AiAssistant;
import com.dframework.core.applet.PluginConfig;
import com.dframework.core.audit.AuditLog;

/**
 * What a host provides to a running {@link Plugin}, in either toolkit. Each
 * toolkit's context extends this with the component hosting the plugin.
 *
 * <p>Code that needs only these services, such as a plugin's model or its
 * command runner, can take a {@code PluginServices} and so be shared between
 * a plugin's Swing and JavaFX versions.
 */
public interface PluginServices {

    /** The plugin these services belong to. */
    Plugin plugin();

    /** The application's audit log. */
    AuditLog auditLog();

    /** Records an audit entry with this plugin's id as the source. */
    default AuditLog.Entry audit(String action, Map<String, ?> details) {
        return auditLog().record(plugin().id(), action, details);
    }

    /** This plugin's own saved settings, kept between runs. */
    Preferences preferences();

    /**
     * What the application's file says a setting should be, if it says. {@link #preferences()} already takes it into
     * account, so this is for showing that a setting is fixed, and for those a person can't choose at all.
     */
    default Optional<PluginConfig.Value> configured(String setting) {
        return Optional.empty();
    }

    /**
     * Offers a command to the window's command palette, if it has one, e.g.
     * {@code addCommand("DNS Dig", "Run Lookup", view::run)}.
     */
    void addCommand(String category, String name, Runnable action);

    /**
     * Whether the host can {@link #open} the plugin with this id: it's
     * installed, and the host can bring it forward. Use it to hide a button
     * such as "Show in App Manager" when App Manager isn't there.
     */
    default boolean canOpen(String pluginId) {
        return false;
    }

    /**
     * Brings another plugin forward, starting it if needed, and passes it
     * {@code request} ({@link Plugin#onRequest}). Call it on the toolkit's UI
     * thread.
     *
     * @return false if there's no such plugin, the host can't show it, it
     *         failed to start, or it didn't understand the request
     */
    default boolean open(String pluginId, Map<String, String> request) {
        return false;
    }

    /**
     * Asks the host to look for plugins again and add any new ones to its navigation, as Cartridge Builder does
     * when a Cartridge is saved where the host finds them. Plugins already there stay as they are. Call it on the
     * toolkit's UI thread. The default does nothing, for a host that finds its plugins only once.
     */
    default void findNewPlugins() {
    }

    /**
     * The AI assistant the host offers, if any (for example, Claude, when the
     * {@code dframework-ai} module is on the classpath).
     */
    default Optional<AiAssistant> ai() {
        return Optional.empty();
    }
}
