package com.dframework.os;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.dframework.os.Operation.Column;
import com.dframework.os.Operation.Output;
import com.dframework.os.Operation.Split;

/**
 * A command's output as rows and columns.
 *
 * @param columns  the titles
 * @param rows     each as long as {@code columns}
 * @param leftOver lines that didn't fit the table, so nothing is dropped silently
 */
public record ResultTable(List<String> columns, List<List<Cell>> rows, List<String> leftOver) {

    /**
     * A value that shows as text but sorts as what it is: numbers by size, with
     * the rest after them.
     */
    public record Cell(String text, Double number) implements Comparable<Cell> {

        private static final Comparator<Cell> ORDER =
                Comparator.comparing(Cell::number, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Cell::text, String.CASE_INSENSITIVE_ORDER);

        @Override
        public int compareTo(Cell other) {
            return ORDER.compare(this, other);
        }

        @Override
        public String toString() {
            return text;
        }
    }

    private static final Pattern PAIR = Pattern.compile("([A-Z0-9:%_-]+)=\"((?:[^\"\\\\]|\\\\.)*)\"");

    public ResultTable {
        columns = List.copyOf(columns);
        rows = List.copyOf(rows);
        leftOver = List.copyOf(leftOver);
    }

    /** Reads {@code lines} the way {@code table} says to. */
    static ResultTable read(Output.Table table, List<String> lines) {
        List<String> leftOver = new ArrayList<>();
        List<List<String>> found = new ArrayList<>();
        if (table.split() == Split.CSV) {
            List<List<String>> records = csv(String.join("\n", lines));
            found.addAll(records.subList(Math.min(1, records.size()), records.size()));   // its heading line
        } else {
            int start = Math.min(start(table, lines) + table.skip(), lines.size());
            for (String line : lines.subList(start, lines.size())) {
                if (line.isBlank()) {
                    continue;
                }
                List<String> fields = fields(table, line);
                if (fields.isEmpty()) {
                    leftOver.add(line);
                } else {
                    found.add(fields);
                }
            }
        }
        List<Column> shown = table.columns().stream().filter(Objects::nonNull).toList();
        List<List<Cell>> rows = new ArrayList<>();
        for (List<String> fields : found) {
            List<Cell> row = new ArrayList<>();
            for (int i = 0; i < table.columns().size(); i++) {
                Column column = table.columns().get(i);
                if (column != null) {
                    row.add(cell(i < fields.size() && fields.get(i) != null ? fields.get(i) : "", column.kind()));
                }
            }
            rows.add(List.copyOf(row));
        }
        List<String> titles = shown.stream().map(Column::title).toList();
        int by = titles.indexOf(table.sort());
        if (by >= 0) {
            Comparator<Cell> order = table.descending()
                    // Biggest first, but still with the blanks last.
                    ? Comparator.comparing(Cell::number, Comparator.nullsLast(Comparator.reverseOrder()))
                            .thenComparing(Cell::text, String.CASE_INSENSITIVE_ORDER.reversed())
                    : Comparator.naturalOrder();
            rows.sort(Comparator.comparing(row -> row.get(by), order));
        }
        return new ResultTable(titles, rows, leftOver);
    }

    private static int start(Output.Table table, List<String> lines) {
        for (int i = lines.size() - 1; table.after() != null && i >= 0; i--) {
            if (table.after().matcher(lines.get(i)).matches()) {
                return i + 1;
            }
        }
        return 0;
    }

    /** One line's fields, or none if it doesn't fit. */
    private static List<String> fields(Output.Table table, String line) {
        int count = table.columns().size();
        return switch (table.split()) {
            case WORDS -> List.of(line.strip().split("\\s+", count));
            case TABS -> List.of(line.split("\t", count));
            case COLONS -> List.of(line.split(":", count));
            case PATTERN -> {
                Matcher matcher = table.pattern().matcher(line);
                List<String> groups = new ArrayList<>();
                if (matcher.matches()) {
                    for (int i = 1; i <= count; i++) {
                        groups.add(matcher.group(i));
                    }
                }
                yield groups;
            }
            case PAIRS -> {
                Map<String, String> pairs = new LinkedHashMap<>();
                Matcher matcher = PAIR.matcher(line);
                while (matcher.find()) {
                    pairs.put(matcher.group(1), unescape(matcher.group(2)));
                }
                yield List.copyOf(pairs.values());
            }
            case CSV -> throw new IllegalStateException("read all at once");
        };
    }

    /** util-linux writes awkward characters as {@code \x0a}, byte by byte. */
    private static String unescape(String text) {
        if (text.indexOf('\\') < 0) {
            return text;
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] in = text.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < in.length; i++) {
            if (in[i] == '\\' && i + 3 < in.length && in[i + 1] == 'x' && Character.digit(in[i + 2], 16) >= 0
                    && Character.digit(in[i + 3], 16) >= 0) {
                bytes.write(Character.digit(in[i + 2], 16) * 16 + Character.digit(in[i + 3], 16));
                i += 3;
            } else if (in[i] == '\\' && i + 1 < in.length) {
                bytes.write(in[++i]);
            } else {
                bytes.write(in[i]);
            }
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static Cell cell(String raw, Column.Kind kind) {
        // Windows gives a volume with no letter the letter "nothing at all", and a message its own line ends.
        String text = raw.replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        if (kind == Column.Kind.TEXT) {
            return new Cell(text, null);
        }
        try {
            double number = Double.parseDouble(text.replaceFirst("%$", ""));
            return switch (kind) {
                case BYTES -> new Cell(SystemInfo.size((long) number), number);
                case KILOBYTES -> new Cell(SystemInfo.size((long) (number * 1024)), number);
                default -> new Cell(text, number);
            };
        } catch (NumberFormatException notANumber) {
            return new Cell(text, null);
        }
    }

    /** Comma-separated records; a value in quotes can hold commas, line ends and doubled quotes. */
    private static List<List<String>> csv(String text) {
        List<List<String>> records = new ArrayList<>();
        List<String> record = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c != '"') {
                    value.append(c);
                } else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    value.append('"');
                    i++;
                } else {
                    quoted = false;
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                record.add(value.toString());
                value.setLength(0);
            } else if (c == '\n') {
                endRecord(records, record, value);
                record = new ArrayList<>();
            } else {
                value.append(c);
            }
        }
        endRecord(records, record, value);
        return records;
    }

    private static void endRecord(List<List<String>> records, List<String> record, StringBuilder value) {
        if (!record.isEmpty() || !value.isEmpty()) {
            record.add(value.toString());
            records.add(record);
        }
        value.setLength(0);
    }

    /** Tab-separated, with headings, for pasting into a spreadsheet. */
    public String asText() {
        StringBuilder text = new StringBuilder(String.join("\t", columns)).append('\n');
        for (List<Cell> row : rows) {
            text.append(String.join("\t", row.stream().map(Cell::text).toList())).append('\n');
        }
        return text.toString();
    }
}
