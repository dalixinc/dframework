package com.dframework.core.applet;

import java.util.List;
import java.util.Optional;

import com.dframework.core.icon.IconSet;

/**
 * One application built from plugins, as its file describes it: an
 * <em>applet</em>. {@link AppletReader} reads the file.
 *
 * @param id          names its saved settings, so two applets don't share them: small letters, digits and hyphens
 * @param name        for the title bar and the About box
 * @param theme       the theme's name as a menu shows it, such as "Primer Light", or {@code ""} for the toolkit's usual one.
 *                    Swing and JavaFX have different themes, so only the toolkit can say if there is one
 * @param breadcrumbs whether to show the breadcrumb bar
 * @param iconSet     the icons to start with, or empty for the usual ones
 * @param bar         the Outlook bar's groups, in order
 */
public record AppletConfig(String id, String name, String theme, boolean breadcrumbs, Optional<IconSet> iconSet,
        List<Group> bar) {

    public AppletConfig {
        bar = List.copyOf(bar);
    }

    /** A group on the Outlook bar. */
    public record Group(String title, List<Item> items) {

        public Group {
            items = List.copyOf(items);
        }
    }

    /**
     * A plugin on the bar.
     *
     * @param plugin   the plugin's id, such as "com.dframework.os"
     * @param title    what to call it here, or {@code ""} for its own name
     * @param with     the name of the settings it's given, or {@code ""} for none
     * @param settings those settings
     */
    public record Item(String plugin, String title, String with, PluginConfig settings) {

        /**
         * Tells two of the same plugin apart: the plugin's id, then {@code #} and the name of its settings if it has
         * any. What someone chooses in one is saved under this, so the other doesn't change.
         */
        public String instance() {
            return with.isEmpty() ? plugin : plugin + "#" + with;
        }
    }

    /** Every plugin on the bar, in order. */
    public List<Item> items() {
        return bar.stream().flatMap(group -> group.items().stream()).toList();
    }
}
