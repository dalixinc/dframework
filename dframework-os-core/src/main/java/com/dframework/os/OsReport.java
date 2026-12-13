package com.dframework.os;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What OS Commander says, in words, and what it records: shared by the Swing
 * and JavaFX views so the two read and audit alike.
 */
public final class OsReport {

    /** What the table says before the first look. */
    public static final String EMPTY = "Nothing yet. Press Refresh.";

    /** What the busy overlay says. */
    public static final String LOOKING = "Looking at this computer…";

    /** Above the command under the hood. */
    public static final String CAPTION =
            "Pick a fact to see a command that shows it. Below is what OS Commander itself ran.";

    /** The placeholder in the filter box. */
    public static final String FILTER = "Filter facts  (try disk or memory)";

    /** What a toast says once the facts are on the clipboard. */
    public static final String COPIED = "Copied everything about this computer as text";

    private OsReport() {
    }

    /** The line under the buttons. */
    public static String summary(SystemInfo.Report report) {
        OperatingSystem os = report.os();
        if (!os.isSupported()) {
            return "OS Commander doesn't know " + os.name() + " yet. It works on Windows and Linux.";
        }
        long missing = report.facts().stream().filter(fact -> !fact.available()).count();
        return report.facts().get(0).value() + ". " + (report.facts().size() - missing) + " facts"
                + (missing == 0 ? "." : ", " + missing + " not available here.")
                + (os.isMac() ? " Untested on a real Mac: please check what it says." : "");
    }

    /** When a look failed altogether. */
    public static String couldNotLook(Throwable error) {
        return "Couldn't look at this computer: "
                + (error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage());
    }

    /** Everything as plain text, lined up, for the clipboard. */
    public static String text(SystemInfo.Report report) {
        int width = report.facts().stream().mapToInt(fact -> fact.name().length()).max().orElse(0);
        StringBuilder text = new StringBuilder();
        for (Fact fact : report.facts()) {
            text.append(fact.name()).append(':').append(" ".repeat(width - fact.name().length() + 2))
                    .append(fact.text()).append('\n');
        }
        return text.toString();
    }

    /**
     * One screen in words: "1920 × 1080" or, scaled, "3840 × 2160 at 200%".
     *
     * @param width  in real pixels
     * @param height in real pixels
     * @param scale  1 for none, 2 for 200%
     */
    public static String screen(long width, long height, double scale) {
        long percent = Math.round(scale * 100);
        return width + " × " + height + (percent == 100 ? "" : " at " + percent + "%");
    }

    /** What to record in the audit log about a command that ran. Not its output, which can be private. */
    public static Map<String, Object> details(SystemInfo.Ran ran) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", ran.display());
        details.put("outcome", ran.outcome().cancelled() ? "cancelled" : ran.succeeded() ? "ok" : "failed");
        details.put("exitCode", ran.outcome().exitCode());
        details.put("durationMs", ran.outcome().durationMs());
        return details;
    }
}
