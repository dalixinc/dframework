package com.dframework.gravity;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/** What General Relativity's Swing and JavaFX plugins share, so they present it identically. */
public final class GravityInfo {

    /** The plugin id in both toolkits. */
    public static final String ID = "com.dframework.gravity";

    /** The name on the Outlook bar. */
    public static final String NAME = "General Relativity";

    /** The Outlook bar group it's listed under, with the other tutorials. */
    public static final String CATEGORY = "Tutorials";

    /** After Orbits in its group. */
    public static final int ORDER = 4;

    public static final String DESCRIPTION = "A visual tutorial of general relativity: gravity is the curving of "
            + "space and time by mass, seen in a lift, a dipped grid, starlight bending past the Sun, and clocks at "
            + "different heights.";

    /** Its picture among DFramework's icons: an arrow falling, until Erin draws curved spacetime. */
    public static final String ICON_ID = "download";

    private GravityInfo() {
    }

    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
