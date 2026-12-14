package com.dframework.os;

import java.util.List;

/** What the History tab says: shared by the Swing and JavaFX views so the two read alike. */
public final class HistoryReport {

    public static final List<String> COLUMNS = List.of("When", "Operation", "Result", "Took", "System", "Command");

    /**
     * How wide to make each of {@link #COLUMNS}, in pixels. They fit a small
     * window, so nothing is squeezed; the command takes any room left over,
     * and is shown whole under the hood.
     */
    public static final List<Integer> WIDTHS = List.of(150, 185, 110, 70, 110, 150);

    public static final String EMPTY = "Operations you run are listed here, and can be run again.";
    public static final String FILTER = "Filter runs  (try result:failed)";
    public static final String CAPTION = "What that run did. What it printed isn't kept.";
    public static final String CLEARED = "Cleared OS Commander's history";

    public static final String CLEAR_TITLE = "Clear the history?";
    public static final String CLEAR_QUESTION = "This forgets every run listed here. It can't be undone.\n"
            + "The audit log keeps its own record, and isn't touched.";

    private HistoryReport() {
    }

    /** The fields for {@link #COLUMNS}. */
    public static String field(PastRun run, int column) {
        return switch (column) {
            case 0 -> run.when();
            case 1 -> run.title();
            case 2 -> run.how();
            case 3 -> run.took();
            case 4 -> run.system();
            default -> run.command();
        };
    }

    /** The status line: how many, or why the selected one can't be run again. */
    public static String status(int runs, String whyNot) {
        return !whyNot.isEmpty() ? whyNot : runs == 0 ? " "
                : (runs == 1 ? "1 run" : runs + " runs") + ". Double-click one to run it again with the same choices.";
    }

    /** When the file can't be read or written. Operations still work. */
    public static String trouble(Exception error) {
        return "The history file couldn't be used (" + error.getMessage() + "). Operations still work.";
    }
}
