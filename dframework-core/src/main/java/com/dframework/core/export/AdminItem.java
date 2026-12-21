package com.dframework.core.export;

import java.util.EnumSet;
import java.util.Set;

/**
 * The screens a Condensed Web Zip's Admin group can have. Everything else on its Outlook bar comes from the App Deck.
 * About, Settings and the Plugin Manager are always there; Backups is there unless it's turned off when exporting.
 */
public enum AdminItem {

    SETTINGS("settings", "Settings", true),
    BACKUPS("backups", "Backups", false),
    ABOUT("about", "About DFramework", true),
    PLUGINS("plugins", "Plugin Manager", true);

    private final String id;
    private final String label;
    private final boolean always;

    AdminItem(String id, String label, boolean always) {
        this.id = id;
        this.label = label;
        this.always = always;
    }

    /** Its name in the export's settings file, which DFramework Web reads. */
    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    /** Whether every web export has it. */
    public boolean always() {
        return always;
    }

    /** The ones every web export has. */
    public static Set<AdminItem> minimum() {
        Set<AdminItem> minimum = EnumSet.noneOf(AdminItem.class);
        for (AdminItem item : values()) {
            if (item.always) {
                minimum.add(item);
            }
        }
        return minimum;
    }

    /** What an export has unless someone changes it: all four. */
    public static Set<AdminItem> usual() {
        return EnumSet.allOf(AdminItem.class);
    }
}
