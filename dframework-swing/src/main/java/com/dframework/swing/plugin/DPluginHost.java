package com.dframework.swing.plugin;

import java.awt.Container;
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

import javax.swing.Icon;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JTextArea;

import com.dframework.core.ai.AiAssistant;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.PluginConfig;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconColour;
import com.dframework.core.plugin.InstalledPlugins;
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
    /** The plugins on an Outlook bar, by id, or by {@link AppletConfig.Item#instance} in an applet. */
    private final Map<String, Shown> shown = new LinkedHashMap<>();
    /** How to take back the commands each plugin gave the palette, for when it's turned off. */
    private final Map<DPluginPane, List<Runnable>> withdrawals = new HashMap<>();
    /** Those {@link #addInstalled} found, or {@code null}. */
    private InstalledPlugins<DPlugin, DPluginPane> installed;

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

    /** Plugins on the classpath, and those {@link DPluginSource}s there give, sorted by category then name. */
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
        return discover(loader, problem -> { });
    }

    /**
     * The plugins {@code loader} finds, then those its {@link DPluginSource}s give, sorted together. A source that
     * fails is skipped as a plugin would be, and so is a plugin it gives with an id that can't name settings.
     */
    static List<DPlugin> discover(ClassLoader loader, Consumer<String> skipped) {
        List<DPlugin> found = new ArrayList<>(PluginEnvironment.discover(ServiceLoader.load(DPlugin.class, loader), skipped));
        ServiceLoader.load(DPluginSource.class, loader).stream().forEach(provider -> {
            try {
                for (DPlugin plugin : provider.get().plugins(skipped)) {
                    try {
                        PluginEnvironment.validateId(plugin.id());
                        found.add(plugin);
                    } catch (IllegalArgumentException e) {
                        skipped.accept(plugin.name() + ": " + e.getMessage());
                    }
                }
            } catch (ServiceConfigurationError | RuntimeException | LinkageError e) {
                System.getLogger(DPluginHost.class.getName()).log(System.Logger.Level.ERROR,
                        "Skipping plugin source " + provider.type().getName(), e);
                skipped.accept(provider.type().getName() + ": " + (e.getCause() == null ? e : e.getCause()));
            }
        });
        found.sort(PluginEnvironment.ORDER);
        return found;
    }

    /** Creates a pane hosting {@code plugin}. Its view is created when the pane is first shown. */
    public DPluginPane mount(DPlugin plugin) {
        return mount(plugin, null);
    }

    /** @param item where the plugin is in an applet, or {@code null} if there isn't one */
    private DPluginPane mount(DPlugin plugin, AppletConfig.Item item) {
        PluginEnvironment.validateId(plugin.id());
        DPluginPane pane = new DPluginPane(plugin, nameOf(plugin, item), colourOf(plugin, item), (p, view) -> new Context(p, view, item));
        panes.add(pane);
        return pane;
    }

    /** A missing plugin's warning keeps its own colour, which means something. */
    private static IconColour colourOf(DPlugin plugin, AppletConfig.Item item) {
        return item == null || plugin instanceof Missing ? IconColour.DEFAULT : item.colour();
    }

    private static String nameOf(DPlugin plugin, AppletConfig.Item item) {
        return item == null || item.title().isEmpty() ? plugin.name() : item.title();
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
            add(bar, groups.computeIfAbsent(plugin.category(), bar::addGroup), plugin, plugin.name(), IconColour.DEFAULT, plugin.id(), pane, show);
            mounted.add(pane);
        }
        return mounted;
    }

    /**
     * Adds an applet's plugins to {@code bar}, in the groups, in the order and under the names its file gives them,
     * each with its own settings. One that isn't installed is there too, saying so.
     *
     * @param discover finds the installed plugins, usually {@code DPluginHost::discover}
     * @return the panes, in order
     * @throws AppletException if a plugin doesn't understand the settings the file gives it; nothing is added then
     */
    public List<DPluginPane> addToOutlookBar(DOutlookBar bar, AppletConfig applet, Supplier<List<DPlugin>> discover,
            Consumer<DPluginPane> show) throws AppletException {
        Iterator<Optional<DPlugin>> plugins = PluginEnvironment.pluginsFor(applet, discover).iterator();
        List<DPluginPane> mounted = new ArrayList<>();
        for (AppletConfig.Group group : applet.bar()) {
            DOutlookBar.Group added = bar.addGroup(group.title());
            for (AppletConfig.Item item : group.items()) {
                Optional<DPlugin> found = plugins.next();
                DPlugin plugin = found.orElseGet(() -> new Missing(item));
                DPluginPane pane = mount(plugin, item);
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
     * {@link DPluginManager} does.
     *
     * @param show puts a plugin's pane on screen. A pane it hasn't seen before can come at any time, when a plugin is
     *             turned on, so add it if it isn't there. One that's turned off is taken out of its parent.
     * @throws IllegalStateException if this host has done it already
     */
    public InstalledPlugins<DPlugin, DPluginPane> addInstalled(DOutlookBar bar, Consumer<DPluginPane> show) {
        ClassLoader own = Thread.currentThread().getContextClassLoader();
        ClassLoader loader = own != null ? own : DPluginHost.class.getClassLoader();
        return addInstalled(bar, skipped -> discover(loader, skipped), show);
    }

    /** @param finder finds the plugins, with new instances each time, and tells what it's given about any it skips */
    InstalledPlugins<DPlugin, DPluginPane> addInstalled(DOutlookBar bar, Function<Consumer<String>, List<DPlugin>> finder,
            Consumer<DPluginPane> show) {
        if (installed != null) {
            throw new IllegalStateException("The installed plugins have been added already");
        }
        installed = new InstalledPlugins<>(environment, finder, new Places(bar, show));
        return installed;
    }

    /** The plugins {@link #addInstalled} found, for turning them on and off; empty if it hasn't been called. */
    public Optional<InstalledPlugins<DPlugin, DPluginPane>> getInstalled() {
        return Optional.ofNullable(installed);
    }

    /** The installed plugins' places on the bar. A place stays, hidden, while its plugin is off. */
    private final class Places implements InstalledPlugins.Screen<DPlugin, DPluginPane> {

        private final DOutlookBar bar;
        private final Consumer<DPluginPane> show;
        private final Map<String, DOutlookBar.Group> groups = new LinkedHashMap<>();
        private final Map<String, DOutlookBar.Item> items = new HashMap<>();

        Places(DOutlookBar bar, Consumer<DPluginPane> show) {
            this.bar = bar;
            this.show = show;
            bar.getGroups().forEach(group -> groups.put(group.getTitle(), group));
        }

        @Override
        public void add(DPlugin plugin) {
            DOutlookBar.Item item = item(bar, groups.computeIfAbsent(plugin.category(), bar::addGroup), plugin, plugin.name(),
                    IconColour.DEFAULT, () -> show.accept(shown.get(plugin.id()).pane()));
            item.setVisible(false);
            items.put(plugin.id(), item);
        }

        @Override
        public DPluginPane open(DPlugin plugin) {
            DPluginPane pane = mount(plugin);
            DOutlookBar.Item item = items.get(plugin.id());
            shown.put(plugin.id(), new Shown(pane, () -> bar.setSelectedItem(item)));
            item.setVisible(true);
            return pane;
        }

        @Override
        public void close(DPlugin plugin, DPluginPane view) {
            DOutlookBar.Item item = items.get(plugin.id());
            if (bar.getSelectedItem().orElse(null) == item) {
                // Something else has to be on screen: the first thing there is.
                bar.getGroups().stream().flatMap(group -> group.getItems().stream()).filter(each -> each != item).findFirst()
                        .ifPresent(bar::setSelectedItem);
            }
            item.setVisible(false);
            shown.remove(plugin.id());
            panes.remove(view);
            withdraw(view);
            view.dispose();
            Container parent = view.getParent();
            if (parent != null) {
                parent.remove(view);
                parent.repaint();
            }
        }

        @Override
        public boolean isStarted(DPluginPane view) {
            return view.isStarted();
        }

        @Override
        public Optional<Throwable> failure(DPluginPane view) {
            return view.getFailure();
        }
    }

    /** @param instance what {@link #open} finds it by, or {@code null} if it can't be */
    private void add(DOutlookBar bar, DOutlookBar.Group group, DPlugin plugin, String name, IconColour colour, String instance,
            DPluginPane pane, Consumer<DPluginPane> show) {
        DOutlookBar.Item item = item(bar, group, plugin, name, colour, () -> show.accept(pane));
        if (instance != null) {
            shown.putIfAbsent(instance, new Shown(pane, () -> bar.setSelectedItem(item)));
        }
    }

    private static DOutlookBar.Item item(DOutlookBar bar, DOutlookBar.Group group, DPlugin plugin, String name, IconColour colour,
            Runnable show) {
        DOutlookBar.Item item = group.addItem(name, barIcon(plugin, colour), e -> show.run());
        item.setPaletteIcon(paletteIcon(plugin, colour));
        // Follow the icon set and the theme (flat icons have light and dark versions).
        SwingIcons.onChange(() -> {
            item.setIcon(barIcon(plugin, colour));
            item.setPaletteIcon(paletteIcon(plugin, colour));
        });
        return item;
    }

    private void withdraw(DPluginPane pane) {
        List<Runnable> commands = withdrawals.remove(pane);
        if (commands != null) {
            commands.forEach(Runnable::run);
        }
    }

    /** Stands in for a plugin an applet uses that isn't installed. */
    private record Missing(AppletConfig.Item item) implements DPlugin {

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
        public JComponent createView(PluginContext context) {
            JTextArea text = new JTextArea(PluginEnvironment.missing(item));
            text.setEditable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            text.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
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
     * Plugins reach this through {@link PluginContext#open}.
     *
     * @return false if the plugin can't be opened, failed to start or didn't understand
     */
    public boolean open(String pluginId, Map<String, String> request) {
        Optional<Shown> found = find(pluginId);
        found.ifPresent(plugin -> plugin.select().run());
        return found.map(plugin -> plugin.pane().request(request)).orElse(false);
    }

    /** A plugin on an Outlook bar, and how to bring it forward: selecting its item. */
    private record Shown(DPluginPane pane, Runnable select) {
    }

    /** By its exact name, or else the first of that plugin on the bar, whichever settings it has. */
    private Optional<Shown> find(String pluginId) {
        return Optional.ofNullable(shown.get(pluginId)).or(() -> shown.values().stream()
                .filter(each -> each.pane().getPlugin().id().equals(pluginId)).findFirst());
    }

    /** The plugin's Outlook bar icon in the application's icon set. */
    static Icon barIcon(DPlugin plugin, IconColour colour) {
        return SwingIcons.forPlugin(plugin, DIcons.barIconSize(DIcons.iconSet()), plugin.icon(), colour);
    }

    /** The plugin's 16-pixel flat icon for the command palette, or {@code null} to shrink the bar's. */
    static Icon paletteIcon(DPlugin plugin, IconColour colour) {
        String id = plugin.iconId();
        return id == null ? null : SwingIcons.small(id, 16, colour).orElse(null);
    }

    /** Shuts every started plugin down, e.g. when the application exits. */
    public void disposeAll() {
        panes.forEach(DPluginPane::dispose);
    }

    /** The context handed to each plugin. */
    private final class Context implements PluginContext {

        private final DPlugin plugin;
        private final DPluginPane pane;
        /** Where it is in an applet, or {@code null} if there isn't one. */
        private final AppletConfig.Item item;

        Context(DPlugin plugin, DPluginPane pane, AppletConfig.Item item) {
            this.plugin = plugin;
            this.pane = pane;
            this.item = item;
        }

        /** In a palette, commands go under what the applet calls the plugin, so two of the same can be told apart. */
        private String category(String category) {
            return plugin.name().equals(category) ? nameOf(plugin, item) : category;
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
            return item == null ? environment.preferencesFor(plugin) : environment.preferencesFor(item);
        }

        @Override
        public Optional<PluginConfig.Value> configured(String setting) {
            return item == null ? Optional.empty() : item.settings().value(setting);
        }

        @Override
        public void addCommand(Command command) {
            DCommandPalette.of(pane).ifPresent(palette -> {
                Command offered = new Command(command.name(), category(command.category()), command.icon(), command.shortcut(),
                        command.checked(), command.action());
                palette.addCommand(offered);
                withdrawals.computeIfAbsent(pane, p -> new ArrayList<>()).add(() -> palette.removeCommand(offered));
            });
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

        @Override
        public void findNewPlugins() {
            if (installed != null) {
                installed.findNew();
            }
        }
    }
}
