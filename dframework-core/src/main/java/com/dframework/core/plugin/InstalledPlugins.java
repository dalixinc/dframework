package com.dframework.core.plugin;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.prefs.Preferences;

/**
 * The plugins an application found, which of them are on, and turning them on and off while it runs. It knows nothing
 * of the screen: each toolkit's host supplies a {@link Screen}, and its Plugin Manager shows what's here.
 *
 * <p>Which are off is saved beside the plugins' settings, so it's shared by whatever shares those: the Swing and
 * JavaFX versions of one application. Use it on the toolkit's UI thread.
 *
 * @param <P> the toolkit's plugin type
 * @param <V> what the toolkit shows a running plugin in
 */
public final class InstalledPlugins<P extends Plugin, V> {

    /** What the toolkit does as plugins come and go. */
    public interface Screen<P, V> {

        /** Makes a place for {@code plugin} in the navigation, in order, hidden until it's opened. */
        void add(P plugin);

        /** Puts {@code plugin} in its place. It starts when someone first looks at it. */
        V open(P plugin);

        /** Stops {@code plugin}, and hides its place. */
        void close(P plugin, V view);

        boolean isStarted(V view);

        /** Why it couldn't start, if it couldn't. */
        Optional<Throwable> failure(V view);
    }

    /** One plugin. A new copy takes its place each time it's turned on, since one that was stopped can't start again. */
    private final class Entry {

        private P plugin;
        /** {@code null} while it's off. */
        private V view;
        private final String file;
        private final String version;

        Entry(P plugin) {
            this.plugin = plugin;
            Optional<Path> from = PluginInfo.fileOf(plugin);
            this.file = from.map(Path::toString).orElse("");
            this.version = from.map(PluginInfo::versionIn).orElse("");
        }

        PluginInfo info() {
            Optional<Throwable> failure = view == null ? Optional.empty() : screen.failure(view);
            PluginInfo.State state = view == null ? PluginInfo.State.OFF : failure.isPresent() ? PluginInfo.State.FAILED
                    : screen.isStarted(view) ? PluginInfo.State.RUNNING : PluginInfo.State.READY;
            return new PluginInfo(plugin.id(), plugin.name(), plugin.description(), plugin.category(), plugin.iconId(), version,
                    file, state, failure.map(Throwable::toString).orElse(""), plugin.settings());
        }
    }

    private final PluginEnvironment environment;
    private final Function<Consumer<String>, List<P>> finder;
    private final Screen<P, V> screen;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final List<String> skipped = new ArrayList<>();

    /**
     * Finds the plugins, and opens those that are on.
     *
     * @param finder finds them, with new instances each time, and tells what it's given about any it has to skip
     */
    public InstalledPlugins(PluginEnvironment environment, Function<Consumer<String>, List<P>> finder, Screen<P, V> screen) {
        this.environment = environment;
        this.finder = finder;
        this.screen = screen;
        for (P plugin : finder.apply(skipped::add)) {
            if (entries.containsKey(plugin.id())) {
                skipped.add(plugin.name() + ": there's already a plugin with the id " + plugin.id());
                continue;
            }
            Entry entry = new Entry(plugin);
            entries.put(plugin.id(), entry);
            screen.add(plugin);
            if (environment.isOn(plugin.id())) {
                entry.view = screen.open(plugin);
            }
        }
    }

    /**
     * Looks for plugins again and adds any with a new id, after the others, opening those that are on. Those already
     * here stay as they are, so a changed one is changed in place by the plugin itself, or when it's turned off and
     * on. What can't be loaded joins {@link #skipped()}, once.
     *
     * @return the ids of those added, in order
     */
    public List<String> findNew() {
        List<String> added = new ArrayList<>();
        for (P plugin : finder.apply(problem -> {
            if (!skipped.contains(problem)) {
                skipped.add(problem);
            }
        })) {
            if (entries.containsKey(plugin.id())) {
                continue;
            }
            Entry entry = new Entry(plugin);
            entries.put(plugin.id(), entry);
            screen.add(plugin);
            if (environment.isOn(plugin.id())) {
                entry.view = screen.open(plugin);
            }
            added.add(plugin.id());
        }
        return added;
    }

    /** All of them as they are now, on or off, in the order of the bar. */
    public List<PluginInfo> list() {
        return entries.values().stream().map(Entry::info).toList();
    }

    /**
     * The plugins themselves, on or off, in the same order. The Meta Creator asks them whether they understand an
     * applet's settings. Leave starting and stopping them to the host.
     */
    public List<P> plugins() {
        return entries.values().stream().map(entry -> entry.plugin).toList();
    }

    /** What couldn't be loaded, and why: a line for each. */
    public List<String> skipped() {
        return Collections.unmodifiableList(skipped);
    }

    /** What the plugins that are on are shown in, in order. */
    public List<V> views() {
        return entries.values().stream().filter(entry -> entry.view != null).map(entry -> entry.view).toList();
    }

    /**
     * Turns a plugin on or off, now and from now on. Turning one off stops whatever it's doing. Its settings are kept.
     *
     * @return whether it's now as asked; false if its jar has gone
     * @throws IllegalArgumentException if there's no such plugin
     */
    public boolean setOn(String id, boolean on) {
        Entry entry = entry(id);
        if (on == (entry.view != null)) {
            return true;
        }
        if (on) {
            Optional<P> fresh = finder.apply(problem -> { }).stream().filter(plugin -> plugin.id().equals(id)).findFirst();
            if (fresh.isEmpty()) {
                return false;
            }
            entry.plugin = fresh.get();
            entry.view = screen.open(entry.plugin);
        } else {
            V view = entry.view;
            entry.view = null;
            screen.close(entry.plugin, view);
        }
        environment.setOn(id, on);
        environment.auditLog().record(id, on ? "turn-on" : "turn-off", Map.of("plugin", entry.plugin.name()));
        return true;
    }

    /** The saved settings of a plugin, whether it's on or off. */
    public Preferences settings(String id) {
        return environment.preferencesFor(entry(id).plugin);
    }

    /**
     * Saves one of a plugin's settings, if it's allowed, and tells the plugin if it's running.
     *
     * @return whether it was
     */
    public boolean change(String id, PluginSetting setting, String typed) {
        if (!setting.save(settings(id), typed)) {
            return false;
        }
        Entry entry = entry(id);
        if (entry.view != null && screen.isStarted(entry.view) && screen.failure(entry.view).isEmpty()) {
            try {
                entry.plugin.onSettingsChanged();
            } catch (RuntimeException e) {
                System.getLogger(InstalledPlugins.class.getName())
                        .log(System.Logger.Level.WARNING, "Plugin " + id + " failed in onSettingsChanged", e);
            }
        }
        return true;
    }

    private Entry entry(String id) {
        Entry entry = entries.get(id);
        if (entry == null) {
            throw new IllegalArgumentException("No plugin called " + id);
        }
        return entry;
    }
}
