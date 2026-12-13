package com.dframework.ports;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/**
 * Who Port Watch is, in one place, so its Swing and JavaFX plugins present it
 * identically and share their saved settings and audit records.
 */
public final class PortsInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.ports";

    /** Its picture among DFramework's icons (DIcons). There's no jewel for it yet, so the bar shows the flat one. */
    public static final String ICON_ID = "network";

    public static final String NAME = "Port Watch";

    public static final String DESCRIPTION = "See which programs are listening on which ports, who they're talking "
            + "to, and which app each belongs to.";

    /** The audit action recorded for each listing that was asked for (not the ones Keep watching makes). */
    public static final String LIST_ACTION = "list";

    /**
     * App Manager's plugin id, for "Show in App Manager". Port Watch doesn't
     * depend on App Manager: it asks the host whether it's there.
     */
    public static final String APP_MANAGER_ID = "com.dframework.apps";

    /** The request keys App Manager understands: the process id, and its program name for the message. */
    public static final String PID_REQUEST = "pid";
    public static final String PROGRAM_REQUEST = "program";

    private PortsInfo() {
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: the flat network icon. */
    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
