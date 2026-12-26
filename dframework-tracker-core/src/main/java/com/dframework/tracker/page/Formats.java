package com.dframework.tracker.page;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * How Tracker Three shows and reads dates, times and other values, the same in Swing and JavaFX. Dates are shown as
 * Tracker Two showed them, such as "26 Dec 2026"; they can be typed that way, as "26/12/2026", or as "2026-12-26".
 */
public final class Formats {

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK);
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.UK);
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", Locale.UK);

    private static final List<DateTimeFormatter> DATES = List.of(DATE, DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("d/M/yyyy"), DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.UK),
            DateTimeFormatter.ofPattern("d-M-yyyy"));

    private Formats() {
    }

    /** A value as a field or a table cell shows it. */
    public static String show(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime time) {
            return DATE_TIME.format(time);
        }
        if (value instanceof LocalDate date) {
            return DATE.format(date);
        }
        if (value instanceof LocalTime time) {
            return TIME.format(time);
        }
        if (value instanceof Duration duration) {
            return duration(duration);
        }
        if (value instanceof Boolean yes) {
            return yes ? "Yes" : "";
        }
        if (value instanceof char[]) {
            return "";
        }
        return value.toString();
    }

    /** Such as "1:05", hours and minutes. */
    public static String duration(Duration duration) {
        long minutes = duration.toMinutes();
        return minutes / 60 + ":" + String.format("%02d", minutes % 60);
    }

    /**
     * Reads what was typed into a field of this kind. Blank gives {@code null}.
     *
     * @throws IllegalArgumentException with a plain sentence, if it can't be read
     */
    public static Object read(Kind kind, String text) {
        String typed = text == null ? "" : text.strip();
        if (typed.isEmpty()) {
            return switch (kind) {
                case TEXT, LONG_TEXT -> "";
                default -> null;
            };
        }
        return switch (kind) {
            case DATE -> date(typed);
            case TIME -> time(typed);
            case DATE_TIME -> dateTime(typed);
            case NUMBER -> number(typed);
            default -> typed;
        };
    }

    private static LocalDate date(String typed) {
        for (DateTimeFormatter format : DATES) {
            try {
                return LocalDate.parse(typed, format);
            } catch (DateTimeParseException e) {
                // try the next
            }
        }
        throw new IllegalArgumentException("Type a date such as 26 Dec 2026, not \"" + typed + "\".");
    }

    private static LocalTime time(String typed) {
        String t = typed.replace('.', ':').replace('h', ':');
        if (t.matches("\\d{3,4}")) {
            t = t.substring(0, t.length() - 2) + ":" + t.substring(t.length() - 2);
        }
        try {
            return LocalTime.parse(t.length() == 4 ? "0" + t : t);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Type a time such as 09:30, not \"" + typed + "\".");
        }
    }

    private static LocalDateTime dateTime(String typed) {
        int space = typed.lastIndexOf(' ');
        if (space > 0 && typed.substring(space + 1).matches("\\d{1,2}[:.h]\\d{2}")) {
            return date(typed.substring(0, space).strip()).atTime(time(typed.substring(space + 1)));
        }
        return date(typed).atStartOfDay();
    }

    private static Integer number(String typed) {
        try {
            return Integer.valueOf(typed.replace(" ", ""));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Type a whole number, not \"" + typed + "\".");
        }
    }
}
