package com.dframework.orbits;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/** What Orbits' Swing and JavaFX plugins share, so they present it identically. */
public final class OrbitInfo {

    /** The plugin id in both toolkits. */
    public static final String ID = "com.dframework.orbits";

    /** The name on the Outlook bar. */
    public static final String NAME = "Orbits";

    /** The Outlook bar group it's listed under, with the other tutorials. */
    public static final String CATEGORY = "Tutorials";

    /** After Spring and Spring Boot in its group. */
    public static final int ORDER = 3;

    public static final String DESCRIPTION = "A visual tutorial of orbits: choose a planet, a height and the sideways "
            + "speed a rocket has when its engines stop, and see whether it falls back, goes round, or leaves.";

    /** Its picture among DFramework's icons: arrows going round, until Erin draws an orbit. */
    public static final String ICON_ID = "refresh";

    private OrbitInfo() {
    }

    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
