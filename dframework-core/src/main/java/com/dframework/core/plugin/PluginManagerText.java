package com.dframework.core.plugin;

import java.util.List;
import java.util.StringJoiner;

/** The Plugin Manager's words, the same in both toolkits. */
public final class PluginManagerText {

    public static final String FILTER = "Filter plugins  (try running or off)";
    public static final String EMPTY = "No plugins are installed.";
    public static final String NO_SETTINGS = "It has no settings to change here. It may have some on its own screen.";
    public static final String TURN_OFF = "Turning it off stops whatever it's doing, and takes it off the bar. Its settings are kept.";
    public static final String OFF = "It stays off until you turn it on here.";
    public static final String GONE = "It couldn't be turned on: its jar isn't there any more.";

    private PluginManagerText() {
    }

    /** Such as "8 plugins, 1 off." and then any that couldn't be loaded. */
    public static String summary(List<PluginInfo> plugins, List<String> skipped) {
        long off = plugins.stream().filter(plugin -> !plugin.isOn()).count();
        StringBuilder text = new StringBuilder().append(plugins.size()).append(plugins.size() == 1 ? " plugin" : " plugins")
                .append(off == 0 ? "." : ", " + off + " off.");
        skipped.forEach(problem -> text.append("\nCouldn't be loaded: ").append(problem));
        return text.toString();
    }

    /** Where a plugin came from, and why it couldn't start if it couldn't: a line for each. */
    public static String about(PluginInfo plugin) {
        StringJoiner text = new StringJoiner("\n");
        if (!plugin.description().isEmpty()) {
            text.add(plugin.description());
        }
        text.add((plugin.version().isEmpty() ? "" : "Version " + plugin.version() + " · ") + "under " + plugin.group() + " · " + plugin.id());
        if (!plugin.file().isEmpty()) {
            text.add("From " + plugin.file());
        }
        if (!plugin.failure().isEmpty()) {
            text.add("It couldn't start: " + plugin.failure() + ". Turn it off and on to try again.");
        }
        return text.toString();
    }
}
