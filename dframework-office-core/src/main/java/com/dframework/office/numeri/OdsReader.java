package com.dframework.office.numeri;

import com.dframework.office.numeri.NumberFormat.Kind;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * Reads an OpenDocument spreadsheet, whoever wrote it. What DNumeri has no place for is left out, and said. Nothing in it is
 * run, and nothing outside it is looked at.
 */
final class OdsReader {

    /** Empty cells that only look like something. Some files have millions of them. */
    private static final int MOST_BLANK = 500_000;
    private static final int LONGEST_BLANK = 1024;
    private static final Pattern TIME = Pattern.compile("(-?)PT(?:([0-9]{1,9})H)?(?:([0-9]{1,9})M)?(?:([0-9]{1,9})(?:[.,]([0-9]{1,30}))?S)?");

    /** A formula, which can't be read until the names at the end of the file have been. */
    private record Waiting(int sheet, int row, int column, String text, Value last, CellFormat format, boolean many) {
    }

    /** Some cells in a row that are all the same. */
    private record Same(int column, int many, String formula, Value value, CellFormat format, boolean array) {
        boolean blank() {
            return value == Value.EMPTY && formula == null;
        }
    }

    private static final class Table {
        private String name;
        private final Grid.Change grid = Grid.EMPTY.change();
        private final Map<Integer, Double> widths = new TreeMap<>();
        private final Map<Integer, Double> heights = new TreeMap<>();
        private final Map<Integer, CellFormat> columns = new TreeMap<>();
        private final Map<Integer, CellFormat> rows = new TreeMap<>();
        private int frozenRows;
        private int frozenColumns;
        private int column;
        private int row;
    }

    private final OdsStyles styles = new OdsStyles();
    private final Set<NotKept> lost = EnumSet.noneOf(NotKept.class);
    private final List<Table> tables = new ArrayList<>();
    private final List<Waiting> formulas = new ArrayList<>();
    private final Map<String, Ref> names = new HashMap<>();
    private final Set<String> unknown = new TreeSet<>();
    private long cells;
    private int blanks;

    private OdsReader() {
    }

    static Opened read(byte[] file) throws IOException {
        try {
            return new OdsReader().all(Ods.parts(file));
        } catch (XMLStreamException e) {
            throw new SheetException("That file is damaged, and can't be opened.", e);
        }
    }

    private Opened all(Ods.Parts parts) throws IOException, XMLStreamException {
        if (parts.macros()) {
            lost.add(NotKept.MACROS);
        }
        if (parts.small().containsKey("styles.xml")) {
            XMLStreamReader xml = Ods.xml(new ByteArrayInputStream(parts.small().get("styles.xml")));
            while (xml.hasNext()) {
                if (Ods.next(xml) == XMLStreamReader.START_ELEMENT) {
                    styles.read(xml);
                }
            }
        }
        try (InputStream content = Ods.content(parts.file())) {
            content(Ods.xml(content));
        }
        if (tables.isEmpty()) {
            throw new SheetException("That file has no sheets.");
        }
        if (parts.small().containsKey("settings.xml")) {
            settings(Ods.xml(new ByteArrayInputStream(parts.small().get("settings.xml"))));
        }
        for (Waiting each : formulas) {
            formula(each);
        }
        List<Sheet> sheets = new ArrayList<>();
        for (Table each : tables) {
            sheets.add(new Sheet(each.name, each.grid.done(), each.widths, each.heights, each.columns, each.rows, each.frozenRows, each.frozenColumns));
        }
        Book book = new Book(sheets);
        book.check();
        return new Opened(book, BookFile.Kind.ODS, Csv.Form.USUAL, List.copyOf(lost), List.copyOf(unknown));
    }

    private void formula(Waiting each) throws SheetException {
        Formula formula = each.many ? null : OdsFormulas.read(each.text, names);
        if (formula == null) {
            lost.add(each.text.contains("file:") ? NotKept.OUTSIDE : NotKept.FORMULAS);
        } else {
            formula.pieces().stream().filter(piece -> piece.kind() == Formula.Piece.Kind.NAME && Functions.named(piece.text()) == null)
                    .forEach(piece -> unknown.add(piece.text()));
        }
        tables.get(each.sheet).grid.set(each.row, each.column, new Cell(formula == null ? each.last : formula, each.format));
    }

