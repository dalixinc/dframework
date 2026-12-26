package com.dframework.core.plugin;

import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What every DFramework plugin has, whichever toolkit draws it: who it is, how
 * it is listed, and the lifecycle a host drives. Plugins don't implement this
 * directly. A Swing plugin implements {@code com.dframework.swing.plugin.DPlugin}
 * and a JavaFX one {@code com.dframework.fx.plugin.FxPlugin}; each of those
 * adds a {@code createView} method returning that toolkit's component.
 *
 * <p>A plugin that runs in both toolkits ships two small classes, one per
 * toolkit, that return the same {@link #id()} and keep their non-UI logic in
 * shared code. They then share saved settings and audit records.
 */
public interface Plugin {

    /**
     * A stable, unique identifier such as {@code "com.dframework.dig"}. It
     * names the plugin's saved settings and its audit records, so it shouldn't
     * change between versions. It must not contain {@code /}.
     */
    String id();

    /** Display name, e.g. "DNS Dig". */
    String name();

    /** One line saying what the plugin does. */
    default String description() {
        return "";
    }

    /** Navigation group the host shows the plugin in. Default "Plugins". */
    default String category() {
        return "Plugins";
    }

    /**
     * Where the plugin goes in its group: lower first, and plugins with the same order by name. 0, the default,
     * puts it among the others by name; a tutorial that follows another, such as Escape Velocity after Special
     * Relativity, says 1.
     */
    default int order() {
        return 0;
    }

    /**
     * An image for navigation, ideally 32×32, usable by either toolkit (PNG or
     * GIF); {@code null} for none. Typically
     * {@code getClass().getResource("icon.png")}.
     */
    default URL iconUrl() {
        return null;
    }

    /**
     * The plugin's id among DFramework's icons ({@link com.dframework.core.icon.DIcons}),
     * such as {@code "dns-dig"}; {@code null}, the default, for none. When it
     * names an icon and the application's icon set isn't
     * {@link com.dframework.core.icon.IconSet#CLASSIC Classic}, hosts show that
     * icon (a jewel on the Outlook bar, a flat icon in small places) and use
     * {@link #iconUrl()} for Classic. A new plugin can borrow one, such as
     * {@code "database"}, or name one of the business jewels.
     */
    default String iconId() {
        return null;
    }

    /**
     * The file this plugin was made from, if it isn't a class of its own: a Cartridge built in Cartridge Builder
     * comes from its design's file. The Plugin Manager shows it where it would show the jar. Empty, the default, for
     * a plugin that is its class.
     */
    default Optional<Path> source() {
        return Optional.empty();
    }

    /** Called each time the plugin's view becomes visible. */
    default void onShow() {
    }

    /** Called each time the plugin's view is hidden. */
    default void onHide() {
    }

    /**
     * Another plugin asks this one to show something, through
     * {@link PluginServices#open(String, Map)}: for example, Port Watch asks
     * App Manager to show the app that owns process 1234 with
     * {@code Map.of("pid", "1234")}. The host has already started the plugin
     * and brought its view forward. Called on the toolkit's UI thread.
     *
     * <p>The keys a plugin understands are part of its public interface, so
     * document them. The default understands none.
     *
     * @return whether the request was understood (it may still finish later,
     *         for example after a refresh)
     */
    default boolean onRequest(Map<String, String> request) {
        return false;
    }

    /** Called when the host shuts the plugin down; release processes, threads and files here. */
    default void dispose() {
    }

    /**
     * The settings this plugin has, for the Plugin Manager to show and an applet's file to set. They're saved in
     * {@link PluginServices#preferences()} under their own names, so the plugin reads them as it would any others.
     * The default says there are none.
     */
    default List<PluginSetting> settings() {
        return List.of();
    }

    /**
     * One of {@link #settings()} was changed from outside, by the Plugin Manager, while the plugin was running. Show the
     * new value if it's on screen. Called on the toolkit's UI thread.
     */
    default void onSettingsChanged() {
    }

    /**
     * What's wrong with an application's file setting {@code setting} to {@code value}, in plain words, or empty if
     * this plugin understands it. A plugin that accepts a setting also promises that a fixed one can't be changed in
     * its view ({@link PluginServices#configured}). The default goes by {@link #settings()}.
     *
     * @param value text, a {@link Long}, a {@link Boolean} or a list of texts
     */
    default Optional<String> settingProblem(String setting, Object value) {
        return settings().stream().filter(each -> each.name().equals(setting)).findFirst()
                .map(each -> each.problem(value)).orElseGet(() -> Optional.of(name() + " has no setting called that."));
    }
}
