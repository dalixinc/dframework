package com.dframework.core.plugin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.prefs.Preferences;

import com.dframework.core.ai.AiAssistant;
import com.dframework.core.audit.AuditLog;

/**
 * The part of a plugin host that doesn't depend on a toolkit: where audit
 * records go, where settings are kept, which AI assistant is offered, and how
 * plugins are found. The Swing and JavaFX hosts each own one.
 */
public final class PluginEnvironment {

    /** Where plugin settings live by default: one child node per plugin id. */
    public static final String DEFAULT_SETTINGS_NODE = "com/dframework/plugins";

    /** Sorts plugins as hosts list them: by category, then by name ignoring case. */
    public static final Comparator<Plugin> ORDER =
            Comparator.comparing(Plugin::category).thenComparing(Plugin::name, String.CASE_INSENSITIVE_ORDER);

    private static final System.Logger LOG = System.getLogger(PluginEnvironment.class.getName());

    private final AuditLog auditLog;
    private final Preferences settingsRoot;
    private Optional<AiAssistant> ai = AiAssistant.discover();

    /**
     * @param settingsRoot where each plugin's settings node is created (one child per plugin id);
     *                     tests pass a throwaway node so they never touch real settings
     */
    public PluginEnvironment(AuditLog auditLog, Preferences settingsRoot) {
        this.auditLog = Objects.requireNonNull(auditLog, "auditLog");
        this.settingsRoot = Objects.requireNonNull(settingsRoot, "settingsRoot");
    }

    /** Records to {@code auditLog} and keeps settings under {@value #DEFAULT_SETTINGS_NODE}. */
    public PluginEnvironment(AuditLog auditLog) {
        this(auditLog, Preferences.userRoot().node(DEFAULT_SETTINGS_NODE));
    }

    public AuditLog auditLog() {
        return auditLog;
    }

    /** The settings node for {@code plugin}, created on first use. */
    public Preferences preferencesFor(Plugin plugin) {
        return settingsRoot.node(plugin.id());
    }

    /** The AI assistant offered to plugins, if any. */
    public Optional<AiAssistant> ai() {
        return ai;
    }

    /** Replaces the assistant found on the classpath; {@code null} offers none. */
    public void setAi(AiAssistant assistant) {
        this.ai = Optional.ofNullable(assistant);
    }

    /**
     * The plugins {@code loader} finds, sorted by {@link #ORDER}. A plugin that
     * can't be loaded, or has an invalid id, is logged and skipped, so one
     * broken jar can't stop the others.
     *
     * <p>The caller creates the loader, because under the module system only
     * a module that declares {@code uses} for a service may load it.
     */
    public static <P extends Plugin> List<P> discover(ServiceLoader<P> loader) {
        List<P> found = new ArrayList<>();
        loader.stream().forEach(provider -> {
            try {
                P plugin = provider.get();
                validateId(plugin.id());
                found.add(plugin);
            } catch (ServiceConfigurationError | RuntimeException | LinkageError e) {
                LOG.log(System.Logger.Level.ERROR, "Skipping plugin " + provider.type().getName(), e);
            }
        });
        found.sort(ORDER);
        return found;
    }

    /**
     * Checks that {@code id} can name a settings node: 1 to 80 characters,
     * without {@code /}.
     *
     * @throws IllegalArgumentException if it can't
     */
    public static void validateId(String id) {
        if (id == null || id.isBlank() || id.contains("/") || id.length() > Preferences.MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Plugin id must be 1-80 characters without '/': " + id);
        }
    }
}
