package com.dframework.office.numeri;

import com.dframework.office.numeri.CellFormat.Edge;
import com.dframework.office.numeri.NumberFormat.Kind;
import com.dframework.office.numeri.Value.Problem;
import java.io.BufferedWriter;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Writes an OpenDocument spreadsheet. Each formula has what it came to beside it, for programs that don't work it out. */
final class OdsWriter {

    /** Only used in values, but LibreOffice can't read a formula without the first, or see which rows are frozen without the second. */
    private static final String SAID = " xmlns:of=\"urn:oasis:names:tc:opendocument:xmlns:of:1.2\" xmlns:ooo=\"http://openoffice.org/2004/office\"";
    private static final String TOP = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n";
    private static final Map<String, String> CODES = Map.of("\u00a3", "GBP", "$", "USD", "\u20ac", "EUR", "\u00a5", "JPY", "\u20b9", "INR");
    private static final DateTimeFormatter TO_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
    /** Before this, calendars don't agree on which day is which. */
    private static final BigDecimal SURE = Dates.number(LocalDate.of(1583, 1, 1));

    private record Look(CellFormat format, boolean byItself) {
    }

    private final Workbook from;
    private final Map<Look, String> cells = new LinkedHashMap<>();
    private final Map<NumberFormat, String> data = new LinkedHashMap<>();
    private final Map<Double, String> widths = new LinkedHashMap<>();
    private final Map<Double, String> heights = new LinkedHashMap<>();
    private final Writer out;

    private OdsWriter(Workbook from, Writer out) {
        this.from = from;
        this.out = out;
    }

