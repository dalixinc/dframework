package com.dframework.core.exec;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.dframework.core.audit.AuditLog;

/**
 * The "Run this session" list in a tool's command pane, read from the audit
 * log: which entries belong in it, its columns, and what each cell says. The
 * Swing and JavaFX command panes both draw it from here.
 *
 * <p>A tool records each command it runs as an audit entry whose details
 * include {@code command}, {@code outcome}, {@code exitCode} and
 * {@code durationMs}; this class reads them back.
 */
public final class CommandHistory {

    /** What the pane says once the command is on the clipboard. */
    public static final String COPIED = "Command copied. Paste it into a terminal to run it yourself.";

    /** Shown in an empty history. */
    public static final String EMPTY = "Commands you run appear here.";

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    private final String source;
    private final Set<String> actions;

    /**
     * @param source  the tool's audit source, usually its plugin id
     * @param actions the audit actions that are commands, e.g. "run"
     */
    public CommandHistory(String source, String... actions) {
        this.source = source;
        this.actions = Set.of(actions);
    }

    /** Whether {@code entry} is one of this tool's commands. */
    public boolean includes(AuditLog.Entry entry) {
        return entry.source().equals(source) && actions.contains(entry.action());
    }

    /** This tool's commands already in {@code log}, oldest first. */
    public List<AuditLog.Entry> existing(AuditLog log) {
        return log.recent(source).stream().filter(this::includes).toList();
    }

    /** The columns: a "What" column appears only when there is more than one kind of command. */
    public List<String> columns() {
        return actions.size() > 1 ? List.of("Time", "What", "Result", "ms", "Command") : List.of("Time", "Result", "ms", "Command");
    }

    /** What {@code entry} shows in {@code column}, one of {@link #columns()}. */
    public static String cell(AuditLog.Entry entry, String column) {
        Map<String, String> d = entry.details();
        return switch (column) {
            case "Time" -> CLOCK.format(entry.time());
            case "What" -> entry.action();
            case "Result" -> d.getOrDefault("outcome", "") + (d.get("exitCode") != null && !"0".equals(d.get("exitCode"))
                    ? " (" + d.get("exitCode") + ")" : "");
            case "ms" -> d.getOrDefault("durationMs", "");
            default -> d.getOrDefault("command", "");
        };
    }

    /** A reasonable width in pixels for a short column; the command column takes the rest. */
    public static int preferredWidth(String column) {
        return switch (column) {
            case "Time" -> 70;
            case "What" -> 64;
            case "Result" -> 80;
            default -> 52;
        };
    }

    /** The line saying where commands are recorded. */
    public static String auditNote(AuditLog log) {
        String where = log.file().map(Object::toString).orElse("memory only, not saved to a file");
        return "Every command run is recorded in the audit log: " + where;
    }
}