    private void content(XMLStreamReader xml) throws XMLStreamException, SheetException {
        while (xml.hasNext()) {
            if (Ods.next(xml) != XMLStreamReader.START_ELEMENT) {
                continue;
            }
            String space = Ods.space(xml);
            String name = xml.getLocalName();
            if (space.equals("style") || space.equals("number")) {
                styles.read(xml);
            } else if (space.equals("table")) {
                switch (name) {
                    case "table" -> table(xml);
                    case "tracked-changes" -> left(xml, NotKept.CHANGES);
                    case "content-validations" -> left(xml, NotKept.VALIDITY);
                    case "data-pilot-tables" -> left(xml, NotKept.PIVOTS);
                    case "database-range" -> {
                        if ("true".equals(Ods.attribute(xml, "table", "display-filter-buttons"))) {
                            lost.add(NotKept.FILTERS);
                        }
                    }
                    case "named-range" -> named(xml);
                    case "named-expression" -> lost.add(NotKept.NAMES);
                    default -> { }
                }
            }
        }
    }

    private void left(XMLStreamReader xml, NotKept what) throws XMLStreamException {
        lost.add(what);
        Ods.skip(xml);
    }

    private void named(XMLStreamReader xml) {
        String name = Ods.attribute(xml, "table", "name");
        String cells = Ods.attribute(xml, "table", "cell-range-address");
        Ref ref = cells == null ? null : OdsFormulas.ref(cells);
        if (name != null) {
            lost.add(NotKept.NAMES);
            if (ref != null) {
                names.putIfAbsent(name.toLowerCase(Locale.ROOT), ref);
            }
        }
    }

    private void table(XMLStreamReader xml) throws XMLStreamException, SheetException {
        String name = Ods.attribute(xml, "table", "name");
        if (name != null && name.contains("#") && name.startsWith("'")) {   // what was last seen in another file
            left(xml, NotKept.OUTSIDE);
            return;
        }
        Book.check(0, tables.size() + 1);
        Table table = new Table();
        table.name = name(name);
        tables.add(table);
        if (styles.hidden(Ods.attribute(xml, "table", "style-name"))) {
            lost.add(NotKept.HIDDEN);
        }
        if ("true".equals(Ods.attribute(xml, "table", "protected"))) {
            lost.add(NotKept.LOCKS);
        }
        if (Ods.attribute(xml, "table", "print-ranges") != null) {
            lost.add(NotKept.PRINTING);
        }
        int depth = 1;
        while (depth > 0) {
            int event = Ods.next(xml);
            if (event == XMLStreamReader.END_ELEMENT) {
                depth--;
                continue;
            }
            if (event != XMLStreamReader.START_ELEMENT) {
                continue;
            }
            String space = Ods.space(xml);
            String local = xml.getLocalName();
            if (space.equals("table") && local.equals("table-column")) {
                column(xml, table);
                Ods.skip(xml);
            } else if (space.equals("table") && local.equals("table-row")) {
                row(xml, table);
            } else if (space.equals("table") && local.equals("named-range")) {   // one that's only for this sheet
                named(xml);
                Ods.skip(xml);
            } else if (space.equals("table") && local.equals("shapes") || space.equals("draw")) {
                drawing(xml);
            } else if (local.equals("conditional-formats")) {
                left(xml, NotKept.CONDITIONAL);
            } else if (space.equals("table") && local.equals("table-source")) {
                left(xml, NotKept.OUTSIDE);
            } else if (space.equals("table") && (local.startsWith("table-") || local.equals("named-expressions"))) {
                depth++;   // a group of rows or columns
            } else {
                Ods.skip(xml);
            }
        }
    }

    /** A sheet's name, changed only if there'd be two the same or it has none. */
    private String name(String name) {
        String plain = name == null || name.isBlank() ? "Sheet" + (tables.size() + 1) : new Value.Text(name).text();
        plain = plain.length() > Sheet.LONGEST_NAME * 3 ? plain.substring(0, Sheet.LONGEST_NAME) : plain;
        String free = plain;
        for (int i = 2; has(free); i++) {
            free = plain + " " + i;
        }
        return free;
    }

    private boolean has(String name) {
        return tables.stream().anyMatch(each -> each.name.equalsIgnoreCase(name));
    }