    static void write(Workbook from, OutputStream to) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(to, StandardCharsets.UTF_8);
        // The kind of file is first, and as it is, so that any program can tell what it is from its start.
        byte[] type = Ods.TYPE.getBytes(StandardCharsets.US_ASCII);
        ZipEntry first = new ZipEntry("mimetype");
        first.setMethod(ZipEntry.STORED);
        first.setSize(type.length);
        CRC32 sum = new CRC32();
        sum.update(type);
        first.setCrc(sum.getValue());
        part(zip, first, type);
        zip.putNextEntry(entry("content.xml"));
        Writer out = new BufferedWriter(new OutputStreamWriter(new Limited(zip), StandardCharsets.UTF_8), 1 << 16);
        new OdsWriter(from, out).content();
        out.flush();
        zip.closeEntry();
        part(zip, entry("styles.xml"), (TOP + "<office:document-styles" + spaces() + "><office:styles><style:default-style style:family=\"table-cell\">"
                + "<style:text-properties style:font-name=\"Liberation Sans\" fo:font-family=\"'Liberation Sans', Arial\" fo:font-size=\"10pt\"/></style:default-style>"
                + "<style:style style:name=\"Default\" style:family=\"table-cell\"/></office:styles></office:document-styles>").getBytes(StandardCharsets.UTF_8));
        part(zip, entry("settings.xml"), settings(from.book()).getBytes(StandardCharsets.UTF_8));
        part(zip, entry("META-INF/manifest.xml"), (TOP + "<manifest:manifest xmlns:manifest=\"urn:oasis:names:tc:opendocument:xmlns:manifest:1.0\" manifest:version=\"1.3\">"
                + "<manifest:file-entry manifest:full-path=\"/\" manifest:version=\"1.3\" manifest:media-type=\"" + Ods.TYPE + "\"/>"
                + Stream.of("content.xml", "styles.xml", "settings.xml")
                        .map(each -> "<manifest:file-entry manifest:full-path=\"" + each + "\" manifest:media-type=\"text/xml\"/>").collect(Collectors.joining())
                + "</manifest:manifest>").getBytes(StandardCharsets.UTF_8));
        zip.finish();
    }

    private static ZipEntry entry(String name) {
        ZipEntry entry = new ZipEntry(name);
        entry.setTimeLocal(LocalDateTime.of(2026, 1, 1, 0, 0));   // so the same workbook is always the same file
        return entry;
    }

    private static void part(ZipOutputStream zip, ZipEntry entry, byte[] bytes) throws IOException {
        entry.setTimeLocal(LocalDateTime.of(2026, 1, 1, 0, 0));
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }

    /** Stops at the most that can be opened again. */
    private static final class Limited extends FilterOutputStream {
        private long left = Ods.MOST_UNZIPPED - (128 << 20);

        Limited(OutputStream out) {
            super(out);
        }

        @Override
        public void write(int one) throws IOException {
            write(new byte[] {(byte) one}, 0, 1);
        }

        @Override
        public void write(byte[] some, int at, int length) throws IOException {
            left -= length;
            if (left < 0) {
                throw BookFile.tooLarge();
            }
            out.write(some, at, length);
        }
    }

    private static String spaces() {
        return Ods.SPACES.entrySet().stream().map(each -> " xmlns:" + each.getValue() + "=\"" + each.getKey() + "\"").sorted().collect(Collectors.joining())
                + SAID + " office:version=\"1.3\"";
    }

    private static String escaped(String text) {
        StringBuilder safe = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> safe.append("&amp;");
                case '<' -> safe.append("&lt;");
                case '>' -> safe.append("&gt;");
                case '"' -> safe.append("&quot;");
                case '\n' -> safe.append("&#10;");
                case '\t' -> safe.append("&#9;");
                default -> safe.append(c);
            }
        }
        return safe.toString();
    }

    private void content() throws IOException {
        Book book = from.book();
        for (int i = 0; i < book.sheets().size(); i++) {
            Sheet sheet = book.sheet(i);
            int index = i;
            sheet.columnFormats().values().forEach(each -> name(new Look(each, false)));
            sheet.rowFormats().values().forEach(each -> name(new Look(each, false)));
            sheet.grid().each((row, column, cell) -> name(look(index, row, column, cell)));
            sheet.widths().values().forEach(each -> widths.computeIfAbsent(each, k -> "co" + (widths.size() + 1)));
            sheet.heights().values().forEach(each -> heights.computeIfAbsent(each, k -> "ro" + (heights.size() + 1)));
        }
        out.write(TOP + "<office:document-content" + spaces() + "><office:automatic-styles>");
        for (Map.Entry<Double, String> each : widths.entrySet()) {
            out.write("<style:style style:name=\"" + each.getValue() + "\" style:family=\"table-column\"><style:table-column-properties style:column-width=\""
                    + each.getKey() + "pt\"/></style:style>");
        }
        out.write("<style:style style:name=\"co0\" style:family=\"table-column\"><style:table-column-properties style:column-width=\"" + Sheet.USUAL_WIDTH + "pt\"/></style:style>");
        out.write("<style:style style:name=\"ro0\" style:family=\"table-row\"><style:table-row-properties style:row-height=\"" + Sheet.USUAL_HEIGHT
                + "pt\" style:use-optimal-row-height=\"true\"/></style:style>");
        for (Map.Entry<Double, String> each : heights.entrySet()) {
            out.write("<style:style style:name=\"" + each.getValue() + "\" style:family=\"table-row\"><style:table-row-properties style:row-height=\""
                    + each.getKey() + "pt\" style:use-optimal-row-height=\"false\"/></style:style>");
        }
        for (Map.Entry<NumberFormat, String> each : data.entrySet()) {
            data(each.getKey(), each.getValue());
        }
        for (Map.Entry<Look, String> each : cells.entrySet()) {
            style(each.getKey().format, each.getValue());
        }
        out.write("</office:automatic-styles><office:body><office:spreadsheet><table:calculation-settings table:case-sensitive=\"false\" table:automatic-find-labels=\"false\""
                + " table:use-regular-expressions=\"false\" table:use-wildcards=\"true\"/>");
        for (int i = 0; i < book.sheets().size(); i++) {
            sheet(i, book.sheet(i));
        }
        out.write("</office:spreadsheet></office:body></office:document-content>");
    }

    /** A formula's result is shown as suits it, and other programs have to be told how. */
    private Look look(int sheet, int row, int column, Cell cell) {
        if (cell.content() instanceof Formula && cell.format().number().kind() == Kind.GENERAL && from.value(sheet, row, column) instanceof Value.Number number
                && number.looks() != null) {
            return new Look(cell.format().with(number.looks()), true);
        }
        return new Look(cell.format(), false);
    }

    private String name(Look look) {
        if (look.format.equals(CellFormat.USUAL)) {
            return OdsStyles.DEFAULT;
        }
        String name = cells.get(look);
        if (name == null) {
            name = (look.byItself ? OdsStyles.BY_ITSELF : "ce") + (cells.size() + 1);
            cells.put(look, name);
            if (look.format.number().kind() != Kind.GENERAL) {
                data.computeIfAbsent(look.format.number(), k -> "N" + (100 + data.size()));
            }
        }
        return name;
    }

    private void style(CellFormat format, String name) throws IOException {
        out.write("<style:style style:name=\"" + name + "\" style:family=\"table-cell\" style:parent-style-name=\"Default\""
                + (data.containsKey(format.number()) ? " style:data-style-name=\"" + data.get(format.number()) + "\"" : "") + ">");
        CellFormat.Borders lines = format.borders();
        out.write("<style:table-cell-properties" + (format.fill() == null ? "" : " fo:background-color=\"" + colour(format.fill()) + "\"")
                + edge("top", lines.top()) + edge("right", lines.right()) + edge("bottom", lines.bottom()) + edge("left", lines.left())
                + (format.align() == null ? "" : " style:text-align-source=\"fix\"") + "/>");
        if (format.align() != null) {
            out.write("<style:paragraph-properties fo:text-align=\"" + switch (format.align()) {
                case LEFT -> "start";
                case CENTRE -> "center";
                case RIGHT -> "end";
            } + "\"/>");
        }
        out.write("<style:text-properties" + (format.colour() == null ? "" : " fo:color=\"" + colour(format.colour()) + "\"")
                + (format.bold() ? " fo:font-weight=\"bold\"" : "") + (format.italic() ? " fo:font-style=\"italic\"" : "") + "/></style:style>");
    }

    private static String colour(int rgb) {
        return String.format(Locale.ROOT, "#%06x", rgb & 0xFFFFFF);
    }

    private static String edge(String side, Edge edge) {
        return edge == null ? "" : " fo:border-" + side + "=\"" + edge.weight().points() + "pt solid " + colour(edge.colour()) + "\"";
    }

    private void data(NumberFormat format, String name) throws IOException {
        String named = " style:name=\"" + name + "\"";
        String number = "<number:number number:decimal-places=\"" + format.decimals() + "\" number:min-decimal-places=\"" + format.decimals()
                + "\" number:min-integer-digits=\"1\"" + (format.thousands() ? " number:grouping=\"true\"" : "") + "/>";
        switch (format.kind()) {
            case NUMBER -> out.write("<number:number-style" + named + ">" + number + "</number:number-style>");
            case PERCENT -> out.write("<number:percentage-style" + named + ">" + number + "<number:text>%</number:text></number:percentage-style>");
            case MONEY -> {
                String symbol = "<number:currency-symbol>" + escaped(format.symbol()) + "</number:currency-symbol>";
                out.write("<number:currency-style" + named + ">" + (format.after() ? number + "<number:text> </number:text>" + symbol : symbol + number) + "</number:currency-style>");
            }
            case TEXT -> out.write("<number:text-style" + named + "><number:text-content/></number:text-style>");
            case DATE -> {
                String kind = format.date().hasDate() ? "date-style" : "time-style";
                out.write("<number:" + kind + named + (format.date() == DateShape.LASTING ? " number:truncate-on-overflow=\"false\"" : "") + ">"
                        + pattern(format.date().pattern()) + "</number:" + kind + ">");
            }
            default -> { }
        }
    }

    private static String pattern(String pattern) {
        StringBuilder all = new StringBuilder();
        String left = pattern.replace("[H]", "H");
        while (!left.isEmpty()) {
            char c = left.charAt(0);
            int many = 1;
            while (many < left.length() && left.charAt(many) == c) {
                many++;
            }
            String longer = many > 1 && c != 'M' && c != 'y' || many == 4 || many == 2 ? " number:style=\"long\"" : "";
            all.append(switch (c) {
                case 'y' -> "<number:year" + longer + "/>";
                case 'M' -> "<number:month" + longer + (many > 2 ? " number:textual=\"true\"" : "") + "/>";
                case 'd' -> "<number:day" + longer + "/>";
                case 'H' -> "<number:hours" + longer + "/>";
                case 'm' -> "<number:minutes" + longer + "/>";
                case 's' -> "<number:seconds" + longer + "/>";
                default -> "<number:text>" + String.valueOf(c).repeat(many) + "</number:text>";
            });
            left = left.substring(many);
        }
        return all.toString();
    }

    private static String repeated(String what, int many) {
        return many == 1 ? "" : " table:number-" + what + "-repeated=\"" + many + "\"";
    }

    private void sheet(int index, Sheet sheet) throws IOException {
        out.write("<table:table table:name=\"" + escaped(sheet.name()) + "\">");
        TreeSet<Integer> said = new TreeSet<>(sheet.widths().keySet());
        said.addAll(sheet.columnFormats().keySet());
        for (int column = 0; column < Area.COLUMNS;) {
            Double width = sheet.widths().get(column);
            CellFormat format = sheet.columnFormats().get(column);
            int next = column + 1;
            while (next < Area.COLUMNS && Objects.equals(sheet.widths().get(next), width) && Objects.equals(sheet.columnFormats().get(next), format)) {
                Integer after = width == null && format == null ? said.higher(next) : null;
                next = width == null && format == null ? after == null ? Area.COLUMNS : after : next + 1;
            }
            out.write("<table:table-column table:style-name=\"" + (width == null ? "co0" : widths.get(width)) + "\"" + repeated("columns", next - column)
                    + " table:default-cell-style-name=\"" + (format == null ? OdsStyles.DEFAULT : name(new Look(format, false))) + "\"/>");
            column = next;
        }
        TreeSet<Integer> rows = new TreeSet<>(sheet.heights().keySet());
        rows.addAll(sheet.rowFormats().keySet());
        sheet.grid().each((row, column, cell) -> rows.add(row));
        int at = 0;
        for (int row : rows) {
            empty(row - at);
            row(index, sheet, row);
            at = row + 1;
        }
        empty(at == 0 ? 1 : 0);
        out.write("</table:table>");
    }

    private void empty(int rows) throws IOException {
        if (rows > 0) {
            out.write("<table:table-row table:style-name=\"ro0\"" + repeated("rows", rows) + "><table:table-cell/></table:table-row>");
        }
    }

    private void row(int index, Sheet sheet, int row) throws IOException {
        Double height = sheet.heights().get(row);
        CellFormat whole = sheet.rowFormats().get(row);
        out.write("<table:table-row table:style-name=\"" + (height == null ? "ro0" : heights.get(height)) + "\">");
        String gap = whole == null ? "" : " table:style-name=\"" + name(new Look(whole, false)) + "\"";
        int at = 0;
        Grid.Row cells = sheet.grid().row(row);
        for (int i = 0; cells != null && i < cells.columns().length; i++) {
            int column = cells.columns()[i];
            if (column > at) {
                out.write("<table:table-cell" + gap + repeated("columns", column - at) + "/>");
            }
            cell(index, sheet, row, column, cells.cells()[i]);
            at = column + 1;
        }
        if (at < Area.COLUMNS && (whole != null || at == 0)) {
            out.write("<table:table-cell" + gap + repeated("columns", Area.COLUMNS - at) + "/>");
        }
        out.write("</table:table-row>");
    }

    private void cell(int index, Sheet sheet, int row, int column, Cell cell) throws IOException {
        Look look = look(index, row, column, cell);
        CellFormat usual = sheet.columnFormats().getOrDefault(column, CellFormat.USUAL);
        out.write("<table:table-cell" + (look.format.equals(usual) && !look.byItself && !sheet.rowFormats().containsKey(row) ? "" : " table:style-name=\"" + name(look) + "\""));
        if (cell.content() instanceof Formula formula) {
            out.write(" table:formula=\"" + escaped(OdsFormulas.write(formula)) + "\"");
        }
        Value value = from.value(index, row, column);
        String shown = look.format.number().show(value, Marks.POINT);
        switch (value) {
            case Value.Empty none -> {
                out.write("/>");
                return;
            }
            case Value.Text text -> {
                out.write(" office:value-type=\"string\"");
                shown = text.text();
            }
            case Value.Truth truth -> out.write(" office:value-type=\"boolean\" office:boolean-value=\"" + truth.is() + "\"");
            case Problem problem -> out.write(" office:value-type=\"string\" office:string-value=\"\" calcext:value-type=\"error\"");
            case Value.Number number -> out.write(number(number.n(), look.format.number()));
        }
        out.write(">");
        for (String line : shown.split("\n", -1)) {
            out.write("<text:p>" + spaced(line) + "</text:p>");
        }
        out.write("</table:table-cell>");
    }

    private static String number(BigDecimal n, NumberFormat format) {
        String whole = "=\"" + Numbers.whole(n) + "\"";
        if (format.kind() == Kind.DATE) {
            BigDecimal milliseconds = Dates.milliseconds(n);
            // Only if it's written whole. One that isn't is a number that looks like a date.
            boolean same = Numbers.over(milliseconds, BigDecimal.valueOf(86_400_000)).compareTo(n) == 0;
            if (same && format.date().hasDate() && Dates.is(n) && n.compareTo(SURE) >= 0) {
                LocalDateTime when = Dates.when(n);
                String time = TO_SECONDS.format(when) + part(when.getNano() / 1_000_000);
                return " office:value-type=\"date\" office:date-value=\"" + (n.scale() <= 0 ? when.toLocalDate().toString() : time) + "\"";
            }
            if (same && !format.date().hasDate() && milliseconds.abs().compareTo(BigDecimal.valueOf(1L << 40)) < 0) {
                long all = milliseconds.abs().longValueExact();
                return " office:value-type=\"time\" office:time-value=\"" + (n.signum() < 0 ? "-" : "") + String.format(Locale.ROOT, "PT%02dH%02dM%02d", all / 3_600_000,
                        all / 60_000 % 60, all / 1000 % 60) + part((int) (all % 1000)) + "S\"";
            }
        }
        return switch (format.kind()) {
            case PERCENT -> " office:value-type=\"percentage\" office:value" + whole;
            case MONEY -> " office:value-type=\"currency\"" + (CODES.containsKey(format.symbol()) ? " office:currency=\"" + CODES.get(format.symbol()) + "\"" : "")
                    + " office:value" + whole;
            default -> " office:value-type=\"float\" office:value" + whole;
        };
    }

    private static String part(int milliseconds) {
        return milliseconds == 0 ? "" : String.format(Locale.ROOT, ".%03d", milliseconds);
    }

    /** Spaces that would be taken for one are written out. */
    private static String spaced(String line) {
        StringBuilder all = new StringBuilder();
        int at = 0;
        while (at < line.length()) {
            char c = line.charAt(at);
            if (c == '\t') {
                all.append("<text:tab/>");
                at++;
            } else if (c == ' ' && (at == 0 || at == line.length() - 1 || line.charAt(at + 1) == ' ' || line.charAt(at - 1) == '\t' || line.charAt(at - 1) == ' ')) {
                int many = 0;
                while (at < line.length() && line.charAt(at) == ' ') {
                    many++;
                    at++;
                }
                all.append("<text:s text:c=\"").append(many).append("\"/>");
            } else {
                int end = at + 1;
                while (end < line.length() && line.charAt(end) != '\t' && line.charAt(end) != ' ') {
                    end++;
                }
                all.append(escaped(line.substring(at, end)));
                at = end;
            }
        }
        return all.toString();
    }

    /** Which rows and columns stay in place. */
    private static String settings(Book book) {
        StringBuilder all = new StringBuilder(TOP + "<office:document-settings" + spaces() + "><office:settings><config:config-item-set config:name=\"ooo:view-settings\">"
                + "<config:config-item-map-indexed config:name=\"Views\"><config:config-item-map-entry>"
                + "<config:config-item config:name=\"ViewId\" config:type=\"string\">view1</config:config-item><config:config-item-map-named config:name=\"Tables\">");
        for (Sheet each : book.sheets()) {
            if (each.frozenRows() + each.frozenColumns() > 0) {
                all.append("<config:config-item-map-entry config:name=\"").append(escaped(each.name())).append("\">");
                item(all, "HorizontalSplitMode", "short", each.frozenColumns() > 0 ? 2 : 0);
                item(all, "VerticalSplitMode", "short", each.frozenRows() > 0 ? 2 : 0);
                item(all, "HorizontalSplitPosition", "int", each.frozenColumns());
                item(all, "VerticalSplitPosition", "int", each.frozenRows());
                item(all, "ActiveSplitRange", "short", each.frozenRows() == 0 ? 3 : each.frozenColumns() == 0 ? 2 : 3);
                item(all, "PositionLeft", "int", 0);
                item(all, "PositionRight", "int", each.frozenColumns());
                item(all, "PositionTop", "int", 0);
                item(all, "PositionBottom", "int", each.frozenRows());
                all.append("</config:config-item-map-entry>");
            }
        }
        return all + "</config:config-item-map-named></config:config-item-map-entry></config:config-item-map-indexed></config:config-item-set></office:settings>"
                + "</office:document-settings>";
    }

    private static void item(StringBuilder all, String name, String type, int value) {
        all.append("<config:config-item config:name=\"").append(name).append("\" config:type=\"").append(type).append("\">").append(value).append("</config:config-item>");
    }
}
