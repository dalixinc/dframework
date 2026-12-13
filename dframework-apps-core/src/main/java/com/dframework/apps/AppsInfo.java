package com.dframework.apps;

import java.net.URL;

/**
 * Who App Manager is, in one place, so its Swing and JavaFX plugins present
 * it identically and share their saved settings and audit records.
 */
public final class AppsInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.apps";

    /** Its picture among DFramework\'s icons (DIcons): the jewel and the flat icon of this id. */
    public static final String ICON_ID = "app-manager";

    public static final String NAME = "App Manager";

    public static final String DESCRIPTION =
            "See the apps and services you're running, and quit, restart or reset one that's misbehaving.";

    /** Audit actions: one for each kind of command App Manager runs. */
    public static final String LIST_ACTION = "list";
    public static final String QUIT_ACTION = "quit";
    public static final String FORCE_QUIT_ACTION = "force-quit";
    public static final String RESUME_ACTION = "resume";
    public static final String RESTART_ACTION = "restart";
    public static final String LAUNCH_ACTION = "launch";
    public static final String RESET_ACTION = "reset";
    public static final String RESTORE_ACTION = "restore";
    public static final String SERVICE_ACTION = "service";

    /** Every action, for a command history that shows them all. */
    public static final String[] ACTIONS = {LIST_ACTION, QUIT_ACTION, FORCE_QUIT_ACTION, RESUME_ACTION,
        RESTART_ACTION, LAUNCH_ACTION, RESET_ACTION, RESTORE_ACTION, SERVICE_ACTION};

    /**
     * A request key App Manager understands ({@code Plugin.onRequest}): show
     * the app that owns this process id, such as {@code "1234"}.
     */
    public static final String PID_REQUEST = "pid";

    /** An optional request key: the process's program name, for the message if no app owns it. */
    public static final String PROGRAM_REQUEST = "program";

    private AppsInfo() {
    }

    /** The 32×32 icon, a PNG either toolkit can load. */
    public static URL iconUrl() {
        return AppsInfo.class.getResource("apps.png");
    }
}