    /** Goes past a drawing, having seen if there's a chart in it. */
    private void drawing(XMLStreamReader xml) throws XMLStreamException {
        int depth = 1;
        boolean chart = false;
        boolean any = Ods.space(xml).equals("draw");
        while (depth > 0) {
            int event = Ods.next(xml);
            depth += event == XMLStreamReader.START_ELEMENT ? 1 : event == XMLStreamReader.END_ELEMENT ? -1 : 0;
            if (event == XMLStreamReader.START_ELEMENT) {
                chart |= xml.getLocalName().equals("object");
                any |= Ods.space(xml).equals("draw");
            }
        }
        if (any) {
            lost.add(chart ? NotKept.CHARTS : NotKept.DRAWINGS);
        }
    }

    private static int repeated(XMLStreamReader xml, String attribute, int most) {
        String times = Ods.attribute(xml, "table", attribute);
        return times == null ? 1 : Math.max(1, OdsStyles.whole(times, most));
    }

    private CellFormat look(String style) {
        OdsStyles.Look look = styles.look(style);
        lost.addAll(look.lost());
        return look.format();
    }

    private void hidden(XMLStreamReader xml) {
        String seen = Ods.attribute(xml, "table", "visibility");
        if (seen != null && !seen.equals("visible")) {
            lost.add(seen.equals("filter") ? NotKept.FILTERS : NotKept.HIDDEN);
        }
    }

    private void column(XMLStreamReader xml, Table table) {
        int many = Math.min(repeated(xml, "number-columns-repeated", Area.COLUMNS), Area.COLUMNS - table.column);
        hidden(xml);
        Double width = styles.width(Ods.attribute(xml, "table", "style-name"));
        CellFormat format = look(Ods.attribute(xml, "table", "default-cell-style-name"));
        for (int i = 0; i < many; i++) {
            if (width != null) {
                table.widths.put(table.column + i, width);
            }
            if (format != CellFormat.USUAL) {
                table.columns.put(table.column + i, format);
            }
        }
        table.column += many;
    }

    private void row(XMLStreamReader xml, Table table) throws XMLStreamException, SheetException {
        int many = repeated(xml, "number-rows-repeated", Area.ROWS);
        hidden(xml);
        Double height = styles.height(Ods.attribute(xml, "table", "style-name"));
        String usual = Ods.attribute(xml, "table", "default-cell-style-name");
        List<Same> row = new ArrayList<>();
        int column = 0;
        for (int event = Ods.next(xml); event != XMLStreamReader.END_ELEMENT; event = Ods.next(xml)) {
            if (event != XMLStreamReader.START_ELEMENT) {
                continue;
            }
            if (!Ods.space(xml).equals("table") || !xml.getLocalName().endsWith("table-cell")) {
                Ods.skip(xml);
                continue;
            }
            int times = repeated(xml, "number-columns-repeated", Area.COLUMNS);
            Same same = cell(xml, table, column, times, usual);
            if (column + (long) times > Area.COLUMNS) {
                if (!same.blank()) {
                    throw new SheetException("That file has more columns than DNumeri can have.");
                }
                times = Area.COLUMNS - column;
                same = new Same(column, times, null, Value.EMPTY, same.format, false);
            }
            if (times > 0) {
                row.add(same);
            }
            column += times;
        }
        put(table, row, many, height);
        table.row = (int) Math.min(Area.ROWS, (long) table.row + many);
    }

    private void put(Table table, List<Same> row, int times, Double height) throws SheetException {
        boolean blank = row.stream().allMatch(Same::blank);
        if (!blank && table.row + (long) times > Area.ROWS) {
            throw new SheetException("That file has more rows than DNumeri can have.");
        }
        int many = Math.min(times, Area.ROWS - table.row);
        long filled = row.stream().filter(each -> !each.blank()).mapToLong(Same::many).sum();
        Book.check(cells += filled * many, tables.size());
        // A whole row that looks like something has one kind of empty cell to its end.
        Same last = row.isEmpty() ? null : row.getLast();
        CellFormat whole = last != null && last.blank() && last.format != null && last.column + last.many == Area.COLUMNS && last.many > 1 ? last.format : null;
        if (blank && many > LONGEST_BLANK) {
            boolean looks = height != null || row.stream().anyMatch(each -> each.format != null && !plain(table, each));
            if (looks) {
                lost.add(NotKept.FAR);
            }
            return;
        }
        if (whole != null && plain(table, last)) {
            whole = null;
        }
        for (int i = 0; i < many; i++) {
            int at = table.row + i;
            if (height != null) {
                table.heights.put(at, height);
            }
            if (whole != null) {
                table.rows.put(at, whole);
            }
            for (Same each : row) {
                if (each.blank() && (each == last && whole != null || each.format == null && whole == null)) {
                    continue;
                }
                put(table, at, each, whole);
            }
        }
    }

