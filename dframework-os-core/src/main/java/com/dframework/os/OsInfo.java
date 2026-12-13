package com.dframework.os;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/**
 * Who OS Commander is, in one place, so its Swing and JavaFX plugins present
 * it identically and share their saved settings and audit records.
 */
public final class OsInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.os";

    /** Its picture among DFramework's icons (DIcons): the jewel and the flat icon of this id. */
    public static final String ICON_ID = "os-commander";

    public static final String NAME = "OS Commander";

    public static final String DESCRIPTION = "See what's in this computer and what its operating system is, "
            + "on Windows and Linux, with the command behind every fact.";

    /** The audit action recorded for each command run to gather the facts. */
    public static final String INFO_ACTION = "system-info";

    private OsInfo() {
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: its flat icon. */
    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
