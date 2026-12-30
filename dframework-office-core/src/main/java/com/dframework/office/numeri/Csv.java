package com.dframework.office.numeri;

import com.dframework.office.numeri.NumberFormat.Kind;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Files of values with a mark between them. They say nothing about themselves, so how to read one is always someone's choice,
 * with a preview. Nothing in one is changed without saying: 00123, a card's number and =A1 all stay as text.
 */
public final class Csv {

    /** What can be between the values. */
    public enum Separator {
        COMMA(",", ','), SEMICOLON(";", ';'), TAB("Tab", '\t'), BAR("|", '|');

        private final String label;
        private final char mark;

        Separator(String label, char mark) {
            this.label = label;
            this.mark = mark;
        }

        public String label() {
            return label;
        }

        char mark() {
            return mark;
        }
    }

    /** What to do with a text that another spreadsheet could run as a formula. */
    public enum Guard {
        /** Save it just as it is. */
        AS_IS,
        /** Put a ' before it, which changes what's in the file. */
        QUOTE
    }

    /**
     * How a file is read and written.
     *
     * @param mark    whether it starts with a byte order mark
     * @param lines   what ends a line
     * @param decimal which mark is in a decimal
     * @param numbers whether what's plainly a number is one. If not, everything stays as text
     * @param order   whether the day or the month is first in a date such as 3/4/2026, or null to leave those as text
     */
    public record Form(Separator separator, Charset encoding, boolean mark, String lines, Marks decimal, boolean numbers, Entry.Order order) {

        public static final Form USUAL = new Form(Separator.COMMA, StandardCharsets.UTF_8, false, "\r\n", Marks.POINT, true, null);

        public Form with(Separator other) {
            return new Form(other, encoding, mark, lines, decimal, numbers, order);
        }

        public Form with(Charset other) {
            return new Form(separator, other, mark && other.name().startsWith("UTF"), lines, decimal, numbers, order);
        }

        public Form with(Marks other) {
            return new Form(separator, encoding, mark, lines, other, numbers, order);
        }

        public Form withNumbers(boolean are) {
            return new Form(separator, encoding, mark, lines, decimal, are, order);
        }

        public Form with(Entry.Order other) {
            return new Form(separator, encoding, mark, lines, decimal, numbers, other);
        }
    }

    /**
     * How a file would be read.
     *
     * @param rows    the first ones
     * @param damaged whether some of it can't be read in this encoding, so another is likely right
     */
    public record Preview(List<List<String>> rows, boolean damaged) {
    }

    /** The encodings to choose from. */
    public static final List<Charset> ENCODINGS = List.of(StandardCharsets.UTF_8, Charset.forName("windows-1252"), StandardCharsets.ISO_8859_1,
            Charset.forName("windows-1250"), Charset.forName("windows-1251"), Charset.forName("windows-1253"), StandardCharsets.UTF_16LE, StandardCharsets.UTF_16BE);

