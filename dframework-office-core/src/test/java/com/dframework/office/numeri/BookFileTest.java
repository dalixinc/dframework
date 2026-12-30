package com.dframework.office.numeri;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dframework.office.numeri.CellFormat.Align;
import com.dframework.office.numeri.CellFormat.Borders;
import com.dframework.office.numeri.CellFormat.Edge;
import com.dframework.office.numeri.CellFormat.Weight;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Files, good and bad. */
class BookFileTest {

    private static final String TOP = "<?xml version=\"1.0\"?><office:document-content xmlns:office=\"urn:oasis:names:tc:opendocument:xmlns:office:1.0\""
            + " xmlns:table=\"urn:oasis:names:tc:opendocument:xmlns:table:1.0\" xmlns:text=\"urn:oasis:names:tc:opendocument:xmlns:text:1.0\""
            + " xmlns:style=\"urn:oasis:names:tc:opendocument:xmlns:style:1.0\" xmlns:draw=\"urn:oasis:names:tc:opendocument:xmlns:drawing:1.0\""
            + " xmlns:number=\"urn:oasis:names:tc:opendocument:xmlns:datastyle:1.0\"><office:body><office:spreadsheet>";
    private static final String END = "</office:spreadsheet></office:body></office:document-content>";

    static byte[] zip(Map<String, String> parts) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> each : parts.entrySet()) {
                zip.putNextEntry(new ZipEntry(each.getKey()));
                zip.write(each.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return out.toByteArray();
    }

    private static Opened sheet(String inside) throws IOException {
        return BookFile.read(zip(Map.of("content.xml", TOP + "<table:table table:name=\"S\">" + inside + "</table:table>" + END)));
    }

    private static Workbook again(Workbook book) throws IOException {
        Opened opened = BookFile.read(BookFile.write(book));
        assertEquals(List.of(), opened.lost());
        assertEquals(book.book(), opened.book());
        return new Workbook(opened.book(), Made.CLOCK);
    }

    /** One of everything. */
    static Workbook everything() throws SheetException {
        Made made = new Made().type("A1", "Caf\u00e9 \u03a9\u03bc\u03ad\u03b3\u03b1 \u0416\u0443\u043a \uD83D\uDE00", "A2", "00123", "A3", "  two  spaces ", "A4", "0.10", "A5", "\u00a31,234.50", "A6", "12.5%", "A7",
                "30/12/2026", "A8", "2026-12-30 14:05", "A9", "14:05:09", "A10", "36:00", "A11", "true", "A12", "12345678901234567890.123456789", "A13", "1/2/1066", "A14", "-0.000000000000000000001",
                "B1", "=SUM(A4:A6)*2", "B2", "=IF(A11,\"it's <so> & \"\"so\"\"\",CONCAT(A1:A3))", "B3", "=1/0", "B4", "=TODAY()", "B5", "=A5*2", "B6", "=$A$4+A$5+$A6", "B7", "=SUM(A:A,2:3)", "B8", "=NPV(1,2)",
                "B9", "=A11", "B10", "=TRUE", "B11", "=\"line\"&\"\"", "B12", "=#REF!+1", "B13", "=1/3", "B14", "=A8-A7");
        Workbook book = made.book();
        book.put(0, 14, 0, new Cell(new Value.Text("one\ntwo\tthree\n"), CellFormat.USUAL));
        book.put(0, 15, 0, new Cell(new Value.Number(Numbers.read("46021.123456789012")), CellFormat.USUAL.with(NumberFormat.date(DateShape.DATE_AND_TIME))));
        book.addSheet(0);
        book.renameSheet(1, "O'Neil & sons");
        made.type(1, "C3", "='Sheet1'!A4+1");
        made.type(0, "C1", "=SUM('O''Neil & sons'!A1:C9)");
        for (DateShape each : DateShape.values()) {
            book.put(1, 20 + each.ordinal(), 0, new Cell(new Value.Number(Numbers.read("46021.5")), CellFormat.USUAL.with(NumberFormat.date(each))));
        }
        book.put(1, 40, 0, new Cell(new Value.Number(Numbers.read("-12.5")), CellFormat.USUAL.with(new NumberFormat(NumberFormat.Kind.MONEY, 2, true, "\u20ac", true, null))));
        book.put(1, 41, 0, new Cell(new Value.Text("5"), CellFormat.USUAL.with(NumberFormat.TEXT)));
        book.format(0, Made.at("D1:D3"), each -> each.withBold(true).withItalic(true).withColour(0xCC0000).withFill(0xFFFFCC).withAlign(Align.CENTRE)
                .withBorders(new Borders(new Edge(Weight.THIN, 0), new Edge(Weight.MEDIUM, 0xFF0000), new Edge(Weight.THICK, 0x00FF00), null)));
        book.format(0, Made.at("F:G"), each -> each.with(NumberFormat.number(3, true)).withAlign(Align.LEFT));
        book.format(0, Made.at("30:31"), each -> each.withFill(0x112233));
        made.type("F2", "5", "G30", "6");
        book.format(0, Made.at("F3"), each -> CellFormat.USUAL);
        book.width(0, 1, 2, 120.5);
        book.height(0, 4, 4, 33.0);
        book.freeze(0, 1, 2);
        book.freeze(1, 3, 0);
        return book;
    }

    @Test
    void everythingIsTheSameAgain() throws IOException {
        Workbook book = everything();
        Workbook again = again(book);
        for (int sheet = 0; sheet < 2; sheet++) {
            int at = sheet;
            book.book().sheet(sheet).grid().each((row, column, cell) ->
                    assertEquals(book.shown(at, row, column, Marks.POINT), again.shown(at, row, column, Marks.POINT), () -> Area.name(row, column)));
        }
        assertArrayEquals(BookFile.write(book), BookFile.write(again));
        again(new Workbook(Book.blank()));
    }

    @Test
    void savedBesideTheOldFileAndSwapped(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("a.ods");
        Files.writeString(file, "old");
        Workbook book = new Made().type("A1", "5").book();
        BookFile.save(book, file);
        assertEquals(book.book(), BookFile.read(BookFile.bytes(file)).book());
        assertThrows(SheetException.class, () -> BookFile.saveCsv(new Made().type("A1", "\u0416").book(), 0, file, Csv.Form.USUAL.with(StandardCharsets.ISO_8859_1), Csv.Guard.AS_IS));
        assertEquals(book.book(), BookFile.read(BookFile.bytes(file)).book());
        try (var all = Files.list(folder)) {
            assertEquals(1, all.count());
        }
    }

    // Files from other programs

    @Test
    void whatCantBeKeptIsSaid() throws IOException {
        Opened opened = sheet("<table:table-row><table:table-cell table:number-columns-spanned=\"2\" office:value-type=\"string\"><office:annotation><text:p>note</text:p></office:annotation>"
                + "<text:p>a <text:a>link</text:a></text:p></table:table-cell><table:covered-table-cell/><table:table-cell table:formula=\"of:={1;2}\" office:value-type=\"float\" office:value=\"7\"><text:p>7</text:p>"
                + "</table:table-cell><table:table-cell table:formula=\"of:=NPV([.A1];2)\" office:value-type=\"float\" office:value=\"7\"><text:p>7</text:p></table:table-cell>"
                + "<table:table-cell table:formula=\"of:=['file:///etc/passwd'#$Sheet1.A1]\" office:value-type=\"float\" office:value=\"8\"/></table:table-row>"
                + "<table:shapes><draw:frame><draw:object/></draw:frame></table:shapes>");
        assertEquals(List.of(NotKept.FORMULAS, NotKept.CHARTS, NotKept.NOTES, NotKept.MERGED, NotKept.LINKS, NotKept.OUTSIDE), opened.lost().stream().sorted().toList());
        assertEquals(List.of("NPV"), opened.unknown());
        assertTrue(opened.message().startsWith("This file uses functions that DNumeri doesn't have: NPV."));
        Workbook book = new Workbook(opened.book(), Made.CLOCK);
        assertEquals("a link", book.shown(0, 0, 0, Marks.POINT));
        assertEquals("7", book.shown(0, 0, 2, Marks.POINT), "what it last came to is kept");
        assertEquals("=NPV(A1,2)", ((Formula) opened.book().sheet(0).content(0, 3)).source());
        assertEquals("8", book.shown(0, 0, 4, Marks.POINT));
        assertTrue(NotKept.message(opened.lost()).contains("save it under another name"));
        assertEquals("", NotKept.message(List.of()));
    }

    @Test
    void namesForCellsBecomeTheCells() throws IOException {
        Opened opened = BookFile.read(zip(Map.of("content.xml", TOP + "<table:table table:name=\"S\"><table:table-row><table:table-cell office:value-type=\"float\" office:value=\"4\"/>"
                + "<table:table-cell table:formula=\"of:=Rate*2\" office:value-type=\"float\" office:value=\"8\"/></table:table-row></table:table><table:named-expressions><table:named-range table:name=\"rate\""
                + " table:cell-range-address=\"$S.$A$1\"/></table:named-expressions>" + END)));
        assertEquals("=S!$A$1*2", ((Formula) opened.book().sheet(0).content(0, 1)).source());
        assertEquals(List.of(NotKept.NAMES), opened.lost());
    }

    // Files that mean harm

    @Test
    void outsideEntitiesAreRefused(@TempDir Path folder) throws IOException {
        Path secret = Files.writeString(folder.resolve("secret"), "the secret");
        String xml = TOP.replace("<office:document-content", "<!DOCTYPE x [<!ENTITY e SYSTEM \"" + secret.toUri() + "\">]><office:document-content")
                + "<table:table table:name=\"S\"><table:table-row><table:table-cell office:value-type=\"string\"><text:p>&e;</text:p></table:table-cell></table:table-row></table:table>" + END;
        assertThrows(SheetException.class, () -> BookFile.read(zip(Map.of("content.xml", xml))));
        String growing = TOP.replace("<office:document-content", "<!DOCTYPE x [<!ENTITY a \"aaaaaaaaaa\"><!ENTITY b \"&a;&a;&a;&a;&a;&a;&a;&a;&a;\">]><office:document-content") + "<text:p>&b;</text:p>" + END;
        assertThrows(SheetException.class, () -> BookFile.read(zip(Map.of("content.xml", growing))));
        assertThrows(SheetException.class, () -> BookFile.read(zip(Map.of("content.xml", TOP + END, "styles.xml", growing))));
    }

    @Test
    void aSmallFileCannotBecomeAHugeOne() throws IOException {
        String many = "<table:table-row table:number-rows-repeated=\"1048576\"><table:table-cell table:number-columns-repeated=\"16384\" office:value-type=\"float\" office:value=\"1\"/></table:table-row>";
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> assertThrows(SheetException.class, () -> sheet(many)));
        assertThrows(SheetException.class, () -> sheet("<table:table-row table:number-rows-repeated=\"99999999999\"><table:table-cell office:value-type=\"float\" office:value=\"1\"/></table:table-row>"
                .repeat(2)));
        assertThrows(SheetException.class, () -> sheet("<table:table-row><table:table-cell office:value-type=\"string\"><text:p>" + "<text:s text:c=\"2000000000\"/>".repeat(1000) + "</text:p></table:table-cell></table:table-row>"));
        // Millions of empty cells that only have a colour are left out.
        Opened opened = sheet("<table:table-row table:number-rows-repeated=\"1000\"><table:table-cell table:style-name=\"x\" table:number-columns-repeated=\"9000\"/><table:table-cell/></table:table-row>");
        assertTrue(opened.book().sheet(0).grid().size() <= 500_000);
        StringBuilder sheets = new StringBuilder();
        for (int i = 0; i < 300; i++) {
            sheets.append("<table:table table:name=\"S").append(i).append("\"/>");
        }
        assertThrows(SheetException.class, () -> BookFile.read(zip(Map.of("content.xml", TOP + sheets + END))));
        String deep = "<text:span>".repeat(200_000);
        assertThrows(SheetException.class, () -> sheet("<table:table-row><table:table-cell office:value-type=\"string\"><text:p>" + deep));
    }

    @Test
    void anUnzippedSizeThatIsTooLargeIsRefused() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] noughts = new byte[1 << 20];
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("content.xml"));
            for (int i = 0; i < 1030; i++) {
                zip.write(noughts);
            }
        }
        assertTrue(out.size() < 2_000_000);
        assertEquals("That file is too large once it's unzipped.", assertThrows(SheetException.class, () -> BookFile.read(out.toByteArray())).getMessage());
    }

    @Test
    void damagedFilesAreRefused() throws IOException {
        byte[] good = BookFile.write(everything());
        for (int length = 4; length < good.length; length += good.length / 60) {
            byte[] cut = Arrays.copyOf(good, length);
            assertThrows(SheetException.class, () -> BookFile.read(cut));
        }
        Random random = new Random(3);
        for (int i = 0; i < 300; i++) {
            byte[] hurt = good.clone();
            for (int j = 0; j < 3; j++) {
                hurt[random.nextInt(hurt.length)] = (byte) random.nextInt();
            }
            try {
                BookFile.read(hurt);
            } catch (SheetException e) {
                assertFalse(e.getMessage().isBlank());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.xlsx", "a.xls", "a.xlsm"})
    void excelFilesAreRefusedPolitely(String name) {
        byte[] file = name.endsWith("s") ? new byte[] {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, 0, 0, 0, 0} : "PK\u0003\u0004rest".getBytes(StandardCharsets.ISO_8859_1);
        assertTrue(assertThrows(SheetException.class, () -> BookFile.kind(file, name)).getMessage().contains("Excel files yet"));
    }

    @Test
    void otherKindsAreRefused() throws IOException {
        assertThrows(SheetException.class, () -> BookFile.kind("%PDF-1.7".getBytes(StandardCharsets.US_ASCII), "a.csv"));
        assertThrows(SheetException.class, () -> BookFile.kind(new byte[] {1, 0, 2}, "a.csv"));
        assertThrows(SheetException.class, () -> BookFile.kind("text".getBytes(StandardCharsets.US_ASCII), "a.ods"));
        assertThrows(SheetException.class, () -> BookFile.read(zip(Map.of("mimetype", "application/vnd.oasis.opendocument.text", "content.xml", TOP + END))));
        assertThrows(SheetException.class, () -> BookFile.read(zip(Map.of("word/document.xml", "x"))));
        assertTrue(assertThrows(SheetException.class, () -> BookFile.read(zip(Map.of("content.xml", "x", "META-INF/manifest.xml", "<encryption-data/>")))).getMessage().contains("password"));
        assertEquals(BookFile.Kind.CSV, BookFile.kind("a,b".getBytes(StandardCharsets.US_ASCII), "a.csv"));
    }

    // CSV

    private static Workbook csv(String text) throws IOException {
        byte[] file = text.getBytes(StandardCharsets.UTF_8);
        return new Workbook(BookFile.readCsv(file, Csv.guess(file), "bank.csv").book());
    }

    @Test
    void nothingInACsvFileIsChanged() throws IOException {
        String text = "code,card,amount,when,note\r\n00123,4111111111111111,12.50,2026-12-30,\"one, \"\"two\"\"\nthree\"\r\n,1e5,-3,3/4/2026,=1+1\r\n+44 20,TRUE,-0,1.0,\" x \"\r\n";
        Workbook book = csv(text);
        assertEquals(new Value.Text("00123"), book.value(0, 1, 0));
        assertEquals(new Value.Text("4111111111111111"), book.value(0, 1, 1));
        assertEquals(new Value.Number(Numbers.read("12.5")), book.value(0, 1, 2));
        assertEquals("12.50", book.shown(0, 1, 2, Marks.POINT));
        assertEquals("2026-12-30", book.shown(0, 1, 3, Marks.POINT));
        assertEquals(new Value.Text("3/4/2026"), book.value(0, 2, 3));
        assertEquals(new Value.Text("=1+1"), book.book().sheet(0).content(2, 4), "it's never a formula");
        assertEquals(text, new String(BookFile.writeCsv(book, 0, Csv.Form.USUAL, Csv.Guard.AS_IS), StandardCharsets.UTF_8));
        assertEquals("bank", book.book().sheet(0).name());
    }

    @Test
    void howACsvFileIsRead() throws IOException {
        Charset old = Charset.forName("windows-1252");
        byte[] file = "Name;Preis\nJos\u00e9;1.234,50\nAnn;1,5\n".getBytes(old);
        Csv.Form form = Csv.guess(file);
        assertEquals(Csv.Separator.SEMICOLON, form.separator());
        assertEquals(old, form.encoding());
        assertEquals("\n", form.lines());
        assertEquals(List.of("Jos\u00e9", "1.234,50"), Csv.preview(file, form, 5).rows().get(1));
        assertTrue(Csv.preview(file, form.with(StandardCharsets.UTF_8), 5).damaged());
        assertEquals(List.of(NotKept.MARKS), BookFile.readCsv(file, form.with(StandardCharsets.UTF_8), "a.csv").lost());
        Workbook book = new Workbook(BookFile.readCsv(file, form.with(Marks.COMMA), "a.csv").book());
        assertEquals(new Value.Number(Numbers.read("1.5")), book.value(0, 2, 1));
        assertEquals(new Value.Text("1.234,50"), book.value(0, 1, 1));
        assertArrayEquals(file, BookFile.writeCsv(book, 0, form.with(Marks.COMMA), Csv.Guard.AS_IS));
        assertEquals(new Value.Text("1,5"), new Workbook(BookFile.readCsv(file, form, "a.csv").book()).value(0, 2, 1), "a comma isn't guessed at");
        byte[] wide = "\uFEFFa\tb\r\n1\t2\r\n".getBytes(StandardCharsets.UTF_16LE);
        Csv.Form tabs = Csv.guess(wide);
        assertEquals(Csv.Separator.TAB, tabs.separator());
        assertArrayEquals(wide, BookFile.writeCsv(new Workbook(BookFile.readCsv(wide, tabs, "a.csv").book()), 0, tabs, Csv.Guard.AS_IS));
        assertEquals(new Value.Text("7"), new Workbook(BookFile.readCsv("7".getBytes(StandardCharsets.US_ASCII), Csv.Form.USUAL.withNumbers(false), "a").book()).value(0, 0, 0));
        assertEquals("03/04/2026", new Workbook(BookFile.readCsv("3/4/2026".getBytes(StandardCharsets.US_ASCII), Csv.Form.USUAL.with(Entry.Order.DAY_FIRST), "a").book()).shown(0, 0, 0, Marks.POINT));
    }

    @Test
    void whatCsvCantKeepAndWhatCouldBeRun() throws IOException {
        assertTrue(BookFile.losesAsCsv(csv("a,b\r\n"), 0).isEmpty());
        Made made = new Made().type("A1", "=1+1", "A2", "'=cmd|x", "A3", "-5", "A4", "'@SUM(1)", "A5", "'-5", "B1", "\u00a35.00", "B2", "=0.1+0.2", "B3", "=1/3");
        made.book().addSheet(0);
        String lost = BookFile.losesAsCsv(made.book(), 0).orElseThrow();
        assertTrue(lost.contains("other sheets") && lost.contains("formulas") && lost.contains("how the cells look"), lost);
        assertEquals(List.of(Made.at("A2"), Made.at("A4")), BookFile.risky(made.book(), 0));
        String plain = new String(BookFile.writeCsv(made.book(), 0, Csv.Form.USUAL, Csv.Guard.AS_IS), StandardCharsets.UTF_8);
        assertTrue(plain.startsWith("2,5.00\r\n=cmd|x,0.3\r\n-5,0.333"), plain);
        assertTrue(new String(BookFile.writeCsv(made.book(), 0, Csv.Form.USUAL, Csv.Guard.QUOTE), StandardCharsets.UTF_8).contains("\r\n'=cmd|x,"));
        assertThrows(SheetException.class, () -> BookFile.writeCsv(new Made().type("A1", "\u0416").book(), 0, Csv.Form.USUAL.with(StandardCharsets.ISO_8859_1), Csv.Guard.AS_IS));
    }
}
