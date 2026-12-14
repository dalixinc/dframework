package com.dframework.os;

import java.net.URL;
import java.nio.file.Path;

import com.dframework.core.icon.DIcons;

/**
 * Who OS Commander is, in one place, so its Swing and JavaFX plugins present
 * it identically and share their saved settings and audit records.
 */
public final class OsInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.os";

    /** Its picture among DFramework's icons (DIcons): the jewel and the flat icon of this id. */
    public static final String ICON_ID = "os-commander";

    public static final String NAME = "OS Commander";

    public static final String DESCRIPTION = "See what's in this computer, what it's doing and what's gone wrong, "
            + "with the command behind every answer.";

    /** The audit action recorded for each command run to gather the facts. */
    public static final String INFO_ACTION = "system-info";

    /** The audit action recorded for each operation run. */
    public static final String RUN_ACTION = "run-operation";

    /** Where its files are: {@code ~/.dframework/os-commander}, beside the audit log. It needn't exist. */
    public static Path folder() {
        return Path.of(System.getProperty("user.home"), ".dframework", "os-commander");
    }

    /** The history file in {@code folder}. */
    public static Path historyFile(Path folder) {
        return folder.resolve("history.jsonl");
    }

    /** Where people put operations of their own, in {@code folder}. */
    public static Path operationsFolder(Path folder) {
        return folder.resolve("operations");
    }

    private OsInfo() {
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: its flat icon. */
    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
