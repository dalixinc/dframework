package com.dframework.core.applet;

import java.util.List;
import java.util.Optional;

import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;

/**
 * One application built from plugins, as its file describes it: an
 * <em>applet</em>. {@link AppletReader} reads the file.
 *
 * @param id          names its saved settings, so two applets don't share them: small letters, digits and hyphens
 * @param name        for the title bar and the About box
 * @param swingTheme  the theme to start with in Swing, as a menu shows it, such as "FlatLaf Light", or {@code ""} for the
 *                    usual one
 * @param fxTheme     the same for JavaFX, which has its own, such as "Primer Light"
 * @param breadcrumbs whether to show the breadcrumb bar
 * @param iconSet     the icons to start with, or empty for the usual ones
 * @param bar         the Outlook bar's groups, in order
 */
public record AppletConfig(String id, String name, String swingTheme, String fxTheme, boolean breadcrumbs, Optional<IconSet> iconSet,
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
     * @param colour   the colour of its icon, so two of the same plugin look different; {@link IconColour#DEFAULT} for its
     *                 usual one
     * @param with     the name of the settings it's given, or {@code ""} for none
     * @param settings those settings
     */
    public record Item(String plugin, String title, IconColour colour, String with, PluginConfig settings) {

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