    /** Whether some empty cells look just as their columns do. */
    private static boolean plain(Table table, Same same) {
        for (int i = 0; i < same.many; i++) {
            if (!same.format.equals(table.columns.getOrDefault(same.column + i, CellFormat.USUAL))) {
                return false;
            }
        }
        return true;
    }

    private void put(Table table, int row, Same same, CellFormat whole) {
        for (int i = 0; i < same.many; i++) {
            int column = same.column + i;
            CellFormat ofColumn = table.columns.getOrDefault(column, CellFormat.USUAL);
            CellFormat format = same.format == null ? ofColumn : same.format;
            if (same.formula != null) {
                formulas.add(new Waiting(tables.size() - 1, row, column, same.formula, same.value, format, same.array));
                table.grid.set(row, column, new Cell(same.value, format));
            } else if (same.value != Value.EMPTY) {
                table.grid.set(row, column, new Cell(same.value, format));
            } else if (!format.equals(whole == null ? ofColumn : whole)) {
                if (same.many > LONGEST_BLANK || ++blanks > MOST_BLANK) {
                    lost.add(NotKept.FAR);
                    return;
                }
                table.grid.set(row, column, new Cell(Value.EMPTY, format));
            }
        }
    }

    private Same cell(XMLStreamReader xml, Table table, int column, int times, String rowStyle) throws XMLStreamException, SheetException {
        String style = Ods.attribute(xml, "table", "style-name");
        style = style == null ? rowStyle : style;
        String formula = Ods.attribute(xml, "table", "formula");
        String type = Ods.attribute(xml, "office", "value-type");
        String error = Ods.attribute(xml, "calcext", "value-type");
        String value = type == null ? null : Ods.attribute(xml, "office", switch (type) {
            case "string" -> "string-value";
            case "date" -> "date-value";
            case "time" -> "time-value";
            case "boolean" -> "boolean-value";
            default -> "value";
        });
        boolean array = Ods.attribute(xml, "table", "number-matrix-columns-spanned") != null;
        if (repeated(xml, "number-columns-spanned", Area.COLUMNS) > 1 || repeated(xml, "number-rows-spanned", Area.ROWS) > 1) {
            lost.add(NotKept.MERGED);
        }
        String text = text(xml);
        CellFormat format = style == null ? null : look(style);
        Value is = Value.EMPTY;
        if (type != null) {
            is = "error".equals(error) ? new Value.Text(text) : value(type, value, text);
            if (is instanceof Value.Number && (type.equals("date") || type.equals("time"))) {
                CellFormat now = format == null ? table.columns.getOrDefault(column, CellFormat.USUAL) : format;
                boolean byItself = style != null && style.startsWith(OdsStyles.BY_ITSELF);
                if (now.number().kind() == Kind.GENERAL && !byItself) {   // it's a date, whatever its style says
                    format = now.with(NumberFormat.date(type.equals("time") ? DateShape.LASTING : DateShape.YEAR_FIRST));
                }
            }
        } else if (formula == null && !text.isEmpty()) {
            is = new Value.Text(text);
        }
        if (is instanceof Value.Text kept && kept.text().indexOf('\uFFFD') >= 0 && text.indexOf('\uFFFD') < 0) {
            lost.add(NotKept.MARKS);
        }
        return new Same(column, times, formula, is, format, array);
    }

    private static Value value(String type, String value, String text) {
        try {
            switch (type) {
                case "string" -> {
                    return new Value.Text(value == null ? text : value);
                }
                case "boolean" -> {
                    return Value.Truth.of("true".equals(value));
                }
                case "date" -> {
                    if (value != null) {
                        return new Value.Number(value.indexOf('T') < 0 ? Dates.number(LocalDate.parse(value)) : Dates.number(LocalDateTime.parse(value)));
                    }
                }
                case "time" -> {
                    BigDecimal days = value == null ? null : days(value);
                    if (days != null) {
                        return new Value.Number(days);
                    }
                }
                default -> {
                    BigDecimal n = value == null ? null : Numbers.read(value);
                    if (n != null) {
                        return new Value.Number(n);
                    }
                }
            }
        } catch (DateTimeException e) {
            // It isn't a date after all, so what it shows is kept.
        }
        return new Value.Text(value != null && text.isEmpty() ? value : text);
    }

