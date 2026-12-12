package com.dframework.serve;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/**
 * Who the D Server is, in one place, so its Swing and JavaFX plugins present
 * it identically and share their saved settings and audit records.
 */
public final class ServeInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.serve";

    /** Its picture among DFramework's icons (DIcons). There's no jewel for it yet, so the bar shows the flat one. */
    public static final String ICON_ID = "network";

    public static final String NAME = "D Server";

    public static final String DESCRIPTION = "Serve a folder over HTTP, watch the requests arrive, and see the "
            + "jwebserver command that does the same.";

    /**
     * The audit action recorded when serving starts (or fails to). Not "start":
     * the plugin host records that when it starts the plugin itself.
     */
    public static final String START_ACTION = "serve";

    /** The audit action recorded when serving stops. Not "stop", which the host records when it stops the plugin. */
    public static final String STOP_ACTION = "stop-serving";

    private ServeInfo() {
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: the flat network icon. */
    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
