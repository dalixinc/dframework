package com.dframework.escape;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/** What Escape Velocity's Swing and JavaFX plugins share, so they present it identically. */
public final class EscapeInfo {

    /** The plugin id in both toolkits. */
    public static final String ID = "com.dframework.escape";

    /** The name on the Outlook bar. */
    public static final String NAME = "Escape Velocity";

    /** The Outlook bar group it's listed under, with Special Relativity. */
    public static final String CATEGORY = "Tutorials";

    /** After Special Relativity in its group. */
    public static final int ORDER = 1;

    public static final String DESCRIPTION = "A visual tutorial of escape velocity: choose a planet and the speed a "
            + "rocket has when its engines stop, and see whether it falls back or keeps going away.";

    /** Its picture among DFramework's icons: an arrow going up, until Erin draws a rocket. */
    public static final String ICON_ID = "upload";

    private EscapeInfo() {
    }

    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
