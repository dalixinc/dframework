package com.dframework.sig;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/**
 * Who Signature Manager is, in one place, so its Swing and JavaFX plugins
 * present it identically and share their saved settings and audit records.
 */
public final class SigInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.sig";

    /**
     * Its picture among DFramework's icons (DIcons). Erin's shield, until Erin
     * draws one of its own.
     */
    public static final String ICON_ID = "shield";

    public static final String NAME = "Signature Manager";

    public static final String DESCRIPTION = "Check a download's hash or its GPG signature, and see the keys on this "
            + "computer's GPG keyring.";

    /** The audit action recorded for each hash check. */
    public static final String HASH_ACTION = "hash";

    /** The audit action recorded for each signature check: its files and outcome. */
    public static final String VERIFY_ACTION = "verify";

    /** The audit action recorded for each gpg or gpgconf command run, for checks and for the Keys tab. */
    public static final String GPG_ACTION = "gpg";

    private SigInfo() {
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: its flat icon. */
    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
