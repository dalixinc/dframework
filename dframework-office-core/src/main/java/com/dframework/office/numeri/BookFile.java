package com.dframework.office.numeri;

import com.dframework.office.verba.DocFile;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Opens and saves workbooks. Files are untrusted: one that's damaged, too large or not what it says is refused. */
public final class BookFile {

    /** A kind of file. */
    public enum Kind {
        ODS("OpenDocument Spreadsheet", ".ods"), CSV("CSV", ".csv");

        private final String label;
        private final String ending;

        Kind(String label, String ending) {
            this.label = label;
            this.ending = ending;
        }

        public String label() {
            return label;
        }

        public String ending() {
            return ending;
        }
    }

    /** Such as CSV, UTF-8. */
    static String inWords(Kind kind, Csv.Form form) {
        return kind == Kind.ODS ? kind.label : kind.label + ", " + form.encoding().displayName();
    }

    /** The largest file, to open or to save. */
    public static final int MOST_BYTES = 256 << 20;

    private BookFile() {
    }

    /** The name that a file of this kind is given, if someone wrote only part of it: accounts becomes accounts.ods. */
    public static String named(String name, Kind kind) {
        String low = name.toLowerCase(Locale.ROOT);
        boolean text = low.endsWith(".csv") || low.endsWith(".tsv") || low.endsWith(".txt");
        return low.endsWith(Kind.ODS.ending) || text ? name : name + kind.ending;
    }

    /** The kind that a file is saved as. */
    public static Kind of(String name) {
        return name.toLowerCase(Locale.ROOT).endsWith(Kind.ODS.ending) ? Kind.ODS : Kind.CSV;
    }

    /** A file's contents, if it isn't too large. */
    public static byte[] bytes(Path file) throws IOException {
        if (!Files.exists(file)) {
            throw new NoSuchFileException(file.toString(), null, "It isn't there any more.");
        }
        if (!Files.isRegularFile(file)) {
            throw new SheetException(file.getFileName() + " isn't a file.");
        }
        try (InputStream in = Files.newInputStream(file)) {
            byte[] bytes = in.readNBytes(MOST_BYTES + 1);   // never more than the most, even if it's growing
            tooLarge(bytes);
            return bytes;
        } catch (OutOfMemoryError e) {
            throw new SheetException("There isn't enough memory to open " + file.getFileName() + ".");
        }
    }

    private static void tooLarge(byte[] file) throws SheetException {
        if (file.length > MOST_BYTES) {
            throw new SheetException("That file is too large. The most is " + (MOST_BYTES >> 20) + " MB.");
        }
    }

    static SheetException tooLarge() {
        return new SheetException("This workbook is too large to save. The file would be larger than DNumeri can open. Nothing has been changed.");
    }

    /**
     * What a file is, from what's in it. For CSV, ask how to read it, starting from {@link Csv#guess}. A kind that can't be
     * opened is refused.
     */
    public static Kind kind(byte[] file, String name) throws SheetException {
        tooLarge(file);
        String start = new String(file, 0, Math.min(file.length, 8), StandardCharsets.ISO_8859_1);
        String low = name.toLowerCase(Locale.ROOT);
        if (start.startsWith("%PDF-")) {
            throw new SheetException("That's a PDF, and DNumeri can't read those.");
        }
        boolean zip = start.startsWith("PK\u0003\u0004") || start.startsWith("PK\u0005\u0006");
        boolean old = start.startsWith("\u00d0\u00cf\u0011\u00e0");
        if (old || low.endsWith(".xls") || zip && low.matches(".*\\.xl[st][xmb]") || low.matches(".*\\.xlsx?")) {
            throw new SheetException("DNumeri can't open Excel files yet. In Excel, save it as an OpenDocument Spreadsheet (.ods), and open that.");
        }
        if (zip) {
            return Kind.ODS;
        }
        if (low.endsWith(Kind.ODS.ending)) {
            throw new SheetException(file.length == 0 ? "That file has nothing in it." : "That file is damaged, and can't be opened.");
        }
        for (int i = 0; i < Math.min(file.length, 4096); i++) {
            boolean wide = start.startsWith("\u00ff\u00fe") || start.startsWith("\u00fe\u00ff");
            if (file[i] == 0 && !wide) {
                throw new SheetException("That isn't a spreadsheet or a file of text.");
            }
        }
        return Kind.CSV;
    }

