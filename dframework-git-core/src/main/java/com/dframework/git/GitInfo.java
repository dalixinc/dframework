package com.dframework.git;

import java.net.URL;

/**
 * Who the Git Browser is, in one place, so its Swing and JavaFX plugins
 * present it identically and share their saved settings and audit records.
 */
public final class GitInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.git";

    /** Its picture among DFramework\'s icons (DIcons): the jewel and the flat icon of this id. */
    public static final String ICON_ID = "git-browser";

    public static final String NAME = "Git Browser";

    public static final String DESCRIPTION = "Explore a git repository, read-only, and see every command that runs.";

    /** Audit action: finding the repository, its branch and refs. */
    public static final String OPEN_ACTION = "open";
    /** Audit action: running a preset from the Commands tab. */
    public static final String RUN_ACTION = "run";
    /** Audit action: reading the history for the graph. */
    public static final String GRAPH_ACTION = "graph";
    /** Audit action: each command run to inspect an object. */
    public static final String INSPECT_ACTION = "inspect";

    /** Every audit action, for the "Under the hood" history. */
    public static final String[] ACTIONS = {OPEN_ACTION, RUN_ACTION, GRAPH_ACTION, INSPECT_ACTION};

    private GitInfo() {
    }

    /** The 32×32 icon, a GIF either toolkit can load. */
    public static URL iconUrl() {
        return GitInfo.class.getResource("git.gif");
    }
}