    /** Such as PT36H05M00S. */
    private static BigDecimal days(String time) {
        Matcher m = TIME.matcher(time);
        if (!m.matches()) {
            return null;
        }
        Duration all = Duration.ofHours(number(m.group(2))).plusMinutes(number(m.group(3))).plusSeconds(number(m.group(4)));
        String part = m.group(5) == null ? "0" : (m.group(5) + "000").substring(0, 3);
        BigDecimal days = Numbers.over(BigDecimal.valueOf(all.toMillis() + Long.parseLong(part)), BigDecimal.valueOf(86_400_000));
        return m.group(1).isEmpty() ? days : days.negate();
    }

    private static long number(String digits) {
        return digits == null ? 0 : Long.parseLong(digits);
    }

    /** The words in a cell. Each paragraph is a line. */
    private String text(XMLStreamReader xml) throws XMLStreamException, SheetException {
        StringBuilder text = new StringBuilder();
        Deque<String> in = new ArrayDeque<>();
        int paragraphs = 0;
        int depth = 1;
        while (depth > 0) {
            int event = Ods.next(xml);
            if (event == XMLStreamReader.END_ELEMENT) {
                depth--;
                if (depth > 0) {
                    in.pop();
                }
            } else if (event == XMLStreamReader.START_ELEMENT) {
                String space = Ods.space(xml);
                String name = xml.getLocalName();
                if (space.equals("office") && name.equals("annotation")) {
                    left(xml, NotKept.NOTES);
                    continue;
                }
                if (space.equals("draw")) {
                    drawing(xml);
                    continue;
                }
                if (!space.equals("text")) {
                    Ods.skip(xml);
                    continue;
                }
                switch (name) {
                    case "p", "h" -> text.append(paragraphs++ > 0 ? "\n" : "");
                    case "s" -> {
                        String many = Ods.attribute(xml, "text", "c");
                        text.append(" ".repeat(many == null ? 1 : OdsStyles.whole(many, Book.LONGEST_TEXT + 1)));
                    }
                    case "tab" -> text.append('\t');
                    case "line-break" -> text.append('\n');
                    case "span" -> {
                        if (Ods.attribute(xml, "text", "style-name") != null) {
                            lost.add(NotKept.WORDS);
                        }
                    }
                    case "a" -> lost.add(NotKept.LINKS);
                    default -> { }
                }
                in.push(name);
                depth++;
            } else if ((event == XMLStreamReader.CHARACTERS || event == XMLStreamReader.CDATA) && !in.isEmpty()) {
                // Spaces next to one another are one, and more are written as an element.
                String some = xml.getText().replaceAll("[ \\t\\n\\r]+", " ");
                text.append(some.startsWith(" ") && (text.isEmpty() || " \n\t".indexOf(text.charAt(text.length() - 1)) >= 0) ? some.substring(1) : some);
            }
            Book.checkText(text.length());
        }
        return text.toString();
    }

    /** Only which rows and columns stay in place. */
    private void settings(XMLStreamReader xml) throws XMLStreamException {
        Deque<String> in = new ArrayDeque<>();
        Map<String, Map<String, String>> says = new HashMap<>();
        while (xml.hasNext()) {
            int event = Ods.next(xml);
            if (event == XMLStreamReader.END_ELEMENT && !in.isEmpty()) {
                in.pop();
            } else if (event == XMLStreamReader.START_ELEMENT) {
                String name = Ods.attribute(xml, "config", "name");
                if (xml.getLocalName().equals("config-item") && in.size() > 1 && name != null) {
                    String sheet = in.pop();
                    boolean table = "Tables".equals(in.peek());
                    in.push(sheet);
                    String value = xml.getElementText();
                    if (table) {
                        says.computeIfAbsent(sheet, k -> new HashMap<>()).put(name, value);
                    }
                    continue;
                }
                in.push(name == null ? "" : name);
            }
        }
        Set<String> done = new HashSet<>();
        for (Table table : tables) {
            Map<String, String> its = says.get(table.name);
            if (its != null && done.add(table.name)) {
                table.frozenColumns = "2".equals(its.get("HorizontalSplitMode")) ? OdsStyles.whole(its.get("HorizontalSplitPosition"), Area.COLUMNS - 1) : 0;
                table.frozenRows = "2".equals(its.get("VerticalSplitMode")) ? OdsStyles.whole(its.get("VerticalSplitPosition"), Area.ROWS - 1) : 0;
            }
        }
    }
}