    /** An OpenDocument spreadsheet from its contents, such as a browser sends. */
    public static Opened read(byte[] file) throws IOException {
        tooLarge(file);
        try {
            return OdsReader.read(file);
        } catch (OutOfMemoryError e) {   // what was read is let go of, so the open work can go on
            throw new SheetException("There isn't enough memory to open that file.");
        }
    }

    /**
     * A CSV file, read in this way.
     *
     * @param name the file's, for the sheet's name
     */
    public static Opened readCsv(byte[] file, Csv.Form form, String name) throws IOException {
        tooLarge(file);
        String plain = name.replaceFirst("\\.[A-Za-z]{1,4}$", "");
        Book book;
        try {
            book = Csv.read(file, form, Sheet.wrongWith(plain) == null ? plain : "Sheet1");
        } catch (OutOfMemoryError e) {
            throw new SheetException("There isn't enough memory to open that file.");
        }
        boolean[] marks = new boolean[1];
        book.sheet(0).grid().each((row, column, cell) -> marks[0] |= cell.content() instanceof Value.Text text && text.text().indexOf('\uFFFD') >= 0);
        return new Opened(book, Kind.CSV, form, marks[0] ? List.of(NotKept.MARKS) : List.of(), List.of());
    }

    /** What a CSV file of one sheet wouldn't have, to ask about first, or nothing. */
    public static Optional<String> losesAsCsv(Workbook book, int sheet) {
        Sheet from = book.book().sheet(sheet);
        List<String> lost = new ArrayList<>();
        boolean[] has = new boolean[2];
        from.grid().each((row, column, cell) -> {
            has[0] |= cell.content() instanceof Formula;
            has[1] |= !cell.format().with(NumberFormat.GENERAL).equals(CellFormat.USUAL) || cell.format().number().symbol() != null
                    || cell.format().number().kind() == NumberFormat.Kind.PERCENT;
        });
        if (book.book().sheets().size() > 1) {
            lost.add("the other sheets");
        }
        if (has[0]) {
            lost.add("the formulas, only what they come to");
        }
        if (has[1] || !from.widths().isEmpty() || !from.heights().isEmpty() || !from.columnFormats().isEmpty() || !from.rowFormats().isEmpty()
                || from.frozenRows() + from.frozenColumns() > 0) {
            lost.add("how the cells look");
        }
        return lost.isEmpty() ? Optional.empty()
                : Optional.of("A CSV file has only the values of " + from.name() + ". It won't have " + String.join(", or ", lost) + ".");
    }

    /**
     * The cells whose text another spreadsheet could take for a formula, and run, if they're saved in a CSV file. Ask whether to
     * put a ' before each, or to save them as they are.
     */
    public static List<Area> risky(Workbook book, int sheet) {
        List<Area> risky = new ArrayList<>();
        book.book().sheet(sheet).grid().each((row, column, cell) -> {
            if (Csv.risky(book.value(sheet, row, column))) {
                risky.add(Area.of(row, column));
            }
        });
        return risky;
    }

    /** A file's contents. */
    public static byte[] write(Workbook book) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(book, out);
        return out.toByteArray();
    }

    /** One sheet as CSV. */
    public static byte[] writeCsv(Workbook book, int sheet, Csv.Form form, Csv.Guard guard) throws SheetException {
        return Csv.write(book, sheet, form, guard);
    }

    private static void write(Workbook book, OutputStream to) throws IOException {
        book.book().check();
        OdsWriter.write(book, new FilterOutputStream(to) {
            private long left = MOST_BYTES;

            @Override
            public void write(int one) throws IOException {
                write(new byte[] {(byte) one}, 0, 1);
            }

            @Override
            public void write(byte[] some, int at, int length) throws IOException {
                left -= length;
                if (left < 0) {
                    throw tooLarge();
                }
                out.write(some, at, length);
            }
        });
    }

    /** Saves it, or says why it can't be, with the old file as it was. */
    public static void save(Workbook book, Path file) throws IOException {
        DocFile.save(file, out -> write(book, out));
    }

    /** Saves one sheet as CSV, or says why it can't be, with the old file as it was. */
    public static void saveCsv(Workbook book, int sheet, Path file, Csv.Form form, Csv.Guard guard) throws IOException {
        byte[] all = writeCsv(book, sheet, form, guard);
        DocFile.save(file, out -> out.write(all));
    }
}
