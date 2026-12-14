package com.dframework.os;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.dframework.os.Operation.Risk;

/**
 * What the Operations tab says, in words, and what it records: shared by the
 * Swing and JavaFX views so the two read and audit alike.
 */
public final class OperationsReport {

    /** Where the results go, before there are any. */
    public static final String EMPTY = "Pick an operation and press Run.";

    public static final String LOADING = "Reading the operations…";

    /** The placeholder above a table, and above text. */
    public static final String FILTER = "Filter the results";
    public static final String FIND = "Show only lines containing…";

    public static final String COPIED = "Copied the result as text";

    private static final String APP_MANAGER = "com.dframework.apps";
    private static final String PORT_WATCH = "com.dframework.ports";

    private OperationsReport() {
    }

    /** Once the menu has been read. */
    public static String ready(OperationMenu menu, OperatingSystem os) {
        if (!os.isSupported()) {
            return "OS Commander has no operations for " + os.name() + ". It works on Windows and Linux.";
        }
        int mistakes = menu.problems().size();
        return menu.size() + " operations for " + os.name() + "." + (mistakes == 0 ? ""
                : mistakes == 1 ? " One thing is wrong in your own files: see below."
                : " " + mistakes + " things are wrong in your own files: see below.")
                + (os.isMac() ? " Untested on a real Mac: please check what they say." : "");
    }

    /** What's wrong with the user's files, for the text area, or {@code ""}. */
    public static String problems(OperationMenu menu, Path userFolder) {
        return menu.problems().isEmpty() ? "" : "These were left out. Correct your own in " + userFolder
                + " and press Reload.\n\n" + String.join("\n", menu.problems());
    }

    /** What the busy overlay says. */
    public static String running(Operation operation) {
        return "Running: " + operation.title();
    }

    /** How it went, after its title. */
    public static String finished(Commander.Result result) {
        String title = result.operation().title();
        return title + (title.endsWith("?") ? " " : ": ") + result.message();
    }

    /** The heading of the question before a run that has to be confirmed. */
    public static String confirmTitle(Commander.Confirmation asked) {
        return "Run \u201c" + visible(asked.operation().title()) + "\u201d?";
    }

    /** Why it's being asked. The command goes below. */
    public static String confirmText(Commander.Confirmation asked) {
        Operation operation = asked.operation();
        String from = !operation.yours() ? "" : "It's from your own file, " + visible(operation.origin().file())
                + (operation.origin().replaces().isEmpty() ? "." : ", in place of OS Commander's \u201c"
                + operation.origin().replaces() + "\u201d.");
        return operation.risk() == Risk.READ_ONLY
                ? from + " It says it only looks, but OS Commander can't be sure, so read the command first. "
                + "It won't ask again unless the operation changes."
                : "This changes the system, and may not be possible to undo. " + from + (from.isEmpty() ? "" : " ")
                + "OS Commander asks every time.";
    }

    /** The command that would be run, exactly. */
    public static String confirmCommand(Commander.Confirmation asked) {
        return visible(asked.prepared().typed());
    }

    /** With any invisible character spelt out, so that what's shown can't be made to look like something else. */
    static String visible(String text) {
        StringBuilder shown = new StringBuilder();
        text.codePoints().forEach(c -> {
            int type = Character.getType(c);
            if (Character.isISOControl(c) || type == Character.FORMAT || type == Character.LINE_SEPARATOR
                    || type == Character.PARAGRAPH_SEPARATOR) {
                shown.append(String.format(Locale.ROOT, "\\u{%x}", c));
            } else {
                shown.appendCodePoint(c);
            }
        });
        return shown.toString();
    }

    public static final String CONFIRM_YES = "Run it";
    public static final String NOT_RUN = "Not run.";

    /**
     * Above the command under the hood.
     *
     * @param operation the one showing, or {@code null}
     * @param allowed   whether OS Commander may run it, as {@link Commander#allows} says
     */
    public static String caption(Operation operation, boolean allowed, OperatingSystem os) {
        if (operation != null && !allowed) {
            return "OS Commander won't run this one." + (operation.risk() == Risk.NEEDS_ELEVATION ? " Copy it to run it yourself." : "");
        }
        return "What Run will do, as you'd type it in " + (os.isWindows() ? "PowerShell." : "a terminal.")
                + " It changes as you flip the switches.";
    }

    /**
     * The command to show for these choices, ready to copy; {@code ""} if a typed
     * value isn't right yet. One that needs administrator rights begins with
     * {@code sudo} where there is one, since it's there to be run by hand.
     */
    public static String command(Operation operation, Choices choices, OperatingSystem os) {
        if (operation.problem(choices).isPresent()) {
            return "";
        }
        return (operation.risk() == Risk.NEEDS_ELEVATION && !os.isWindows() ? "sudo " : "") + operation.prepare(choices).typed();
    }

    /** The button that opens the plugin showing more, or empty if there isn't one to offer. */
    public static Optional<String> relatedLabel(Operation operation) {
        return switch (operation.related()) {
            case "" -> Optional.empty();
            case APP_MANAGER -> Optional.of("Open App Manager");
            case PORT_WATCH -> Optional.of("Open Port Watch");
            default -> Optional.of("Open the related plugin");
        };
    }

    /**
     * What to ask the related plugin for: the process in the selected row, if
     * there is one, which App Manager understands.
     *
     * @param row the selected row, or {@code null}
     */
    public static Map<String, String> relatedRequest(Operation operation, ResultTable table, List<ResultTable.Cell> row) {
        int pid = table == null ? -1 : table.columns().indexOf("PID");
        if (row == null || pid < 0 || !operation.related().equals(APP_MANAGER) || row.get(pid).number() == null) {
            return Map.of();
        }
        int program = table.columns().indexOf("Program");
        return Map.of("pid", row.get(pid).text(), "program", program < 0 ? "" : row.get(program).text());
    }

    /** The lines that contain every word of {@code search}, ignoring case. */
    public static List<String> matching(List<String> lines, String search) {
        String[] words = search.toLowerCase(Locale.ROOT).strip().split("\\s+");
        return lines.stream().filter(line -> {
            String lower = line.toLowerCase(Locale.ROOT);
            for (String word : words) {
                if (!lower.contains(word)) {
                    return false;
                }
            }
            return true;
        }).toList();
    }

    /** How many lines are showing: "45 lines" or "3 of 45 lines". */
    public static String count(int shown, int all) {
        return (shown == all ? "" : shown + " of ") + all + (all == 1 ? " line" : " lines");
    }

    /** When a run ended in a way nobody planned for. */
    public static String couldNotRun(Throwable error) {
        return error.getMessage() == null ? "It couldn't be run: " + error.getClass().getSimpleName() : error.getMessage();
    }

    /** What to record in the audit log about a run. Not its output, which can be private. */
    public static Map<String, Object> details(Commander.Result result) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("operation", result.operation().id());
        details.put("command", result.prepared().exactly());
        details.put("outcome", switch (result.ending()) {
            case OK, NOTHING_TO_SHOW -> "ok";
            case FAILED -> "failed";
            case TIMED_OUT, STOPPED -> "cancelled";
        });
        details.put("exitCode", result.outcome().exitCode());
        details.put("durationMs", result.outcome().durationMs());
        return details;
    }
}
