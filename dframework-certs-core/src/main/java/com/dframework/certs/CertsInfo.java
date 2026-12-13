package com.dframework.certs;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/**
 * Who the Certificate Inspector is, in one place, so its Swing and JavaFX
 * plugins present it identically and share their saved settings and audit
 * records.
 */
public final class CertsInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.certs";

    /** Its picture among DFramework's icons (DIcons). There's no jewel for it yet, so the bar shows the flat one. */
    public static final String ICON_ID = "lock";

    public static final String NAME = "Certificate Inspector";

    public static final String DESCRIPTION = "See a server's whole TLS certificate chain: who it's for, who signed "
            + "what, and when each certificate expires.";

    /** The audit action recorded for each inspection. */
    public static final String INSPECT_ACTION = "inspect";

    private CertsInfo() {
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: the flat lock icon. */
    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
