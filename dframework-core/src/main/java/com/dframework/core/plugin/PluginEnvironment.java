package com.dframework.core.plugin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.prefs.Preferences;

import com.dframework.core.ai.AiAssistant;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.ConfiguredPreferences;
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
            Comparator.comparing(Plugin::category).thenComparingInt(Plugin::order)
                    .thenComparing(Plugin::name, String.CASE_INSENSITIVE_ORDER);

    private static final String OFF = "off";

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

    /**
     * The settings for one of an applet's plugins: what's saved under the item's own name, so the same plugin can be
     * there twice, with the file's values in front.
     */
    public Preferences preferencesFor(AppletConfig.Item item) {
        return new ConfiguredPreferences(settingsRoot.node(item.instance()), item.settings());
    }

    /** Whether the plugin with this id is on. They all are until someone turns one off. */
    public boolean isOn(String id) {
        return !settingsRoot.get(id, "").equals(OFF);
    }

    /** Saves whether a plugin is on: under its id beside the plugins' own settings, so clearing those doesn't turn it on. */
    void setOn(String id, boolean on) {
        if (on) {
            settingsRoot.remove(id);
        } else {
            settingsRoot.put(id, OFF);
        }
    }

    /**
     * Checks that each installed plugin in {@code applet} understands the settings the file gives it. A plugin that
     * isn't installed is left for the host to show as missing.
     *
     * @throws AppletException saying which it doesn't
     */
    static void check(AppletConfig applet, List<? extends Plugin> installed) throws AppletException {
        for (AppletConfig.Item item : applet.items()) {
            List<String> problems = settingProblems(item, installed);
            if (!problems.isEmpty()) {
                throw new AppletException(applet.name() + ": " + problems.get(0));
            }
        }
    }

    /**
     * What's wrong with the settings {@code item} gives its plugin, in plain words: every problem, in the order the
     * file gives the settings, each naming the setting, such as {@code "limit.seconds" in com.dframework.os, disks:
     * it should be a whole number.} Empty if they're all right, or if the plugin isn't installed. It goes by the
     * plugin's own {@link Plugin#settingProblem}, as an applet starting does. The Meta Creator uses it to check before
     * saving.
     */
    public static List<String> settingProblems(AppletConfig.Item item, List<? extends Plugin> installed) {
        List<String> problems = new ArrayList<>();
        Optional<? extends Plugin> plugin = installed.stream().filter(each -> each.id().equals(item.plugin())).findFirst();
        if (plugin.isPresent()) {
            for (Map.Entry<String, Object> setting : item.settings().values().entrySet()) {
                plugin.get().settingProblem(setting.getKey(), setting.getValue()).ifPresent(problem -> problems.add(
                        "\"" + setting.getKey() + "\" in " + item.plugin() + ", " + item.with() + ": " + problem));
            }
        }
        return problems;
    }

    /**
     * The plugin for each of an applet's items, in order, or empty where it isn't installed. The same plugin twice
     * gets two instances, since each is one running copy.
     *
     * @param discover finds the installed plugins, with new instances each time
     * @throws AppletException if a plugin doesn't understand its settings
     */
    public static <P extends Plugin> List<Optional<P>> pluginsFor(AppletConfig applet, Supplier<List<P>> discover)
            throws AppletException {
        List<P> unused = new ArrayList<>(discover.get());
        check(applet, unused);
        List<Optional<P>> found = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (AppletConfig.Item item : applet.items()) {
            if (!seen.add(item.plugin())) {
                unused.addAll(discover.get());
            }
            Optional<P> plugin = unused.stream().filter(each -> each.id().equals(item.plugin())).findFirst();
            plugin.ifPresent(unused::remove);
            found.add(plugin);
        }
        return found;
    }

    /** What to show in place of a plugin an applet uses that isn't installed. */
    public static String missing(AppletConfig.Item item) {
        return "This application uses a plugin that isn't installed: " + item.plugin()
                + "\n\nAdd its jar beside the others and start again. The rest of the application is unaffected.";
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
        return discover(loader, problem -> { });
    }

    /**
     * The same, telling {@code skipped} about each plugin that couldn't be loaded, in a line.
     */
    public static <P extends Plugin> List<P> discover(ServiceLoader<P> loader, Consumer<String> skipped) {
        List<P> found = new ArrayList<>();
        loader.stream().forEach(provider -> {
            try {
                P plugin = provider.get();
                validateId(plugin.id());
                found.add(plugin);
            } catch (ServiceConfigurationError | RuntimeException | LinkageError e) {
                LOG.log(System.Logger.Level.ERROR, "Skipping plugin " + provider.type().getName(), e);
                skipped.accept(provider.type().getName() + ": " + (e.getCause() == null ? e : e.getCause()));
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
