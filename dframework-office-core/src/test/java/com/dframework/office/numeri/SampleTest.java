package com.dframework.office.numeri;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The file for trying in other programs, and what LibreOffice made of it. */
class SampleTest {

    /** Budget, dates and functions, each beside what it should come to. */
    static Workbook sample() throws SheetException {
        Made made = new Made();
        Workbook book = made.book();
        book.renameSheet(0, "Budget");
        String[][] rows = {{"Item", "Price", "How many", "Cost", "Share"}, {"Paper", "\u00a34.99", "12", "=B2*C2", "=D2/D$6"}, {"Ink", "\u00a319.10", "3", "=B3*C3", "=D3/D$6"},
            {"Pens", "\u00a30.10", "300", "=B4*C4", "=D4/D$6"}, {"Refund", "-\u00a35.00", "1", "=B5*C5", "=D5/D$6"}, {"Total", "", "=SUM(C2:C5)", "=SUM(D2:D5)", "=SUM(E2:E5)"}};
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length; column++) {
                made.type(0, Area.name(row, column), rows[row][column]);
            }
        }
        book.format(0, Made.at("A1:E1"), each -> each.withBold(true).withFill(0xDDEEFF).withAlign(CellFormat.Align.CENTRE));
        book.format(0, Made.at("A6:E6"), each -> each.withBold(true).withBorders(new CellFormat.Borders(new CellFormat.Edge(CellFormat.Weight.MEDIUM, 0), null, null, null)));
        book.format(0, Made.at("E2:E6"), each -> each.with(NumberFormat.percent(1)));
        book.width(0, 0, 0, 110.0);
        book.freeze(0, 1, 1);
        book.addSheet(0);
        book.renameSheet(1, "Answers");
        String[] formulas = {"=0.1+0.2", "=0.1+0.2=0.3", "=2^3^2", "=-2^2", "=10%*50", "=SUM(Budget!C2:C5)", "=AVERAGE(Budget!C2:C5)", "=MIN(Budget!C2:C5)", "=MAX(Budget!C2:C5)", "=COUNT(Budget!A2:C5)",
            "=COUNTA(Budget!A1:E6)", "=ROUND(2.675,2)", "=ROUND(-2.5,0)", "=ABS(-4.2)", "=IF(1<2,\"yes\",\"no\")", "=AND(TRUE,1<2)", "=OR(FALSE,1>2)", "=NOT(FALSE)", "=IFERROR(1/0,\"none\")",
            "=SUMIF(Budget!C2:C5,\">2\")", "=COUNTIF(Budget!A2:A5,\"P*\")", "=VLOOKUP(\"Ink\",Budget!A2:D5,3,FALSE)", "=CONCAT(\"a\",\"b\",\"c\")", "=LEFT(\"hello\",2)", "=RIGHT(\"hello\",3)", "=MID(\"hello\",2,3)",
            "=LEN(\"caf\u00e9\")", "=UPPER(\"caf\u00e9\")", "=LOWER(\"ABC\")", "=TRIM(\"  a   b \")", "=DATE(2026,12,30)", "=YEAR(A31)", "=MONTH(A31)", "=DAY(A31)", "=A31-DATE(2026,1,1)", "=1/0", "=\"four\"*2",
            "=VLOOKUP(\"Glue\",Budget!A2:D5,3,FALSE)", "=\"n: \"&1/4", "='Budget'!$D$6*2"};
        for (int i = 0; i < formulas.length; i++) {
            book.put(1, i, 0, Cell.of(Formula.of(formulas[i])));
            book.put(1, i, 1, Cell.of(new Value.Text(formulas[i])));
        }
        book.width(1, 1, 1, 260.0);
        book.addSheet(1);
        book.renameSheet(2, "O'Neil's caf\u00e9");
        String[] typed = {"00123", "4111111111111111", "30/12/2026", "2026-12-30 14:05", "14:05", "36:00", "12.5%", "5 \u20ac", "1,234.5", "true", "'=not a formula", "\u03a9 \u0416 \uD83D\uDE00"};
        for (int i = 0; i < typed.length; i++) {
            made.type(2, "A" + (i + 1), typed[i]);
        }
        return book;
    }

    /** What DNumeri writes now is what's in docs/office. If it's meant to be different, copy build/dnumeri-sample.ods over it. */
    @Test
    void theSampleIsWhatDNumeriWritesNow() throws IOException {
        byte[] now = BookFile.write(sample());
        Files.write(Files.createDirectories(Path.of("build")).resolve("dnumeri-sample.ods"), now);
        Workbook kept = new Workbook(BookFile.read(Files.readAllBytes(Path.of("..", "docs", "office", "dnumeri-sample.ods"))).book(), Made.CLOCK);
        assertArrayEquals(now, BookFile.write(kept));
    }

    /** The sample, opened by LibreOffice 26.8 and saved by it. */
    @Test
    void whatLibreOfficeSavesIsRead() throws IOException {
        Workbook ours = sample();
        try (InputStream in = SampleTest.class.getResourceAsStream("libreoffice.ods")) {
            Opened opened = BookFile.read(in.readAllBytes());
            assertEquals("", opened.message());
            Workbook theirs = new Workbook(opened.book(), Made.CLOCK);
            assertEquals(ours.book().sheets().stream().map(Sheet::name).toList(), opened.book().sheets().stream().map(Sheet::name).toList());
            for (int sheet = 0; sheet < 3; sheet++) {
                int at = sheet;
                ours.book().sheet(sheet).grid().each((row, column, cell) -> {
                    String where = ours.book().sheet(at).name() + " " + Area.name(row, column);
                    assertEquals(cell.content(), opened.book().sheet(at).content(row, column), where);
                    assertEquals(ours.shown(at, row, column, Marks.POINT), theirs.shown(at, row, column, Marks.POINT), where);
                });
            }
            assertEquals(List.of(1, 1), List.of(opened.book().sheet(0).frozenRows(), opened.book().sheet(0).frozenColumns()));
            assertTrue(opened.book().sheet(0).format(0, 0).bold());
            assertEquals(0xDDEEFF, opened.book().sheet(0).format(0, 0).fill());
        }
    }
}
