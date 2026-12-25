package com.dframework.relativity;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/** What Special Relativity's Swing and JavaFX plugins share, so they present it identically. */
public final class RelativityInfo {

    /** The plugin id in both toolkits. */
    public static final String ID = "com.dframework.relativity";

    /** The name on the Outlook bar. */
    public static final String NAME = "Special Relativity";

    /** The Outlook bar group it's listed under. */
    public static final String CATEGORY = "Tutorials";

    public static final String DESCRIPTION = "A visual tutorial of Einstein's special relativity: choose a speed, "
            + "and see a moving object shorten and a moving clock slow down, with the numbers and graphs.";

    /** Its picture among DFramework's icons: a clock, until Erin draws one of its own. */
    public static final String ICON_ID = "time-in-java";

    private RelativityInfo() {
    }

    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
