package com.dframework.swing.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import javax.swing.Icon;
import javax.swing.JComponent;

import com.dframework.core.ai.AiAssistant;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.plugin.PluginEnvironment;
import com.dframework.swing.command.Command;
import com.dframework.swing.command.DCommandPalette;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.util.SwingIcons;

/**
 * Finds {@link DPlugin}s and hosts them.
 *
 * <pre>{@code
 * DPluginHost host = new DPluginHost();
 * for (DPlugin plugin : DPluginHost.discover()) {
 *     DPluginPane pane = host.mount(plugin);
 *     cards.add(pane, plugin.id());
 * }
 * // ... on exit
 * host.disposeAll();
 * }</pre>
 *
 * <p>Or let it fill an Outlook bar: {@link #addToOutlookBar} adds each plugin
 * to the group named by its {@link DPlugin#category()}.
 *
 * <p>Discovery, settings, the AI assistant and each plugin's lifecycle are
 * the toolkit-neutral {@link PluginEnvironment} and
 * {@link com.dframework.core.plugin.PluginRuntime}, which the JavaFX host
 * uses too.
 */
public final class DPluginHost {

    private final PluginEnvironment environment;
    private final List<DPluginPane> panes = new ArrayList<>();
    /** How to bring each plugin forward, by id: selecting its Outlook bar item. */
    private final Map<String, Runnable> showers = new HashMap<>();

    /** A host recording to {@link AuditLog#getDefault()}. */
    public DPluginHost() {
        this(AuditLog.getDefault());
    }

    /** A host keeping plugin settings under {@code com/dframework/plugins} in the user's preferences. */
    public DPluginHost(AuditLog auditLog) {
        this.environment = new PluginEnvironment(auditLog);
    }

    /**
     * @param settingsRoot where each plugin's settings node is created (one child per plugin id);
     *                     tests pass a throwaway node so they never touch real settings
     */
    public DPluginHost(AuditLog auditLog, Preferences settingsRoot) {
        this.environment = new PluginEnvironment(auditLog, settingsRoot);
    }

    /** Plugins on the classpath, sorted by category then name. */
    public static List<DPlugin> discover() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        return discover(loader != null ? loader : DPluginHost.class.getClassLoader());
    }

    /**
     * Plugins visible to {@code loader}, sorted by category then name. A plugin
     * that can't be loaded is logged and skipped, so one broken jar can't stop
     * the others.
     */
    public static List<DPlugin> discover(ClassLoader loader) {
        return PluginEnvironment.discover(ServiceLoader.load(DPlugin.class, loader));
    }

    /** Creates a pane hosting {@code plugin}. Its view is created when the pane is first shown. */
    public DPluginPane mount(DPlugin plugin) {
        PluginEnvironment.validateId(plugin.id());
        DPluginPane pane = new DPluginPane(plugin, Context::new);
        panes.add(pane);
        return pane;
    }

    /**
     * Sets the AI assistant offered to plugins, replacing the one found on the
     * classpath; {@code null} offers none.
     */
    public void setAiAssistant(AiAssistant assistant) {
        environment.setAi(assistant);
    }

    /** The AI assistant offered to plugins, if any. */
    public Optional<AiAssistant> getAiAssistant() {
        return environment.ai();
    }

    /** Every pane this host has mounted. */
    public List<DPluginPane> getPanes() {
        return Collections.unmodifiableList(panes);
    }

    /**
     * Mounts each plugin and adds it to {@code bar}, in the group named by its
     * category (created if missing). Choosing the item calls {@code show} with
     * the plugin's pane, typically to switch a card layout to it.
     *
     * @return the panes, in the order given
     */
    public List<DPluginPane> addToOutlookBar(DOutlookBar bar, List<DPlugin> plugins, Consumer<DPluginPane> show) {
        Map<String, DOutlookBar.Group> groups = new LinkedHashMap<>();
        bar.getGroups().forEach(g -> groups.put(g.getTitle(), g));
        List<DPluginPane> mounted = new ArrayList<>();
        for (DPlugin plugin : plugins) {
            DPluginPane pane = mount(plugin);
            DOutlookBar.Group group = groups.computeIfAbsent(plugin.category(), bar::addGroup);
            DOutlookBar.Item item = group.addItem(plugin.name(), barIcon(plugin), e -> show.accept(pane));
            item.setPaletteIcon(paletteIcon(plugin));
            showers.put(plugin.id(), () -> bar.setSelectedItem(item));
            // Follow the icon set and the theme (flat icons have light and dark versions).
            SwingIcons.onChange(() -> {
                item.setIcon(barIcon(plugin));
                item.setPaletteIcon(paletteIcon(plugin));
            });
            mounted.add(pane);
        }
        return mounted;
    }

    /**
     * Whether {@link #open} can show the plugin with this id: it was added to
     * an Outlook bar by {@link #addToOutlookBar}.
     */
    public boolean canOpen(String pluginId) {
        return showers.containsKey(pluginId) && pane(pluginId).isPresent();
    }

    /**
     * Brings a plugin forward, as if its Outlook bar item were clicked, and
     * passes it {@code request} ({@link com.dframework.core.plugin.Plugin#onRequest}).
     * Plugins reach this through {@link PluginContext#open}.
     *
     * @return false if the plugin can't be opened, failed to start or didn't understand
     */
    public boolean open(String pluginId, Map<String, String> request) {
        Runnable shower = showers.get(pluginId);
        Optional<DPluginPane> pane = pane(pluginId);
        if (shower == null || pane.isEmpty()) {
            return false;
        }
        shower.run();
        return pane.get().request(request);
    }

    private Optional<DPluginPane> pane(String pluginId) {
        return panes.stream().filter(p -> p.getPlugin().id().equals(pluginId)).findFirst();
    }

    /** The plugin's Outlook bar icon in the application's icon set. */
    static Icon barIcon(DPlugin plugin) {
        return SwingIcons.forPlugin(plugin, DIcons.barIconSize(DIcons.iconSet()), plugin.icon());
    }

    /** The plugin's 16-pixel flat icon for the command palette, or {@code null} to shrink the bar's. */
    static Icon paletteIcon(DPlugin plugin) {
        String id = plugin.iconId();
        return id == null ? null : SwingIcons.small(id, 16).orElse(null);
    }

    /** Shuts every started plugin down, e.g. when the application exits. */
    public void disposeAll() {
        panes.forEach(DPluginPane::dispose);
    }

    /** The context handed to each plugin. */
    private final class Context implements PluginContext {

        private final DPlugin plugin;
        private final DPluginPane pane;

        Context(DPlugin plugin, DPluginPane pane) {
            this.plugin = plugin;
            this.pane = pane;
        }

        @Override
        public DPlugin plugin() {
            return plugin;
        }

        @Override
        public JComponent component() {
            return pane;
        }

        @Override
        public AuditLog auditLog() {
            return environment.auditLog();
        }

        @Override
        public Preferences preferences() {
            return environment.preferencesFor(plugin);
        }

        @Override
        public void addCommand(Command command) {
            DCommandPalette.of(pane).ifPresent(palette -> palette.addCommand(command));
        }

        @Override
        public Optional<AiAssistant> ai() {
            return environment.ai();
        }

        @Override
        public boolean canOpen(String pluginId) {
            return DPluginHost.this.canOpen(pluginId);
        }

        @Override
        public boolean open(String pluginId, Map<String, String> request) {
            return DPluginHost.this.open(pluginId, request);
        }
    }
}
