package com.dframework.substack;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/**
 * Who Substack RSS reader is, in one place, so its Swing and JavaFX plugins present it identically and share their
 * saved settings and audit records.
 */
public final class SubstackReaderInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.substack";

    /** Its picture among DFramework's icons (DIcons): Erin's notes, until Erin draws one of its own. */
    public static final String ICON_ID = "notes";

    public static final String NAME = "Substack RSS reader";

    public static final String DESCRIPTION = "Read the public RSS feeds of the Substack publications you add, with no "
            + "sign-in: hide and show publications, and filter the posts by a subject.";

    /** The audit action recorded when a publication is added: its feed address and name. */
    public static final String ADD_ACTION = "add-publication";

    /** The audit action recorded when a publication is removed. */
    public static final String REMOVE_ACTION = "remove-publication";

    /** The audit action recorded for each refresh: how many feeds, how many answered. */
    public static final String REFRESH_ACTION = "refresh";

    /** What the reader is told about comments, which the public feed never carries. */
    public static final String NO_COMMENTS = "Comments aren't in the public feed. They're on the post's page.";

    private SubstackReaderInfo() {
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: its flat icon. */
    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
