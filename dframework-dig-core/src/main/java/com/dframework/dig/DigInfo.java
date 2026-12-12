package com.dframework.dig;

import java.net.URL;

/**
 * Who DNS Dig is, in one place, so its Swing and JavaFX plugins present it
 * identically and share their saved settings and audit records.
 */
public final class DigInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.dig";

    /** Its picture among DFramework\'s icons (DIcons): the jewel and the flat icon of this id. */
    public static final String ICON_ID = "dns-dig";

    public static final String NAME = "DNS Dig";

    public static final String DESCRIPTION = "Look up DNS records with dig, and see exactly what runs.";

    /** The audit action recorded for each lookup. */
    public static final String RUN_ACTION = "run";

    private DigInfo() {
    }

    /** The 32×32 icon, a GIF either toolkit can load. */
    public static URL iconUrl() {
        return DigInfo.class.getResource("dig.gif");
    }
}
