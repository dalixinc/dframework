package com.dframework.office.numeri;

import java.util.List;

/**
 * A workbook from a file.
 *
 * @param form    how a CSV file was read, so that it's saved the same way. For any other kind it's how a new one is
 * @param lost    what was in the file that isn't in the workbook. Ask before saving over the file if there's anything
 * @param unknown functions in it that DNumeri doesn't have. Their formulas are kept, and saved again, but show #NAME?
 */
public record Opened(Book book, BookFile.Kind kind, Csv.Form form, List<NotKept> lost, List<String> unknown) {

    public Opened {
        lost = List.copyOf(lost);
        unknown = List.copyOf(unknown);
    }

    /** What to say when it's opened, or nothing. */
    public String message() {
        String functions = unknown.isEmpty() ? "" : "This file uses functions that DNumeri doesn't have: " + String.join(", ", unknown)
                + ". Their formulas are kept, but show #NAME?";
        String gone = NotKept.message(lost);
        return functions + (functions.isEmpty() || gone.isEmpty() ? "" : "\n\n") + gone;
    }
}
