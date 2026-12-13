package com.dframework.fx.plugin;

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

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.image.Image;

import com.dframework.core.ai.AiAssistant;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.core.plugin.PluginEnvironment;
import com.dframework.fx.FxIcons;
import com.dframework.fx.nav.DOutlookBar;

/**
 * Finds {@link FxPlugin}s and hosts them: the JavaFX twin of Swing's
 * {@code DPluginHost}, built on the same toolkit-neutral
 * {@link PluginEnvironment}, so plugins see the same audit log, the same
 * settings and the same AI assistant in either toolkit.
 *
 * <pre>{@code
 * FxPluginHost host = new FxPluginHost();
 * for (FxPlugin plugin : FxPluginHost.discover()) {
 *     FxPluginPane pane = host.mount(plugin);
 *     cards.getChildren().add(pane);
 * }
 * // ... on exit
 * host.disposeAll();
 * }</pre>
 *
 * <p>Commands that plugins offer collect in {@link #getCommands()}, ready for
 * a command palette.
 */
public final class FxPluginHost {

    private final PluginEnvironment environment;
    private final List<FxPluginPane> panes = new ArrayList<>();
    /** How to bring each plugin forward, by id: selecting its Outlook bar item. */
    private final Map<String, Runnable> showers = new HashMap<>();
    private final ObservableList<PluginCommand> commands = FXCollections.observableArrayList();

    /** A host recording to {@link AuditLog#getDefault()}. */
    public FxPluginHost() {
        this(AuditLog.getDefault());
    }

    /** A host keeping plugin settings in the same place as the Swing host. */
    public FxPluginHost(AuditLog auditLog) {
        this.environment = new PluginEnvironment(auditLog);
    }

    /**
     * @param settingsRoot where each plugin's settings node is created (one child per plugin id);
     *                     tests pass a throwaway node so they never touch real settings
     */
    public FxPluginHost(AuditLog auditLog, Preferences settingsRoot) {
        this.environment = new PluginEnvironment(auditLog, settingsRoot);
    }

    /** Plugins on the module path or class path, sorted by category then name. */
    public static List<FxPlugin> discover() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        return discover(loader != null ? loader : FxPluginHost.class.getClassLoader());
    }

    /**
     * Plugins visible to {@code loader}, sorted by category then name. A plugin
     * that can't be loaded is logged and skipped.
     */
    public static List<FxPlugin> discover(ClassLoader loader) {
        return PluginEnvironment.discover(ServiceLoader.load(FxPlugin.class, loader));
    }

    /** Creates a pane hosting {@code plugin}. Its view is created when the pane is first shown. */
    public FxPluginPane mount(FxPlugin plugin) {
        PluginEnvironment.validateId(plugin.id());
        FxPluginPane pane = new FxPluginPane(plugin, Context::new);
        panes.add(pane);
        return pane;
    }

    /** Sets the AI assistant offered to plugins; {@code null} offers none. */
    public void setAiAssistant(AiAssistant assistant) {
        environment.setAi(assistant);
    }

    /** The AI assistant offered to plugins, if any. */
    public Optional<AiAssistant> getAiAssistant() {
        return environment.ai();
    }

    /**
     * Mounts each plugin and adds it to {@code bar}, in the group named by its
     * {@link FxPlugin#category()} (created if needed), with its icon.
     * Selecting the item calls {@code show} with the plugin's pane, which the
     * application puts in its main area.
     *
     * @return the mounted panes, in order
     */
    public List<FxPluginPane> addToOutlookBar(DOutlookBar bar, List<FxPlugin> plugins, Consumer<FxPluginPane> show) {
        Map<String, DOutlookBar.Group> groups = new LinkedHashMap<>();
        bar.getGroups().forEach(g -> groups.put(g.getTitle(), g));
        List<FxPluginPane> mounted = new ArrayList<>();
        for (FxPlugin plugin : plugins) {
            FxPluginPane pane = mount(plugin);
            DOutlookBar.Group group = groups.computeIfAbsent(plugin.category(), bar::addGroup);
            DOutlookBar.Item item = group.addItem(plugin.name(), barIcon(plugin, bar), () -> show.accept(pane));
            item.setPaletteIcon(paletteIcon(plugin));
            showers.put(plugin.id(), () -> bar.setSelectedItem(item));
            // Follow the icon set and the theme (flat icons have light and dark versions).
            FxIcons.onChange(() -> {
                item.setIcon(barIcon(plugin, bar));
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
     * Plugins reach this through {@link FxPluginContext#open}. Call it on the
     * JavaFX Application Thread.
     *
     * @return false if the plugin can't be opened, failed to start or didn't understand
     */
    public boolean open(String pluginId, Map<String, String> request) {
        Runnable shower = showers.get(pluginId);
        Optional<FxPluginPane> pane = pane(pluginId);
        if (shower == null || pane.isEmpty()) {
            return false;
        }
        shower.run();
        return pane.get().request(request);
    }

    private Optional<FxPluginPane> pane(String pluginId) {
        return panes.stream().filter(p -> p.getPlugin().id().equals(pluginId)).findFirst();
    }

    /** The plugin's Outlook bar icon in the application's icon set, for the bar's icon size. */
    static Image barIcon(FxPlugin plugin, DOutlookBar bar) {
        return FxIcons.forPlugin(plugin, (int) Math.round(Math.max(bar.getIconSize(), DIcons.barIconSize(DIcons.iconSet()))));
    }

    /** The plugin's 16-pixel flat icon for the command palette, or {@code null} to shrink the bar's. */
    static Image paletteIcon(FxPlugin plugin) {
        String id = plugin.iconId();
        return id == null ? null : FxIcons.small(id, 16).orElse(null);
    }

    /** Every pane this host has mounted. */
    public List<FxPluginPane> getPanes() {
        return Collections.unmodifiableList(panes);
    }

    /** The commands plugins have offered, in the order offered. */
    public ObservableList<PluginCommand> getCommands() {
        return FXCollections.unmodifiableObservableList(commands);
    }

    /** Shuts every started plugin down, e.g. when the application exits. */
    public void disposeAll() {
        panes.forEach(FxPluginPane::dispose);
    }

    /** The context handed to each plugin. */
    private final class Context implements FxPluginContext {

        private final FxPlugin plugin;
        private final FxPluginPane pane;

        Context(FxPlugin plugin, FxPluginPane pane) {
            this.plugin = plugin;
            this.pane = pane;
        }

        @Override
        public FxPlugin plugin() {
            return plugin;
        }

        @Override
        public Node node() {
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
        public void addCommand(String category, String name, Runnable action) {
            commands.add(new PluginCommand(plugin.id(), category, name, action));
        }

        @Override
        public Optional<AiAssistant> ai() {
            return environment.ai();
        }

        @Override
        public boolean canOpen(String pluginId) {
            return FxPluginHost.this.canOpen(pluginId);
        }

        @Override
        public boolean open(String pluginId, Map<String, String> request) {
            return FxPluginHost.this.open(pluginId, request);
        }
    }
}
