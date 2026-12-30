package com.dframework.office.numeri;

import java.util.ArrayList;
import java.util.List;

/** A workbook: its sheets, in order. It never changes. There's always at least one sheet. */
public record Book(List<Sheet> sheets) {

    public static final int MOST_SHEETS = 256;
    /** In all the sheets together. */
    public static final int MOST_CELLS = 2_000_000;
    /** The longest text in one cell. */
    public static final int LONGEST_TEXT = 100_000;

    public Book {
        sheets = List.copyOf(sheets);
        if (sheets.isEmpty()) {
            throw new IllegalArgumentException("A workbook has at least one sheet");
        }
    }

    public static Book blank() {
        return new Book(List.of(Sheet.empty("Sheet1")));
    }

    public Sheet sheet(int index) {
        return sheets.get(index);
    }

    /** The place of the sheet with this name, or -1. Capitals make no difference. */
    public int indexOf(String name) {
        for (int i = 0; i < sheets.size(); i++) {
            if (sheets.get(i).name().equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    /** A name for another sheet. */
    public String freeName() {
        int number = sheets.size() + 1;
        while (indexOf("Sheet" + number) >= 0) {
            number++;
        }
        return "Sheet" + number;
    }

    Book with(int index, Sheet sheet) {
        if (sheets.get(index) == sheet) {
            return this;
        }
        List<Sheet> all = new ArrayList<>(sheets);
        all.set(index, sheet);
        return new Book(all);
    }

    /** Says so if it's more than a file can have, so that nothing is put in it that it couldn't be opened with. */
    void check() throws SheetException {
        long cells = 0;
        for (Sheet each : sheets) {
            cells += each.grid().size();
        }
        check(cells, sheets.size());
    }

    static void check(long cells, int sheets) throws SheetException {
        if (cells > MOST_CELLS) {
            throw new SheetException("That's too many cells. The most is " + MOST_CELLS / 1_000_000 + " million in a workbook.");
        }
        if (sheets > MOST_SHEETS) {
            throw new SheetException("That's too many sheets. The most is " + MOST_SHEETS + ".");
        }
    }

    static void checkText(int length) throws SheetException {
        if (length > LONGEST_TEXT) {
            throw new SheetException("That text is too long for one cell. The most is " + LONGEST_TEXT / 1000 + " thousand characters.");
        }
    }
}
