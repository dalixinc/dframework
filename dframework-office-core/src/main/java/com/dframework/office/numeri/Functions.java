package com.dframework.office.numeri;

import com.dframework.office.numeri.Value.Problem;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/**
 * Every function there is. To add one, add a line here: its name, how many things it's given, how it's written, what it does,
 * and the work. Then it can be typed, read from a file and saved in one, and it's in the list that people choose from.
 */
public final class Functions {

    private static final Map<String, Function> ALL = new TreeMap<>();
    /** The ones whose answer changes by itself. */
    private static final Set<String> MOVING = Set.of("NOW", "TODAY");

    static {
        add("SUM", 1, Function.ANY, "SUM(numbers, \u2026)", "Adds numbers up. Text in cells is left out", Functions::sum);
        add("AVERAGE", 1, Function.ANY, "AVERAGE(numbers, \u2026)", "The sum of the numbers, divided by how many there are", Functions::average);
        add("MIN", 1, Function.ANY, "MIN(numbers, \u2026)", "The smallest number", given -> most(given, (a, b) -> Numbers.compare(a.n(), b.n()) <= 0 ? a : b));
        add("MAX", 1, Function.ANY, "MAX(numbers, \u2026)", "The largest number", given -> most(given, (a, b) -> Numbers.compare(a.n(), b.n()) >= 0 ? a : b));
        add("COUNT", 1, Function.ANY, "COUNT(cells, \u2026)", "How many of them are numbers", given -> count(given, value -> value instanceof Value.Number ? 1 : 0));
        add("COUNTA", 1, Function.ANY, "COUNTA(cells, \u2026)", "How many of them have something in them", given -> count(given, value -> value == Value.EMPTY ? 0 : 1));
        add("ROUND", 1, 2, "ROUND(number, places)", "Rounds a number. A half goes away from zero, and -2 places is to the hundred", given ->
                new Value.Number(Numbers.round(given.n(0), given.has(1) ? given.whole(1, -300, 300, "The number of places") : 0), given.number(0).looks()));
        add("ABS", 1, 1, "ABS(number)", "The number without its minus sign", given -> new Value.Number(given.n(0).abs(), given.number(0).looks()));

        add("IF", 2, 3, "IF(test, then, otherwise)", "One value if the test is true, and another if it isn't", given ->
                given.truth(0) ? given.value(1) : given.has(2) ? given.value(2) : Value.FALSE);
        add("AND", 1, Function.ANY, "AND(tests, \u2026)", "True if they all are", given -> tests(given, true));
        add("OR", 1, Function.ANY, "OR(tests, \u2026)", "True if any of them is", given -> tests(given, false));
        add("NOT", 1, 1, "NOT(test)", "True if it's false, and false if it's true", given -> Value.Truth.of(!given.truth(0)));
        add("IFERROR", 2, 2, "IFERROR(value, instead)", "The value, or something instead if it has a problem", given ->
                given.any(0) instanceof Problem ? given.value(1) : given.any(0));

        add("SUMIF", 2, 3, "SUMIF(cells, what, sum)", "Adds the numbers beside the cells that fit, such as \">5\" or \"paid\"", Functions::sumIf);
        add("COUNTIF", 2, 2, "COUNTIF(cells, what)", "How many cells fit, such as \">5\" or \"paid\"", Functions::countIf);
        add("VLOOKUP", 3, 4, "VLOOKUP(what, cells, column, near)", "Finds a value in the first column, and gives what's beside it. With FALSE at the end it has"
                + " to be just that value. Without, the first column has to be in order", Functions::vlookup);

        add("CONCAT", 1, Function.ANY, "CONCAT(texts, \u2026)", "Puts texts together", Functions::concat);
        add("LEFT", 1, 2, "LEFT(text, letters)", "The first letters of a text", given -> cut(given.text(0), 0, given.has(1) ? letters(given, 1) : 1));
        add("RIGHT", 1, 2, "RIGHT(text, letters)", "The last letters of a text", given -> {
            String text = given.text(0);
            int many = given.has(1) ? letters(given, 1) : 1;
            return cut(text, Math.max(0, text.codePointCount(0, text.length()) - many), many);
        });
        add("MID", 3, 3, "MID(text, start, letters)", "Some letters from the middle of a text. The first letter is 1", given ->
                cut(given.text(0), given.whole(1, 1, Integer.MAX_VALUE, "The start") - 1, letters(given, 2)));
        add("LEN", 1, 1, "LEN(text)", "How many letters a text has", given -> Value.Number.of(given.text(0).codePointCount(0, given.text(0).length())));
        add("UPPER", 1, 1, "UPPER(text)", "The text in capitals", given -> Work.text(given.text(0).toUpperCase(Locale.ROOT)));
        add("LOWER", 1, 1, "LOWER(text)", "The text in small letters", given -> Work.text(given.text(0).toLowerCase(Locale.ROOT)));
        add("TRIM", 1, 1, "TRIM(text)", "The text without spaces at its ends, and with one between words", given ->
                Work.text(given.text(0).replaceAll(" {2,}", " ").replaceAll("^ | $", "")));

        add("TODAY", 0, 0, "TODAY()", "Today's date", given -> date(given.now().toLocalDate()));
        add("NOW", 0, 0, "NOW()", "The date and time now", given ->
                new Value.Number(Dates.number(given.now()), NumberFormat.date(DateShape.DATE_AND_TIME)));
        add("DATE", 3, 3, "DATE(year, month, day)", "A date. The year has four digits, and month 13 is January of the next year", Functions::date);
        add("YEAR", 1, 1, "YEAR(date)", "A date's year", given -> part(given, LocalDateTime::getYear));
        add("MONTH", 1, 1, "MONTH(date)", "A date's month, from 1 to 12", given -> part(given, LocalDateTime::getMonthValue));
        add("DAY", 1, 1, "DAY(date)", "A date's day of the month", given -> part(given, LocalDateTime::getDayOfMonth));
    }

