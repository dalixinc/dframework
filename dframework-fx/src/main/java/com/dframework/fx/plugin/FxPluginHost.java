package com.dframework.fx.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.prefs.Preferences;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Pane;
import javafx.scene.image.Image;

import com.dframework.core.ai.AiAssistant;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.PluginConfig;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconColour;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.core.plugin.InstalledPlugins;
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
    /** The plugins on an Outlook bar, by id, or by {@link AppletConfig.Item#instance} in an applet. */
    private final Map<String, Shown> shown = new LinkedHashMap<>();
    /** Those {@link #addInstalled} found, or {@code null}. */
    private InstalledPlugins<FxPlugin, FxPluginPane> installed;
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

    /** Plugins on the module path or class path, and those {@link FxPluginSource}s there give, sorted by category then name. */
    public static List<FxPlugin> discover() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        return discover(loader != null ? loader : FxPluginHost.class.getClassLoader());
    }

    /**
     * Plugins visible to {@code loader}, sorted by category then name. A plugin
     * that can't be loaded is logged and skipped.
     */
    public static List<FxPlugin> discover(ClassLoader loader) {
        return discover(loader, problem -> { });
    }

    /**
     * The plugins {@code loader} finds, then those its {@link FxPluginSource}s give, sorted together. A source that
     * fails is skipped as a plugin would be, and so is a plugin it gives with an id that can't name settings.
     */
    static List<FxPlugin> discover(ClassLoader loader, Consumer<String> skipped) {
        List<FxPlugin> found = new ArrayList<>(PluginEnvironment.discover(ServiceLoader.load(FxPlugin.class, loader), skipped));
        ServiceLoader.load(FxPluginSource.class, loader).stream().forEach(provider -> {
            try {
                for (FxPlugin plugin : provider.get().plugins(skipped)) {
                    try {
                        PluginEnvironment.validateId(plugin.id());
                        found.add(plugin);
                    } catch (IllegalArgumentException e) {
                        skipped.accept(plugin.name() + ": " + e.getMessage());
                    }
                }
            } catch (ServiceConfigurationError | RuntimeException | LinkageError e) {
                System.getLogger(FxPluginHost.class.getName()).log(System.Logger.Level.ERROR,
                        "Skipping plugin source " + provider.type().getName(), e);
                skipped.accept(provider.type().getName() + ": " + (e.getCause() == null ? e : e.getCause()));
            }
        });
        found.sort(PluginEnvironment.ORDER);
        return found;
    }

    /** Creates a pane hosting {@code plugin}. Its view is created when the pane is first shown. */
    public FxPluginPane mount(FxPlugin plugin) {
        return mount(plugin, null);
    }

    /** @param item where the plugin is in an applet, or {@code null} if there isn't one */
    private FxPluginPane mount(FxPlugin plugin, AppletConfig.Item item) {
        PluginEnvironment.validateId(plugin.id());
        FxPluginPane pane = new FxPluginPane(plugin, nameOf(plugin, item), colourOf(plugin, item), (p, view) -> new Context(p, view, item));
        panes.add(pane);
        return pane;
    }

    /** A missing plugin's warning keeps its own colour, which means something. */
    private static IconColour colourOf(FxPlugin plugin, AppletConfig.Item item) {
        return item == null || plugin instanceof Missing ? IconColour.DEFAULT : item.colour();
    }

    private static String nameOf(FxPlugin plugin, AppletConfig.Item item) {
        return item == null || item.title().isEmpty() ? plugin.name() : item.title();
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
            add(bar, groups.computeIfAbsent(plugin.category(), bar::addGroup), plugin, plugin.name(), IconColour.DEFAULT, plugin.id(), pane, show);
            mounted.add(pane);
        }
        return mounted;
    }

    /**
     * Adds an applet's plugins to {@code bar}, in the groups, in the order and under the names its file gives them,
     * each with its own settings. One that isn't installed is there too, saying so.
     *
     * @param discover finds the installed plugins, usually {@code FxPluginHost::discover}
     * @return the panes, in order
     * @throws AppletException if a plugin doesn't understand the settings the file gives it; nothing is added then
     */
    public List<FxPluginPane> addToOutlookBar(DOutlookBar bar, AppletConfig applet, Supplier<List<FxPlugin>> discover,
            Consumer<FxPluginPane> show) throws AppletException {
        Iterator<Optional<FxPlugin>> plugins = PluginEnvironment.pluginsFor(applet, discover).iterator();
        List<FxPluginPane> mounted = new ArrayList<>();
        for (AppletConfig.Group group : applet.bar()) {
            DOutlookBar.Group added = bar.addGroup(group.title());
            for (AppletConfig.Item item : group.items()) {
                Optional<FxPlugin> found = plugins.next();
                FxPlugin plugin = found.orElseGet(() -> new Missing(item));
                FxPluginPane pane = mount(plugin, item);
                // Not offered to other plugins if it's missing, so they can hide their buttons for it.
                add(bar, added, plugin, nameOf(plugin, item), colourOf(plugin, item), found.isPresent() ? item.instance() : null, pane, show);
                mounted.add(pane);
            }
        }
        return mounted;
    }

    /**
     * Finds every installed plugin and adds it to {@code bar}, as {@link #addToOutlookBar} does, except for any
     * that are turned off. They can be turned on and off from then on through {@link #getInstalled}, which is what a
     * {@link FxPluginManager} does.
     *
     * @param show puts a plugin's pane on screen. A pane it hasn't seen before can come at any time, when a plugin is
     *             turned on, so add it if it isn't there. One that's turned off is taken out of its parent.
     * @throws IllegalStateException if this host has done it already
     */
    public InstalledPlugins<FxPlugin, FxPluginPane> addInstalled(DOutlookBar bar, Consumer<FxPluginPane> show) {
        ClassLoader own = Thread.currentThread().getContextClassLoader();
        ClassLoader loader = own != null ? own : FxPluginHost.class.getClassLoader();
        return addInstalled(bar, skipped -> discover(loader, skipped), show);
    }

    /** @param finder finds the plugins, with new instances each time, and tells what it's given about any it skips */
    InstalledPlugins<FxPlugin, FxPluginPane> addInstalled(DOutlookBar bar, Function<Consumer<String>, List<FxPlugin>> finder,
            Consumer<FxPluginPane> show) {
        if (installed != null) {
            throw new IllegalStateException("The installed plugins have been added already");
        }
        installed = new InstalledPlugins<>(environment, finder, new Places(bar, show));
        return installed;
    }

    /** The plugins {@link #addInstalled} found, for turning them on and off; empty if it hasn't been called. */
    public Optional<InstalledPlugins<FxPlugin, FxPluginPane>> getInstalled() {
        return Optional.ofNullable(installed);
    }

    /** The installed plugins' places on the bar. A place stays, hidden, while its plugin is off. */
    private final class Places implements InstalledPlugins.Screen<FxPlugin, FxPluginPane> {

        private final DOutlookBar bar;
        private final Consumer<FxPluginPane> show;
        private final Map<String, DOutlookBar.Group> groups = new LinkedHashMap<>();
        private final Map<String, DOutlookBar.Item> items = new HashMap<>();

        Places(DOutlookBar bar, Consumer<FxPluginPane> show) {
            this.bar = bar;
            this.show = show;
            bar.getGroups().forEach(group -> groups.put(group.getTitle(), group));
        }

        @Override
        public void add(FxPlugin plugin) {
            DOutlookBar.Item item = item(bar, groups.computeIfAbsent(plugin.category(), bar::addGroup), plugin, plugin.name(),
                    IconColour.DEFAULT, () -> show.accept(shown.get(plugin.id()).pane()));
            item.setVisible(false);
            items.put(plugin.id(), item);
        }

        @Override
        public FxPluginPane open(FxPlugin plugin) {
            FxPluginPane pane = mount(plugin);
            DOutlookBar.Item item = items.get(plugin.id());
            shown.put(plugin.id(), new Shown(pane, () -> bar.setSelectedItem(item)));
            item.setVisible(true);
            return pane;
        }

        @Override
        public void close(FxPlugin plugin, FxPluginPane view) {
            DOutlookBar.Item item = items.get(plugin.id());
            if (bar.getSelectedItem() == item) {
                // Something else has to be on screen: the first thing there is.
                bar.getGroups().stream().flatMap(group -> group.getItems().stream()).filter(each -> each != item).findFirst()
                        .ifPresent(bar::setSelectedItem);
            }
            item.setVisible(false);
            shown.remove(plugin.id());
            panes.remove(view);
            commands.removeIf(command -> command.pluginId().equals(plugin.id()));
            view.dispose();
            if (view.getParent() instanceof Pane parent) {
                parent.getChildren().remove(view);
            }
        }

        @Override
        public boolean isStarted(FxPluginPane view) {
            return view.isStarted();
        }

        @Override
        public Optional<Throwable> failure(FxPluginPane view) {
            return view.getFailure();
        }
    }

    /** @param instance what {@link #open} finds it by, or {@code null} if it can't be */
    private void add(DOutlookBar bar, DOutlookBar.Group group, FxPlugin plugin, String name, IconColour colour, String instance,
            FxPluginPane pane, Consumer<FxPluginPane> show) {
        DOutlookBar.Item item = item(bar, group, plugin, name, colour, () -> show.accept(pane));
        if (instance != null) {
            shown.putIfAbsent(instance, new Shown(pane, () -> bar.setSelectedItem(item)));
        }
    }

    private static DOutlookBar.Item item(DOutlookBar bar, DOutlookBar.Group group, FxPlugin plugin, String name, IconColour colour,
            Runnable show) {
        DOutlookBar.Item item = group.addItem(name, barIcon(plugin, bar, colour), show);
        item.setPaletteIcon(paletteIcon(plugin, colour));
        // Follow the icon set and the theme (flat icons have light and dark versions).
        FxIcons.onChange(() -> {
            item.setIcon(barIcon(plugin, bar, colour));
            item.setPaletteIcon(paletteIcon(plugin, colour));
        });
        return item;
    }

    /** Stands in for a plugin an applet uses that isn't installed. */
    private record Missing(AppletConfig.Item item) implements FxPlugin {

        @Override
        public String id() {
            return item.plugin();
        }

        @Override
        public String name() {
            return item.plugin();
        }

        @Override
        public String iconId() {
            return "warning";
        }

        @Override
        public Node createView(FxPluginContext context) {
            TextArea text = new TextArea(PluginEnvironment.missing(item));
            text.setEditable(false);
            text.setWrapText(true);
            return text;
        }
    }

    /**
     * Whether {@link #open} can show the plugin with this id: it was added to
     * an Outlook bar by {@link #addToOutlookBar}.
     */
    public boolean canOpen(String pluginId) {
        return find(pluginId).isPresent();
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
        Optional<Shown> found = find(pluginId);
        found.ifPresent(plugin -> plugin.select().run());
        return found.map(plugin -> plugin.pane().request(request)).orElse(false);
    }

    /** A plugin on an Outlook bar, and how to bring it forward: selecting its item. */
    private record Shown(FxPluginPane pane, Runnable select) {
    }

    /** By its exact name, or else the first of that plugin on the bar, whichever settings it has. */
    private Optional<Shown> find(String pluginId) {
        return Optional.ofNullable(shown.get(pluginId)).or(() -> shown.values().stream()
                .filter(each -> each.pane().getPlugin().id().equals(pluginId)).findFirst());
    }

    /** The plugin's Outlook bar icon in the application's icon set, for the bar's icon size. */
    static Image barIcon(FxPlugin plugin, DOutlookBar bar, IconColour colour) {
        return FxIcons.forPlugin(plugin, (int) Math.round(Math.max(bar.getIconSize(), DIcons.barIconSize(DIcons.iconSet()))), colour);
    }

    /** The plugin's 16-pixel flat icon for the command palette, or {@code null} to shrink the bar's. */
    static Image paletteIcon(FxPlugin plugin, IconColour colour) {
        String id = plugin.iconId();
        return id == null ? null : FxIcons.small(id, 16, colour).orElse(null);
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
        /** Where it is in an applet, or {@code null} if there isn't one. */
        private final AppletConfig.Item item;

        Context(FxPlugin plugin, FxPluginPane pane, AppletConfig.Item item) {
            this.plugin = plugin;
            this.pane = pane;
            this.item = item;
        }

        /** In a palette, commands go under what the applet calls the plugin, so two of the same can be told apart. */
        private String category(String category) {
            return plugin.name().equals(category) ? nameOf(plugin, item) : category;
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
            return item == null ? environment.preferencesFor(plugin) : environment.preferencesFor(item);
        }

        @Override
        public Optional<PluginConfig.Value> configured(String setting) {
            return item == null ? Optional.empty() : item.settings().value(setting);
        }

        @Override
        public void addCommand(String category, String name, Runnable action) {
            commands.add(new PluginCommand(plugin.id(), category(category), name, action));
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

        @Override
        public void findNewPlugins() {
            if (installed != null) {
                installed.findNew();
            }
        }
    }
}
