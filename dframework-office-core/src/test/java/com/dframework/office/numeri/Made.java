package com.dframework.office.numeri;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

/** Workbooks for the tests, typed as a person would. */
final class Made {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-30T14:05:09Z"), ZoneOffset.UTC);
    static final Entry BRITISH = new Entry(Marks.POINT, Entry.Order.DAY_FIRST);

    private final Workbook book;

    Made() {
        this(new Workbook(Book.blank(), CLOCK));
    }

    Made(Workbook book) {
        this.book = book;
    }

    Workbook book() {
        return book;
    }

    static Area at(String cells) {
        return Formula.ref(null, cells).area();
    }

    /** Types in one cell after another: "A1", "5", "B1", "=A1*2". */
    Made type(String... all) throws SheetException {
        for (int i = 0; i < all.length; i += 2) {
            type(0, all[i], all[i + 1]);
        }
        return this;
    }

    Entry.Typed type(int sheet, String cell, String text) throws SheetException {
        return book.type(sheet, at(cell).top(), at(cell).left(), text, BRITISH);
    }

    String shows(String cell) {
        return shows(0, cell);
    }

    String shows(int sheet, String cell) {
        return book.shown(sheet, at(cell).top(), at(cell).left(), Marks.POINT);
    }

    String typed(String cell) {
        return book.editing(0, at(cell).top(), at(cell).left(), BRITISH);
    }

    String why(String cell) {
        return book.problem(0, at(cell).top(), at(cell).left());
    }

    /** What a formula comes to, in a sheet with a few things in it. */
    static String answer(String formula) throws SheetException {
        Made made = new Made().type("A1", "1", "A2", "2", "A3", "3", "A4", "four", "A6", "true", "B1", "apple", "B2", "Banana", "B3", "cherry", "B4", "10%", "C1", "\u00a310.10",
                "C2", "\u00a320.20", "D1", "2026-01-31", "D2", "2026-03-01", "E1", "=1/0", "Z9", formula);
        return made.shows("Z9");
    }
}