    private Functions() {
    }

    private static void add(String name, int least, int most, String how, String what, Function.Work work) {
        ALL.put(name, new Function(name, least, most, how, what, work));
    }

    /** The one with this name, or null. */
    public static Function named(String name) {
        return ALL.get(name.toUpperCase(Locale.ROOT));
    }

    /** All of them, by name, for a list. */
    public static Collection<Function> all() {
        return Collections.unmodifiableCollection(ALL.values());
    }

    static boolean moves(String name) {
        return MOVING.contains(name);
    }

    /** Every number it was given: all the numbers in cells, and anything else that's given as a number. */
    private static void numbers(Given given, Consumer<Value.Number> each) {
        for (int i = 0; i < given.count(); i++) {
            Given.Place place = given.place(i);
            if (place == null) {
                each.accept(given.number(i));
            } else {
                place.each((down, across, value) -> {
                    if (value instanceof Problem problem) {
                        throw new Stop(problem);
                    }
                    if (value instanceof Value.Number number) {
                        each.accept(number);
                    }
                });
            }
        }
    }

    /** Adds up exactly, and rounds once at the end if it has to. */
    private static final class Total {
        private BigDecimal sum = BigDecimal.ZERO;
        private long many;
        private NumberFormat looks;

        void add(Value.Number number) {
            sum = sum.add(number.n());
            looks = many++ == 0 ? number.looks() : looks;
        }

        Value sum() {
            boolean time = looks != null && looks.date() != null && !looks.date().hasDate();
            return new Value.Number(Numbers.held(sum), time ? NumberFormat.date(DateShape.LASTING) : looks != null && looks.date() != null ? null : looks);
        }
    }

    private static Value sum(Given given) {
        Total total = new Total();
        numbers(given, total::add);
        return total.sum();
    }

    private static Value average(Given given) {
        Total total = new Total();
        numbers(given, total::add);
        if (total.many == 0) {
            throw new Stop(Problem.Kind.DIVIDED_BY_ZERO, "There are no numbers to take the average of.");
        }
        return new Value.Number(Numbers.over(Numbers.held(total.sum), BigDecimal.valueOf(total.many)), total.looks);
    }

    private static Value most(Given given, BinaryOperator<Value.Number> choose) {
        Value.Number[] best = new Value.Number[1];
        numbers(given, number -> best[0] = best[0] == null ? number : choose.apply(best[0], number));
        return best[0] == null ? Value.Number.of(0) : best[0];
    }

    private static Value count(Given given, ToIntFunction<Value> one) {
        long[] many = new long[1];
        for (int i = 0; i < given.count(); i++) {
            Given.Place place = given.place(i);
            if (place == null) {
                many[0] += one.applyAsInt(given.any(i));
            } else {
                place.each((down, across, value) -> many[0] += one.applyAsInt(value));
            }
        }
        return Value.Number.of(many[0]);
    }

