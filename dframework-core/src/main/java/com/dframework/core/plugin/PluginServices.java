package com.dframework.core.plugin;

import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;

import com.dframework.core.ai.AiAssistant;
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
     * Offers a command to the window's command palette, if it has one, e.g.
     * {@code addCommand("DNS Dig", "Run Lookup", view::run)}.
     */
    void addCommand(String category, String name, Runnable action);

    /**
     * The AI assistant the host offers, if any (for example, Claude, when the
     * {@code dframework-ai} module is on the classpath).
     */
    default Optional<AiAssistant> ai() {
        return Optional.empty();
    }
}
