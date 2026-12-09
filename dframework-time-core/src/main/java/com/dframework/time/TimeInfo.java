package com.dframework.time;

import java.net.URL;

/**
 * Who Time in Java is, in one place, so its Swing and JavaFX plugins present
 * it identically and share their saved settings and audit records.
 */
public final class TimeInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.time";

    public static final String NAME = "Time in Java";

    public static final String DESCRIPTION =
            "Why time is hard: Java's date and time APIs from 1996 to today, then GPS and Einstein, run live.";

    /** The audit action recorded for each example run. */
    public static final String RUN_ACTION = "run";

    private TimeInfo() {
    }

    /** The 32×32 icon, a clock at ten past ten, as a PNG either toolkit can load. */
    public static URL iconUrl() {
        return TimeInfo.class.getResource("clock.png");
    }
}