    private static Value tests(Given given, boolean all) {
        boolean[] is = {all, false};
        for (int i = 0; i < given.count(); i++) {
            Given.Place place = given.place(i);
            if (place == null) {
                is[0] = all ? is[0] & given.truth(i) : is[0] | given.truth(i);
                is[1] = true;
            } else {
                place.each((down, across, value) -> {
                    if (value instanceof Problem || value instanceof Value.Truth || value instanceof Value.Number) {
                        boolean truth = Work.truth(value instanceof Problem problem ? stop(problem) : value);
                        is[0] = all ? is[0] & truth : is[0] | truth;
                        is[1] = true;
                    }
                });
            }
        }
        if (!is[1]) {
            throw new Stop(Problem.Kind.WRONG_KIND, "There's nothing true or false in those cells.");
        }
        return Value.Truth.of(is[0]);
    }

    private static Value stop(Problem problem) {
        throw new Stop(problem);
    }

    private static Given.Place cells(Given given, int which, String name) {
        Given.Place place = given.place(which);
        if (place == null) {
            given.value(which);   // says what's wrong with it, if something is
            throw new Stop(Problem.Kind.WRONG_KIND, name + " needs some cells there, such as A1:A9.");
        }
        return place;
    }

    private static Value sumIf(Given given) {
        Given.Place looked = cells(given, 0, "SUMIF");
        Criterion wanted = new Criterion(given.value(1));
        Total total = new Total();
        // From the numbers, not from what's looked at, as there can be numbers beside cells with nothing in them.
        (given.has(2) ? cells(given, 2, "SUMIF").like(looked.area()) : looked).each((down, across, value) -> {
            if (!(value instanceof Value.Number) && !(value instanceof Problem) || !wanted.fits(looked.at(down, across))) {
                return;
            }
            total.add((Value.Number) (value instanceof Problem problem ? stop(problem) : value));
        });
        return total.sum();
    }

    private static Value countIf(Given given) {
        Given.Place looked = cells(given, 0, "COUNTIF");
        Criterion wanted = new Criterion(given.value(1));
        long[] many = new long[2];
        looked.each((down, across, value) -> {
            many[0] += wanted.fits(value) ? 1 : 0;
            many[1]++;
        });
        return Value.Number.of(many[0] + (wanted.fits(Value.EMPTY) ? looked.area().size() - many[1] : 0));
    }

    private static Value vlookup(Given given) {
        Value wanted = given.value(0);
        Given.Place cells = cells(given, 1, "VLOOKUP");
        int column = given.whole(2, 1, Area.COLUMNS, "The column");
        if (column > cells.area().width()) {
            throw new Stop(Problem.Kind.NO_CELL, "VLOOKUP was asked for column " + column + ", and those cells have only " + cells.area().width() + ".");
        }
        boolean near = !given.has(3) || given.truth(3);
        int down = near ? cells.firstColumn().upTo(wanted) : cells.firstColumn().same(wanted);
        if (down < 0) {
            throw new Stop(Problem.Kind.NOT_FOUND, "VLOOKUP didn't find \u201c" + Work.text(wanted) + "\u201d in the first column.");
        }
        return cells.at(down, column - 1);
    }

    private static Value concat(Given given) {
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < given.count(); i++) {
            Given.Place place = given.place(i);
            if (place == null) {
                all.append(given.text(i));
            } else {
                place.each((down, across, value) -> {
                    all.append(Work.text(value));
                    Work.text(all.length() > Work.LONGEST_TEXT ? all.toString() : "");
                });
            }
        }
        return Work.text(all.toString());
    }

    private static int letters(Given given, int which) {
        return given.whole(which, 0, Integer.MAX_VALUE, "The number of letters");
    }

    /** Letters are counted as people see them, more or less: one that takes two places in memory isn't cut in half. */
    private static Value cut(String text, int from, int many) {
        int all = text.codePointCount(0, text.length());
        if (from >= all) {
            return new Value.Text("");
        }
        int start = text.offsetByCodePoints(0, from);
        return new Value.Text(text.substring(start, text.offsetByCodePoints(start, Math.min(many, all - from))));
    }

    private static Value date(LocalDate date) {
        return new Value.Number(Dates.number(date), NumberFormat.date(DateShape.YEAR_FIRST));
    }

    private static Value date(Given given) {
        int year = given.whole(0, 1000, 9999, "The year");
        try {
            LocalDate date = LocalDate.of(year, 1, 1).plusMonths(given.whole(1, -9999, 9999, "The month") - 1L)
                    .plusDays(given.whole(2, -999_999, 999_999, "The day") - 1L);
            if (date.getYear() >= 1 && date.getYear() <= 9999) {
                return date(date);
            }
        } catch (DateTimeException e) {
            // Said below.
        }
        throw new Stop(Problem.Kind.NUMBER, "There's no such date.");
    }

    private static Value part(Given given, ToIntFunction<LocalDateTime> part) {
        return Value.Number.of(part.applyAsInt(Dates.when(given.n(0))));
    }
}
