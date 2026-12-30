package com.dframework.office.numeri;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dframework.office.numeri.Workbook.Order;
import com.dframework.office.numeri.Workbook.Paste;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What a person does to a workbook. */
class WorkbookTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "12 | 12 | 12", "12.50 | 12.50 | 12.5", "-3 | -3 | -3", "1,234.5 | 1,234.5 | 1234.5", "\u00a31,234.50 | \u00a31,234.50 | 1234.5", "-\u00a35 | -\u00a35 | -5", "12.5% | 12.5% | 12.5%", "5 \u20ac | 5 \u20ac | 5",
        "00123 | 00123 | 00123", "4111111111111111 | 4111111111111111 | 4111111111111111", "+44 20 7946 0000 | +44 20 7946 0000 | +44 20 7946 0000", "true | TRUE | TRUE",
        "2026-12-30 | 2026-12-30 | 2026-12-30", "30/12/2026 | 30/12/2026 | 30/12/2026", "3/4/2026 | 03/04/2026 | 03/04/2026", "30 Dec 2026 | 30 Dec 2026 | 2026-12-30", "31/2/2026 | 31/2/2026 | 31/2/2026", "1/1/26 | 01/01/2026 | 01/01/2026",
        "14:05 | 14:05 | 14:05:00", "36:00 | 36:00:00 | 36:00:00", "2026-12-30 14:05 | 2026-12-30 14:05 | 2026-12-30 14:05:00", "'5 | 5 | '5", "'=A1 | =A1 | '=A1", "hello | hello | hello", "1.2.3 | 1.2.3 | 1.2.3", "1,23 | 1,23 | 1,23",
        "= | = | =", "- | - | -", "1e5 | 100000 | 100000", "$ | $ | $", ".5 | 0.5 | 0.5", "0.10 | 0.10 | 0.1"})
    void whatIsTyped(String typed, String shows, String editing) throws SheetException {
        Made made = new Made().type("A1", typed);
        assertEquals(shows, made.shows("A1"));
        assertEquals(editing, made.typed("A1"));
        Content before = made.book().book().sheet(0).content(0, 0);
        made.type("A1", editing);
        assertEquals(before, made.book().book().sheet(0).content(0, 0), "typed over, it's the same");
    }

    @Test
    void whatCanBeReadInTwoWaysIsAsked() throws SheetException {
        assertEquals(Entry.Ask.DATE_ORDER, Entry.UNSAID.read("3/4/2026", CellFormat.USUAL).ask());
        assertEquals(new Value.Text("3/4/2026"), Entry.UNSAID.read("3/4/2026", CellFormat.USUAL).content());
        assertEquals(Entry.Ask.DECIMAL_MARK, Entry.UNSAID.read("1,234", CellFormat.USUAL).ask());
        assertEquals(Entry.Ask.DECIMAL_MARK, Entry.UNSAID.read("1,5", CellFormat.USUAL).ask());
        assertEquals(Entry.Ask.DECIMAL_MARK, Entry.UNSAID.read("1.250,50", CellFormat.USUAL).ask());
        assertEquals(new Value.Number(new java.math.BigDecimal("1250.5")), Entry.UNSAID.read("1,250.50", CellFormat.USUAL).content());
        assertEquals(new Value.Number(new java.math.BigDecimal("1234567")), Entry.UNSAID.read("1,234,567", CellFormat.USUAL).content());
        assertNull(Entry.UNSAID.read("Smith, J", CellFormat.USUAL).ask());
        assertNull(Entry.UNSAID.read("1.5", CellFormat.USUAL).ask());
        Entry american = new Entry(Marks.POINT, Entry.Order.MONTH_FIRST);
        Entry german = new Entry(Marks.COMMA, Entry.Order.DAY_FIRST);
        assertEquals(new Value.Number(Numbers.read("1234")), american.read("1,234", CellFormat.USUAL).content());
        assertEquals(new Value.Number(Numbers.read("1.234")), german.read("1,234", CellFormat.USUAL).content());
        assertEquals(new Value.Number(Numbers.read("1234.5")), german.read("1.234,5", CellFormat.USUAL).content());
        assertEquals(new Value.Number(Dates.number(java.time.LocalDate.of(2026, 3, 4))), american.read("3/4/2026", CellFormat.USUAL).content());
        assertEquals(DateShape.DOTS, german.read("30.12.2026", CellFormat.USUAL).looks().date());
        assertEquals("1.234,50", NumberFormat.number(2, true).show(new Value.Number(Numbers.read("1234.5")), Marks.COMMA));
    }

    @Test
    void moneyAddsUp() throws SheetException {
        Made made = new Made();
        for (int i = 1; i <= 1000; i++) {
            made.type("A" + i, "\u00a30.10");
        }
        made.type("B1", "=SUM(A1:A1000)", "B2", "=B1=100", "B3", "=ROUND(B1*17.5%,2)");
        assertEquals("\u00a3100.00", made.shows("B1"));
        assertEquals("TRUE", made.shows("B2"));
        assertEquals("\u00a317.50", made.shows("B3"));
    }

    @Test
    void undoAndRedo() throws SheetException {
        Made made = new Made().type("A1", "1", "B1", "=A1*2");
        Workbook book = made.book();
        assertTrue(book.changed());
        book.saved(book.book());
        made.type("A1", "5");
        assertEquals("10", made.shows("B1"));
        book.undo();
        assertEquals("2", made.shows("B1"));
        assertFalse(book.changed());
        assertEquals(Made.at("A1"), book.last());
        book.redo();
        assertEquals("10", made.shows("B1"));
        book.undo();
        made.type("A1", "7");
        assertFalse(book.canRedo());
        while (book.canUndo()) {
            book.undo();
        }
        assertEquals(Book.blank(), book.book());
    }

    @Test
    void copiedReferencesMoveAndFixedOnesDont() throws SheetException {
        Made made = new Made().type("A1", "1", "A2", "2", "B1", "10", "C1", "=A1*$B$1+A$1+$A1");
        Clip clip = made.book().copy(0, Made.at("C1"));
        made.book().paste(clip, 0, Made.at("D2"), Paste.ALL);
        assertEquals("=B2*$B$1+B$1+$A2", made.typed("D2"));
        made.book().fillDown(0, Made.at("C1:C3"));
        assertEquals("=A3*$B$1+A$1+$A3", made.typed("C3"));
        assertEquals("23", made.shows("C2"));
        made.book().paste(clip, 0, Made.at("A5"), Paste.ALL);
        assertEquals("=#REF!*$B$1+#REF!+$A5", made.typed("A5"));
        made.book().paste(clip, 0, Made.at("F1"), Paste.VALUES);
        assertEquals("12", made.typed("F1"));
        // One row fills a taller place.
        made.book().paste(made.book().copy(0, Made.at("A1:B1")), 0, Made.at("H1:I4"), Paste.ALL);
        assertEquals("10", made.shows("I4"));
        made.book().fillRight(0, Made.at("H1:K1"));
        assertEquals("1", made.shows("K1"));
    }

    @Test
    void movedCellsAreFollowed() throws SheetException {
        Made made = new Made().type("A1", "1", "A2", "=A1+1", "B1", "=A2*2", "B2", "=SUM(A1:A2)");
        made.book().addSheet(0);
        made.type(1, "A1", "=Sheet1!A2");
        made.book().move(0, Made.at("A1:A2"), 0, 4, 3);
        assertEquals("=D5+1", made.typed("D6"));
        assertEquals("=D6*2", made.typed("B1"));
        assertEquals("=SUM(D5:D6)", made.typed("B2"));
        assertEquals("2", made.shows(1, "A1"));
        made.book().move(0, Made.at("D6"), 1, 9, 0);
        assertEquals("=Sheet1!D5+1", ((Formula) made.book().book().sheet(1).content(9, 0)).source());
        assertEquals("=Sheet2!A10*2", made.typed("B1"));
        assertEquals("=A10", ((Formula) made.book().book().sheet(1).content(0, 0)).source());
        assertEquals("4", made.shows("B1"));
        made.book().undo();
        made.book().undo();
        assertEquals("=A2*2", made.typed("B1"));
    }

    @Test
    void rowsAndColumnsComeAndGo() throws SheetException {
        Made made = new Made().type("A1", "1", "A2", "2", "A3", "3", "B1", "=SUM(A1:A3)", "B2", "=A3", "B3", "=SUM(A:A)", "C1", "=SUM($A$2:$A$3)");
        Workbook book = made.book();
        book.height(0, 2, 2, 40.0);
        book.freeze(0, 2, 1);
        book.insertRows(0, 1, 2);
        assertEquals("=SUM(A1:A5)", made.typed("B1"));
        assertEquals("=A5", made.typed("B4"));
        assertEquals("=SUM(A:A)", made.typed("B5"));
        assertEquals("=SUM($A$4:$A$5)", made.typed("C1"));
        assertEquals(40, book.book().sheet(0).height(4));
        assertEquals(4, book.book().sheet(0).frozenRows());
        book.deleteRows(0, 1, 3);
        assertEquals("=SUM(A1:A2)", made.typed("B1"));
        assertEquals("=SUM($A$2:$A$2)", made.typed("C1"));
        assertEquals("4", made.shows("B1"));
        book.deleteRows(0, 1, 1);
        assertEquals("=#REF!", made.typed("C1").replace("SUM(", "").replace(")", ""));
        book.undo();
        book.insertColumns(0, 0, 1);
        assertEquals("=SUM(B1:B2)", made.typed("C1"));
        book.deleteColumns(0, 1, 1);
        assertEquals("=SUM(#REF!)", made.typed("B1"));
        assertEquals("#REF!", made.shows("B1"));
        book.type(0, Area.ROWS - 1, 0, "end", Entry.UNSAID);
        assertThrows(SheetException.class, () -> book.insertRows(0, 0, 1));
    }

    @Test
    void sheets() throws SheetException {
        Made made = new Made().type("A1", "5");
        Workbook book = made.book();
        assertEquals(1, book.addSheet(0));
        made.type(1, "A1", "=Sheet1!A1*2");
        book.renameSheet(0, "My costs");
        assertEquals("='My costs'!A1*2", ((Formula) book.book().sheet(1).content(0, 0)).source());
        assertThrows(SheetException.class, () -> book.renameSheet(1, "MY COSTS"));
        assertThrows(SheetException.class, () -> book.renameSheet(1, "a/b"));
        assertThrows(SheetException.class, () -> book.renameSheet(1, " "));
        book.renameSheet(0, "O'Neil");
        assertEquals("='O''Neil'!A1*2", ((Formula) book.book().sheet(1).content(0, 0)).source());
        book.moveSheet(0, 1);
        assertEquals("10", made.shows(0, "A1"));
        book.deleteSheet(1);
        assertEquals("#REF!", made.shows(0, "A1"));
        assertThrows(SheetException.class, () -> book.deleteSheet(0));
        book.undo();
        assertEquals("10", made.shows(0, "A1"));
    }

    @Test
    void sorting() throws SheetException {
        Made made = new Made().type("A1", "Name", "B1", "Age", "C1", "Next", "A2", "Zo\u00eb", "B2", "30", "C2", "=B2+1", "A3", "adam", "B3", "=20+5", "C3", "=B3+$B$2", "A4", "Bea", "A5", "bob", "B5", "old", "C5", "=B$1");
        made.book().sort(0, Made.at("A1:C9"), List.of(new Order(0, false)), true);
        assertEquals("adam,Bea,bob,Zo\u00eb", String.join(",", made.shows("A2"), made.shows("A3"), made.shows("A4"), made.shows("A5")));
        assertEquals("=B5+1", made.typed("C5"));
        assertEquals("=B2+$B$2", made.typed("C2"));
        assertEquals("Name", made.shows("A1"));
        made.book().sort(0, Made.at("A2:C5"), List.of(new Order(1, true)), false);
        assertEquals("old,30,25,", String.join(",", made.shows("B2"), made.shows("B3"), made.shows("B4"), made.shows("B5")));
        made.book().undo();
        made.book().undo();
        assertEquals("Zo\u00eb", made.shows("A2"));
    }

    @Test
    void findAndReplace() throws SheetException {
        Made made = new Made().type("A1", "cat", "A2", "Concat", "A3", "=A1&\"cat\"", "A4", "120", "A5", "=1/4");
        assertEquals(3, made.book().find(new Seek("cat", false, false), Marks.POINT).size());
        assertEquals(1, made.book().find(new Seek("cat", true, true), Marks.POINT).size());
        assertEquals(1, made.book().find(new Seek("0.25", true, true), Marks.POINT).size());
        Workbook.Done done = made.book().replace(new Seek("cat", true, false), "dog", null);
        assertEquals(3, done.count());
        assertEquals("dogdog", made.shows("A3"));
        done = made.book().replace(new Seek("2", true, false), "x", null);
        assertEquals("120", made.shows("A4"), "a number stays one");
        assertEquals(1 + 1, done.skipped());
        assertEquals(0, done.count());
        made.book().replace(new Seek("20", true, false), "3$", List.of(new Seek.Found(0, 3, 0)));
        assertEquals("120", made.shows("A4"));
    }

    @Test
    void howCellsLook() throws SheetException {
        Made made = new Made().type("A1", "1234.5", "B2", "x");
        Workbook book = made.book();
        book.format(0, Made.at("A1"), each -> each.with(NumberFormat.money("\u00a3", 2)).withBold(true));
        assertEquals("\u00a31,234.50", made.shows("A1"));
        book.format(0, Made.at("B:B"), each -> each.withItalic(true));
        assertTrue(book.book().sheet(0).format(1, 1).italic());
        made.type("B9", "typed later");
        assertTrue(book.book().sheet(0).format(8, 1).italic());
        book.format(0, Made.at("5:5"), each -> each.withBold(true));
        made.type("C5", "5");
        assertTrue(book.book().sheet(0).format(4, 2).bold());
        book.format(0, Made.at("C:C"), each -> each.withItalic(true));
        assertTrue(book.book().sheet(0).format(4, 2).bold() && book.book().sheet(0).format(4, 2).italic());
        book.format(0, Made.at("C1:D2"), each -> each.withFill(0xFFFF00));
        assertEquals(0xFFFF00, book.book().sheet(0).format(1, 3).fill());
        made.book().clear(0, Made.at("A1:D9"));
        assertEquals("", made.shows("A1"));
        assertTrue(book.book().sheet(0).format(0, 0).bold(), "how it looks stays");
        assertEquals("-0.05", NumberFormat.number(2, false).show(new Value.Number(Numbers.read("-0.049")), Marks.POINT));
        assertEquals("0.00", NumberFormat.number(2, false).show(new Value.Number(Numbers.read("-0.001")), Marks.POINT));
        assertEquals("\u00a30", NumberFormat.money("\u00a3", 0).show(new Value.Number(Numbers.read("-0.4")), Marks.POINT));
    }

    @Test
    void theStatusLine() throws SheetException {
        Made made = new Made().type("A1", "\u00a31.10", "A2", "\u00a32.20", "A3", "word");
        Summary summary = made.book().summary(0, List.of(Made.at("A1:A9"), Made.at("A2:B3")));
        assertEquals(3, summary.filled());
        assertEquals(2, summary.numbers());
        assertEquals("\u00a33.30", NumberFormat.GENERAL.show(summary.sum(), Marks.POINT));
        assertEquals("\u00a31.65", NumberFormat.GENERAL.show(summary.average(), Marks.POINT));
        assertNull(made.book().summary(0, List.of(Made.at("C1:C9"))).sum());
    }

    @Test
    void textToAndFromOtherPrograms() throws SheetException {
        Made made = new Made().type("A1", "a\tb", "B1", "2.50", "A2", "say \"hi\"", "B2", "=B1*2");
        String text = made.book().text(0, Made.at("A1:B2"), Marks.POINT);
        assertEquals("\"a\tb\"\t2.50\nsay \"hi\"\t5\n", text);
        Workbook.Done done = made.book().pasteText("x\t00123\t=1+1\r\n\"two\nlines\"\t\u00a35.00\t3/4/2026\r\n", 0, 4, 0, Entry.UNSAID);
        assertEquals(Made.at("A5:C6"), done.where());
        assertEquals(1, done.skipped());
        assertEquals("00123", made.shows("B5"));
        assertEquals(new Value.Text("=1+1"), made.book().book().sheet(0).content(4, 2));
        assertEquals("two\nlines", made.shows("A6"));
        assertEquals("\u00a35.00", made.shows("B6"));
    }

    @Test
    void nothingChangesIfItCantAllBeDone() throws SheetException {
        Made made = new Made().type("A1", "1");
        Book before = made.book().book();
        assertThrows(SheetException.class, () -> made.type("A1", "=1+"));
        assertThrows(SheetException.class, () -> made.book().paste(made.book().copy(0, Made.at("A1:B2")), 0, Area.of(Area.ROWS - 1, 0), Paste.ALL));
        assertThrows(SheetException.class, () -> made.type("A1", "x".repeat(Book.LONGEST_TEXT + 1)));
        assertEquals(before, made.book().book());
        Made doubling = new Made().type("A1", "xxxxxxxxxxxxxxxx");
        for (int i = 2; i < 60; i++) {
            doubling.type("A" + i, "=A" + (i - 1) + "&A" + (i - 1));   // without a limit, more letters than there's memory for
        }
        assertEquals("#VALUE!", doubling.shows("A59"));
    }
}
