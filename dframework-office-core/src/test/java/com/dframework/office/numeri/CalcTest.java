package com.dframework.office.numeri;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Only what needs it is worked out again, in the right order, and nothing hangs. */
class CalcTest {

    private static Workbook filled(int rows, String first, java.util.function.IntFunction<String> formula) throws SheetException {
        Grid.Change grid = Grid.EMPTY.change();
        grid.set(0, 0, Cell.of(first.startsWith("=") ? Formula.of(first) : new Value.Number(Numbers.read(first))));
        for (int row = 1; row < rows; row++) {
            grid.set(row, 0, Cell.of(Formula.of(formula.apply(row))));
        }
        return new Workbook(new Book(List.of(Sheet.empty("Sheet1").with(grid.done()))), Made.CLOCK);
    }

    @Test
    void onlyWhatDependsOnACellIsWorkedOutAgain() throws SheetException {
        Made made = new Made().type("A1", "1", "A2", "2", "B1", "=A1*2", "B2", "=A2*2", "C1", "=B1+1", "D1", "=SUM(B1:B2)", "E9", "=SUM(A5:A8)");
        made.type("A1", "10");
        assertEquals(3, made.book().calc().worked());
        assertEquals("21", made.shows("C1"));
        assertEquals("24", made.shows("D1"));
        made.type("A6", "5");
        assertEquals(1, made.book().calc().worked());
        assertEquals("5", made.shows("E9"));
        made.type("Z1", "5");
        assertEquals(0, made.book().calc().worked());
    }

    @Test
    void aFormulaInAChangedCellLetsGoOfWhatItNeeded() throws SheetException {
        Made made = new Made().type("A1", "1", "B1", "=A1+SUM(A1:A9)", "B1", "=C1", "A1", "5");
        assertEquals(0, made.book().calc().worked());
        made.type("C1", "7");
        assertEquals("7", made.shows("B1"));
        made.type("B1", "plain", "C1", "8");
        assertEquals("plain", made.shows("B1"));
    }

    @Test
    void aLongChain() throws SheetException {
        Workbook book = filled(200_000, "1", row -> "=A" + row + "+1");
        assertEquals("200000", book.shown(0, 199_999, 0, Marks.POINT));
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> book.type(0, 0, 0, "101", Entry.UNSAID));
        assertEquals("200100", book.shown(0, 199_999, 0, Marks.POINT));
        assertEquals(199_999, book.calc().worked());
    }

    @Test
    void circlesAreReportedAndDontHang() throws SheetException {
        Made made = new Made().type("A1", "=A1", "B1", "=C1+1", "C1", "=D1+1", "D1", "=B1+1", "E1", "=SUM(E1:E5)", "F1", "=D1*2", "G1", "=IFERROR(F1,\"mended\")", "H1", "5", "I1", "=H1");
        for (String each : List.of("A1", "B1", "C1", "D1", "E1", "F1")) {
            assertEquals("#CIRCLE!", made.shows(each), each);
        }
        assertEquals("mended", made.shows("G1"));
        assertEquals("5", made.shows("I1"));
        made.type("D1", "1");
        assertEquals("3", made.shows("B1"));
        assertEquals("2", made.shows("F1"));
        assertEquals("2", made.shows("G1"));
        // A circle of a whole column.
        Workbook book = filled(50_000, "=A50000", row -> "=A" + row + "+1");
        assertEquals("#CIRCLE!", book.shown(0, 25_000, 0, Marks.POINT));
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> book.type(0, 0, 0, "1", Entry.UNSAID));
        assertEquals("50000", book.shown(0, 49_999, 0, Marks.POINT));
    }

    @Test
    void moreWorkThanThereCanBeIsGivenUp() throws SheetException {
        Made made = new Made().type("A1", "1", "A2", "2", "B1", "=SUM(A:A)");
        made.book().calc().mostWork(3);
        made.type("A1", "5");
        assertEquals("#TOOMUCH!", made.shows("B1"));
        made.book().calc().mostWork(Calc.MOST_WORK);
        made.type("A1", "6");
        assertEquals("8", made.shows("B1"));
    }

    @Test
    void theTimeMovesOnWithEachChange() throws SheetException {
        Instant[] now = {Instant.parse("2026-12-30T10:00:00Z")};
        Clock clock = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now[0];
            }
        };
        Made made = new Made(new Workbook(Book.blank(), clock)).type("A1", "=NOW()", "A2", "=DAY(A1)");
        now[0] = Instant.parse("2026-12-31T11:30:00Z");
        made.book().again();
        assertEquals("2026-12-31 11:30", made.shows("A1"));
        assertEquals("31", made.shows("A2"));
    }

    /** Changes made one at a time come to the same as working out everything afresh. */
    @Test
    void theSameAsWorkingItAllOutAgain() throws SheetException {
        Random random = new Random(7);
        Made made = new Made();
        made.book().addSheet(0);
        for (int i = 0; i < 3000; i++) {
            int sheet = random.nextInt(2);
            String cell = Area.name(random.nextInt(12), random.nextInt(6));
            String other = (random.nextInt(4) == 0 ? "Sheet" + (1 + random.nextInt(2)) + "!" : "") + Area.name(random.nextInt(12), random.nextInt(6));
            String range = Area.name(random.nextInt(12), random.nextInt(6)) + ":" + Area.name(random.nextInt(12), random.nextInt(6));
            made.type(sheet, cell, switch (random.nextInt(9)) {
                case 0, 1, 2 -> String.valueOf(random.nextInt(100));
                case 3 -> "";
                case 4 -> "=" + other + "+1";
                case 5 -> "=SUM(" + range + ")";
                case 6 -> "=IFERROR(" + other + "/2,COUNT(" + range + "))";
                case 7 -> "=COUNTIF(" + range + ",\">5\")&\"x\"";
                default -> "=IF(" + other + ">9," + other + ",3)";
            });
            switch (random.nextInt(60)) {
                case 0 -> made.book().insertRows(sheet, random.nextInt(12), 1);
                case 1 -> made.book().deleteRows(sheet, random.nextInt(12), 1);
                case 2 -> made.book().undo();
                case 3 -> made.book().sort(sheet, Made.at("A1:C9"), List.of(new Workbook.Order(0, true)), false);
                case 4 -> made.book().move(sheet, Made.at("A1:B2"), 1 - sheet, 4, 1);
                default -> { }
            }
            if (i % 10 == 0) {
                Workbook afresh = new Workbook(made.book().book(), Made.CLOCK);
                for (int s = 0; s < 2; s++) {
                    int at = s;
                    made.book().book().sheet(s).grid().each((row, column, c) -> assertEquals(afresh.value(at, row, column), made.book().value(at, row, column),
                            () -> made.book().book().sheet(at).name() + " " + Area.name(row, column) + " " + c.content()));
                }
            }
        }
        assertTrue(made.book().canUndo());
    }
}