    private static final char MARK = '\uFEFF';
    private static final int LOOKED_AT = 64 << 10;
    /** Other programs keep about this many digits of a number, and change the rest to noughts. */
    private static final int SAFE_DIGITS = 15;
    private static final Pattern PLAINLY = Pattern.compile("-?(0|[1-9][0-9]*)([.,][0-9]+)?");
    private static final Pattern DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}( [0-9]{2}:[0-9]{2}(:[0-9]{2})?)?");

    private Csv() {
    }

    /** How a file is most likely written. It's only where to start: show {@link #preview} and let someone choose. */
    public static Form guess(byte[] file) {
        Charset encoding = StandardCharsets.UTF_8;
        boolean mark = true;
        if (starts(file, 0xEF, 0xBB, 0xBF)) {
            encoding = StandardCharsets.UTF_8;
        } else if (starts(file, 0xFF, 0xFE)) {
            encoding = StandardCharsets.UTF_16LE;
        } else if (starts(file, 0xFE, 0xFF)) {
            encoding = StandardCharsets.UTF_16BE;
        } else {
            mark = false;
            encoding = decodes(file, StandardCharsets.UTF_8) ? StandardCharsets.UTF_8 : Charset.forName("windows-1252");
        }
        String start = decode(file, 0, Math.min(file.length, LOOKED_AT), encoding);
        String lines = start.contains("\r\n") ? "\r\n" : start.contains("\n") ? "\n" : start.contains("\r") ? "\r" : "\r\n";
        Separator separator = separator(start);
        return new Form(separator, encoding, mark, lines, Marks.POINT, true, null);
    }

    private static boolean starts(byte[] file, int... bytes) {
        for (int i = 0; i < bytes.length; i++) {
            if (i >= file.length || (file[i] & 0xFF) != bytes[i]) {
                return false;
            }
        }
        return true;
    }

    /** The mark that's in every line the same number of times, or else the commonest. */
    private static Separator separator(String start) {
        Separator best = Separator.COMMA;
        double most = 0;
        for (Separator each : Separator.values()) {
            List<List<String>> rows;
            try {
                rows = fields(start, each.mark, '"');
            } catch (SheetException e) {
                continue;
            }
            rows = rows.size() > 1 && start.length() >= LOOKED_AT / 2 ? rows.subList(0, rows.size() - 1) : rows;   // the last can be cut short
            int width = rows.isEmpty() ? 1 : rows.getFirst().size();
            long same = rows.stream().filter(row -> row.size() == width).count();
            double score = width < 2 ? 0 : (double) same / rows.size() * 1000 + width;
            if (score > most) {
                most = score;
                best = each;
            }
        }
        return best;
    }

    private static boolean decodes(byte[] file, Charset encoding) {
        try {
            encoding.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(file));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }

    private static String decode(byte[] file, int from, int length, Charset encoding) {
        String text = new String(file, from, length, encoding);
        return !text.isEmpty() && text.charAt(0) == MARK ? text.substring(1) : text;
    }

    /** The first rows, as they'd be read. */
    public static Preview preview(byte[] file, Form form, int rows) throws SheetException {
        String start = decode(file, 0, Math.min(file.length, LOOKED_AT), form.encoding);
        List<List<String>> all = fields(start, form.separator.mark, '"');
        return new Preview(List.copyOf(all.subList(0, Math.min(rows, all.size()))), !decodes(file, form.encoding));
    }

    /** All of a file, as a workbook with one sheet. */
    static Book read(byte[] file, Form form, String name) throws SheetException {
        String text = decode(file, 0, file.length, form.encoding);
        List<List<String>> rows = fields(text, form.separator.mark, '"');
        Grid.Change grid = Grid.EMPTY.change();
        for (int row = 0; row < rows.size(); row++) {
            List<String> fields = rows.get(row);
            for (int column = 0; column < fields.size(); column++) {
                if (!fields.get(column).isEmpty()) {
                    grid.set(row, column, cell(fields.get(column), form));
                }
            }
        }
        Book book = new Book(List.of(Sheet.empty(name).with(grid.done())));
        book.check();
        return book;
    }

    /** What one value is. It's only a number if it would be written the same way again. */
    static Cell cell(String field, Form form) {
        if (!form.numbers) {
            return Cell.of(new Value.Text(field));
        }
        if (field.equals("TRUE") || field.equals("FALSE")) {
            return Cell.of(Value.Truth.of(field.equals("TRUE")));
        }
        if (PLAINLY.matcher(field).matches() && field.indexOf(form.decimal.group()) < 0 && field.chars().filter(Character::isDigit).count() <= SAFE_DIGITS
                && !field.equals("-0")) {
            BigDecimal n = Numbers.read(field.replace(',', '.'));
            int point = Math.max(field.indexOf('.'), field.indexOf(','));
            // 12.50 shows its nought.
            NumberFormat looks = point >= 0 && field.endsWith("0") ? NumberFormat.number(field.length() - point - 1, false) : NumberFormat.GENERAL;
            return new Cell(new Value.Number(n), CellFormat.USUAL.with(looks));
        }
        if (DATE.matcher(field).matches() || form.order != null && field.length() < 20 && Character.isDigit(field.charAt(0))) {
            Entry.Typed typed = new Entry(form.decimal, form.order).plain(field);
            if (typed.content() instanceof Value.Number && typed.looks() != null && typed.looks().kind() == Kind.DATE && typed.looks().date().hasDate()) {
                return new Cell(typed.content(), CellFormat.USUAL.with(typed.looks()));
            }
        }
        return Cell.of(new Value.Text(field));
    }

    /** Splits a text into rows of values. A value in quotation marks can have anything in it. */
    static List<List<String>> fields(String text, char separator, char quote) throws SheetException {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        long cells = 0;
        int at = 0;
        int length = text.length();
        boolean open = length > 0;
        while (open) {
            if (at < length && text.charAt(at) == quote && field.isEmpty()) {
                at++;
                while (at < length && (text.charAt(at) != quote || at + 1 < length && text.charAt(at + 1) == quote)) {
                    at += text.charAt(at) == quote ? 1 : 0;   // two of them are one
                    field.append(text.charAt(at++));
                }
                at++;
            }
            while (at < length && text.charAt(at) != separator && text.charAt(at) != '\n' && text.charAt(at) != '\r') {
                field.append(text.charAt(at++));
            }
            Book.checkText(field.length());
            row.add(field.toString());
            field.setLength(0);
            if (++cells > Book.MOST_CELLS * 4L || row.size() > Area.COLUMNS) {
                throw new SheetException(row.size() > Area.COLUMNS ? "A line has too many values. The most is " + Area.COLUMNS + "." : "That's too many cells.");
            }
            if (at < length && text.charAt(at) == separator) {
                at++;
                continue;
            }
            rows.add(List.copyOf(row));
            row.clear();
            if (rows.size() > Area.ROWS) {
                throw new SheetException("There are too many lines. The most is " + Area.ROWS + ".");
            }
            at += at + 1 < length && text.charAt(at) == '\r' && text.charAt(at + 1) == '\n' ? 2 : 1;
            open = at < length;
        }
        return rows;
    }

    /** A sheet as a file. Formulas are what they come to. */
    static byte[] write(Workbook from, int sheet, Form form, Guard guard) throws SheetException {
        Area used = from.book().sheet(sheet).grid().used();
        StringBuilder text = new StringBuilder(form.mark ? String.valueOf(MARK) : "");
        CharsetEncoder can = form.encoding.newEncoder();
        for (int row = 0; used != null && row <= used.bottom(); row++) {
            for (int column = 0; column <= used.right(); column++) {
                String field = field(from.value(sheet, row, column), from.book().sheet(sheet).format(row, column).number(), form);
                field = guard == Guard.QUOTE && risky(from.value(sheet, row, column)) ? "'" + field : field;
                if (!can.canEncode(field)) {
                    throw new SheetException(Area.name(row, column) + " has a character that " + form.encoding.displayName(Locale.ROOT)
                            + " can't keep. Choose UTF-8, which keeps them all.");
                }
                boolean quoted = field.indexOf(form.separator.mark) >= 0 || field.indexOf('"') >= 0 || field.indexOf('\n') >= 0
                        || !field.isEmpty() && (field.charAt(0) == ' ' || field.charAt(field.length() - 1) == ' ')
                        || used.right() == 0 && field.isEmpty();   // or a line with nothing in it could be lost
                text.append(column == 0 ? "" : form.separator.mark).append(quoted ? "\"" + field.replace("\"", "\"\"") + "\"" : field);
                if (text.length() > BookFile.MOST_BYTES) {
                    throw BookFile.tooLarge();
                }
            }
            text.append(form.lines);
        }
        ByteBuffer bytes = form.encoding.encode(CharBuffer.wrap(text));
        byte[] file = new byte[bytes.remaining()];
        bytes.get(file);
        return file;
    }

    /** What to say about the first cell with a character that this encoding hasn't got, or null if it has them all. */
    static String cannotKeep(Workbook from, int sheet, Form form) {
        CharsetEncoder can = form.encoding.newEncoder();
        String[] cannot = new String[1];
        from.book().sheet(sheet).grid().each((row, column, cell) -> {
            if (cannot[0] == null && from.value(sheet, row, column) instanceof Value.Text text && !can.canEncode(text.text())) {
                cannot[0] = Area.name(row, column) + " has a character that " + form.encoding.displayName(Locale.ROOT) + " can't keep. UTF-8 keeps them all, "
                        + "and nearly every program reads it.";
            }
        });
        return cannot[0];
    }

    /** A value as it's written. A number has all its digits, and a date has its year first, so that nobody has to guess. */
    private static String field(Value value, NumberFormat how, Form form) {
        if (!(value instanceof Value.Number number)) {
            return NumberFormat.GENERAL.show(value, Marks.POINT);
        }
        NumberFormat looks = how.kind() == Kind.GENERAL && number.looks() != null ? number.looks() : how;
        if (looks.kind() == Kind.DATE && (looks.date() == DateShape.LASTING || Dates.is(number.n()))) {
            boolean time = number.n().scale() > 0;
            return (!looks.date().hasDate() ? looks.date() == DateShape.LASTING ? looks.date() : DateShape.TIME_SECONDS
                    : time || looks.date().hasTime() ? DateShape.DATE_AND_SECONDS : DateShape.YEAR_FIRST).show(number.n());
        }
        BigDecimal n = Numbers.key(number.n());
        int places = looks.kind() == Kind.NUMBER || looks.kind() == Kind.MONEY ? looks.decimals() : 0;
        return form.decimal.point(n.scale() < places ? n.setScale(places).toPlainString() : Numbers.whole(n));
    }

    /** Whether another spreadsheet could take a text for a formula, and run it. */
    static boolean risky(Value value) {
        return value instanceof Value.Text text && !text.text().isEmpty() && "=+-@\t".indexOf(text.text().charAt(0)) >= 0
                && Numbers.read(text.text()) == null;
    }
}
