package com.dframework.office.numeri;

import com.dframework.office.numeri.NumberFormat.Kind;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What's typed in a cell, and what it means. What can be read in two ways is never guessed: 3/4/2026 is 3 April or 4 March,
 * and 1,234 is a thousand or about one. Until someone says which they mean, it stays as text, and {@link Typed#ask} says what to
 * ask them.
 *
 * @param marks which mark is in a decimal, or null if nobody has said. A point is always read then, and a comma never
 * @param order whether the day or the month is first, or null if nobody has said
 */
public record Entry(Marks marks, Order order) {

    /** Which comes first in a date such as 3/4/2026. */
    public enum Order {
        DAY_FIRST, MONTH_FIRST
    }

    /** What someone has to be asked before a text can be read. */
    public enum Ask {
        DECIMAL_MARK("Is the comma in \u201c%s\u201d a decimal mark, or does it set the thousands apart?"),
        DATE_ORDER("Is the day or the month first in \u201c%s\u201d?");

        private final String question;

        Ask(String question) {
            this.question = question;
        }

        public String question(String typed) {
            return question.formatted(typed.strip());
        }
    }

    /**
     * What was typed.
     *
     * @param looks how it's best shown, for a cell that doesn't say, or null
     * @param ask   what isn't known, or null. The content is text then
     */
    public record Typed(Content content, NumberFormat looks, Ask ask) {
    }

    /** Before anyone has said. */
    public static final Entry UNSAID = new Entry(null, null);

    private static final int FULL_YEAR = 4;
    private static final List<String> MONEY = List.of("\u00a3", "$", "\u20ac", "\u00a5", "\u20b9");
    private static final List<String> MONTHS = List.of("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec");
    private static final List<String> LONG_MONTHS = List.of("january", "february", "march", "april", "may", "june", "july", "august", "september", "october",
            "november", "december");
    private static final Pattern NUMBER = Pattern.compile("([+-]?)([0-9]{1,3}(?:[.,][0-9]{3}){1,20}|[0-9]{1,400})?(?:([.,])([0-9]{0,400}))?([eE][+-]?[0-9]{1,4})?");
    private static final Pattern NUMBERS_DATE = Pattern.compile("([0-9]{1,2})([/.-])([0-9]{1,2})\\2([0-9]{4}|[0-9]{2})");
    private static final Pattern YEAR_FIRST = Pattern.compile("([0-9]{4})-([0-9]{1,2})-([0-9]{1,2})");
    private static final Pattern NAMED = Pattern.compile("([0-9]{1,2})[ -]([A-Za-z]{3,9})[ -]([0-9]{4})");
    private static final Pattern TIME = Pattern.compile("([0-9]{1,4}):([0-9]{2})(?::([0-9]{2}))?");

    /** Reads what was typed in a cell that looks like this. It says what's wrong with a formula that can't be read. */
    public Typed read(String typed, CellFormat cell) throws SheetException {
        Book.checkText(typed.length());
        if (typed.isEmpty()) {
            return new Typed(Value.EMPTY, null, null);
        }
        if (cell.number().kind() == Kind.TEXT) {
            return text(typed);
        }
        if (typed.startsWith("'")) {
            return text(typed.substring(1));   // as people do to keep a number as text
        }
        if (typed.startsWith("=") && typed.length() > 1) {
            return new Typed(Formula.of(typed), null, null);
        }
        Typed plain = plain(typed);
        // In a column of percents, 5 is 5%.
        return plain.content instanceof Value.Number n && plain.looks == null && cell.number().kind() == Kind.PERCENT && !typed.contains("%")
                ? new Typed(new Value.Number(n.n().movePointLeft(2)), null, null) : plain;
    }

    private static Typed text(String text) {
        return new Typed(new Value.Text(text), null, null);
    }

    /** The same, but never a formula: for what comes from another program. */
    Typed plain(String typed) {
        String text = typed.strip();
        if (text.equalsIgnoreCase("true") || text.equalsIgnoreCase("false")) {
            return new Typed(Value.Truth.of(text.equalsIgnoreCase("true")), null, null);
        }
        Typed read = text.isEmpty() || text.length() > 1000 ? null : number(text);
        if (read == null && !text.isEmpty() && text.length() < 40) {
            read = when(text);
        }
        return read == null ? text(typed) : read.ask != null ? new Typed(new Value.Text(typed), null, read.ask) : read;
    }

    private Typed number(String text) {
        String symbol = null;
        boolean after = false;
        String sign = text.startsWith("-") || text.startsWith("+") ? text.substring(0, 1) : "";
        String rest = text.substring(sign.length());
        for (String each : MONEY) {
            if (rest.startsWith(each)) {
                symbol = each;
                rest = rest.substring(1).strip();
            } else if (rest.endsWith(each)) {
                symbol = each;
                after = true;
                rest = rest.substring(0, rest.length() - 1).strip();
            }
        }
        boolean percent = symbol == null && rest.endsWith("%");
        if (percent) {
            rest = rest.substring(0, rest.length() - 1).strip();
        }
        Matcher m = NUMBER.matcher(rest);
        if (!m.matches() || !m.group(1).isEmpty() || m.group(2) == null && (m.group(4) == null || m.group(4).isEmpty())) {
            return null;
        }
        String whole = m.group(2) == null ? "" : m.group(2);
        String mark = m.group(3);
        String part = m.group(4) == null ? "" : m.group(4);
        if (whole.length() > 1 && whole.charAt(0) == '0' && Character.isDigit(whole.charAt(1))) {
            return null;   // 00123 is a code, not a number, and would lose its noughts
        }
        boolean comma = rest.indexOf(',') >= 0;
        if (comma && marks == null) {
            // 1,250.50 and 1,234,567 can only be read one way.
            Typed thousands = new Entry(Marks.POINT, order).number(text);
            Typed decimal = new Entry(Marks.COMMA, order).number(text);
            return decimal == null ? thousands : new Typed(Value.EMPTY, null, Ask.DECIMAL_MARK);
        }
        Marks how = marks == null ? Marks.POINT : marks;
        // 1,234 is all in the first group, and so is 1,234 with a comma for a decimal.
        boolean grouped = whole.indexOf('.') >= 0 || whole.indexOf(',') >= 0;
        if (grouped && mark == null && whole.indexOf(how.decimal()) == whole.lastIndexOf(how.decimal()) && whole.indexOf(how.decimal()) >= 0
                && whole.indexOf(how.group()) < whole.indexOf(how.decimal())) {
            int at = whole.indexOf(how.decimal());
            part = whole.substring(at + 1);
            whole = whole.substring(0, at);
            mark = String.valueOf(how.decimal());
            grouped = whole.indexOf(how.group()) >= 0;
        }
        if (whole.indexOf(how.decimal()) >= 0 || mark != null && mark.charAt(0) != how.decimal()) {
            return null;
        }
        String plain = whole.replace(String.valueOf(how.group()), "");
        BigDecimal n = Numbers.read(sign + (plain.isEmpty() ? "0" : plain) + (part.isEmpty() ? "" : "." + part) + (m.group(5) == null ? "" : m.group(5)));
        if (n == null) {
            return null;   // too long to keep whole
        }
        int places = Math.min(part.length(), NumberFormat.MOST_DECIMALS);
        NumberFormat looks = symbol != null ? new NumberFormat(Kind.MONEY, part.isEmpty() ? 0 : Math.max(2, places), true, symbol, after, null)
                : percent ? NumberFormat.percent(places) : grouped ? NumberFormat.number(places, true)
                : part.endsWith("0") && m.group(5) == null ? NumberFormat.number(places, false) : null;
        return new Typed(new Value.Number(percent ? Numbers.held(n.movePointLeft(2)) : n), looks, null);
    }

    private Typed when(String text) {
        int space = text.lastIndexOf(' ');
        String last = space < 0 ? text : text.substring(space + 1);
        Matcher clock = TIME.matcher(last);
        BigDecimal time = null;
        boolean lasting = false;
        if (clock.matches()) {
            long hours = Long.parseLong(clock.group(1));
            int minutes = Integer.parseInt(clock.group(2));
            int seconds = clock.group(3) == null ? 0 : Integer.parseInt(clock.group(3));
            if (minutes > 59 || seconds > 59) {
                return null;
            }
            lasting = hours > 23;
            time = lasting ? Numbers.held(BigDecimal.valueOf(hours / 24).add(Dates.number(LocalTime.of((int) (hours % 24), minutes, seconds))))
                    : Dates.number(LocalTime.of((int) hours, minutes, seconds));
            if (space < 0) {
                return new Typed(new Value.Number(time), NumberFormat.date(lasting ? DateShape.LASTING
                        : clock.group(3) == null ? DateShape.TIME : DateShape.TIME_SECONDS), null);
            }
        }
        if (lasting || clock.matches() && clock.group(1).length() > 2) {
            return null;
        }
        return date(time == null ? text : text.substring(0, space).strip(), time, time != null && clock.group(3) != null);
    }

    private Typed date(String text, BigDecimal time, boolean seconds) {
        try {
            Matcher m = YEAR_FIRST.matcher(text);
            if (m.matches()) {
                return date(LocalDate.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))), DateShape.YEAR_FIRST, time, seconds);
            }
            m = NAMED.matcher(text);
            if (m.matches()) {
                String name = m.group(2).toLowerCase(Locale.ROOT);
                int month = Math.max(MONTHS.indexOf(name), LONG_MONTHS.indexOf(name)) + 1;
                return month == 0 ? null : date(LocalDate.of(Integer.parseInt(m.group(3)), month, Integer.parseInt(m.group(1))),
                        name.length() > 3 ? DateShape.NAMED_LONG : DateShape.NAMED, time, seconds);
            }
            m = NUMBERS_DATE.matcher(text);
            if (!m.matches()) {
                return null;
            }
            int first = Integer.parseInt(m.group(1));
            int second = Integer.parseInt(m.group(3));
            int year = Integer.parseInt(m.group(4));
            // Two digits are from 1950 to 2049. The cell then shows all four, so that anyone can see.
            year += m.group(4).length() == FULL_YEAR ? 0 : year < 50 ? 2000 : 1900;
            if (order == null) {
                return Math.min(first, second) >= 1 && Math.min(first, second) <= 12 && Math.max(first, second) <= 31 ? new Typed(Value.EMPTY, null, Ask.DATE_ORDER) : null;
            }
            boolean day = order == Order.DAY_FIRST;
            return date(LocalDate.of(year, day ? second : first, day ? first : second),
                    !day ? DateShape.MONTH_FIRST : m.group(2).equals(".") ? DateShape.DOTS : DateShape.DAY_FIRST, time, seconds);
        } catch (DateTimeException e) {
            return null;   // 31/2/2026 is just text
        }
    }

    private static Typed date(LocalDate date, DateShape shape, BigDecimal time, boolean seconds) {
        if (date.getYear() < 1) {
            return null;
        }
        if (time == null) {
            return new Typed(new Value.Number(Dates.number(date)), NumberFormat.date(shape), null);
        }
        DateShape with = switch (shape) {
            case DAY_FIRST, DOTS -> DateShape.DAY_FIRST_TIME;
            case MONTH_FIRST -> DateShape.MONTH_FIRST_TIME;
            default -> seconds ? DateShape.DATE_AND_SECONDS : DateShape.DATE_AND_TIME;
        };
        return new Typed(new Value.Number(Numbers.held(Dates.number(date).add(time))), NumberFormat.date(with), null);
    }

    /**
     * What to show for typing over: typed again, it's the same. All of a number's digits are there, and a text that would be
     * read as something else has a ' before it.
     */
    public String editing(Content content, CellFormat cell) {
        return switch (content) {
            case Formula formula -> formula.source();
            case Value.Number number -> number(number.n(), cell.number());
            case Value.Text text -> {
                boolean same = cell.number().kind() == Kind.TEXT || same(text, cell);
                yield same ? text.text() : "'" + text.text();
            }
            case Value value -> NumberFormat.GENERAL.show(value, Marks.POINT);
        };
    }

    private boolean same(Value.Text text, CellFormat cell) {
        try {
            return read(text.text(), cell).content.equals(text);
        } catch (SheetException e) {
            return false;
        }
    }

    private String number(BigDecimal n, NumberFormat how) {
        Marks mark = marks == null ? Marks.POINT : marks;
        if (how.kind() == Kind.PERCENT) {
            return mark.point(Numbers.whole(Numbers.held(n.movePointRight(2)))) + "%";
        }
        if (how.kind() == Kind.DATE && (how.date() == DateShape.LASTING && n.signum() >= 0 || Dates.is(n))) {
            boolean time = n.stripTrailingZeros().scale() > 0;
            DateShape shape = !how.date().hasDate() ? how.date() == DateShape.LASTING ? how.date() : DateShape.TIME_SECONDS : time ? DateShape.DATE_AND_SECONDS
                    : how.date() == DateShape.MONTH_FIRST && order == Order.MONTH_FIRST || how.date() == DateShape.DAY_FIRST && order == Order.DAY_FIRST
                    ? how.date() : DateShape.YEAR_FIRST;
            String shown = shape.show(n);
            // Only if nothing is left out, such as thousandths of a second, or the date of a time.
            Typed again = when(shown);
            if (again != null && again.content instanceof Value.Number same && same.n().compareTo(n) == 0) {
                return shown;
            }
        }
        return mark.point(Numbers.whole(n));
    }
}
