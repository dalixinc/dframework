package com.dframework.office.numeri;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** How a date or a time is shown. The first can't be taken for another date by anyone. */
public enum DateShape {
    YEAR_FIRST("yyyy-MM-dd"),
    NAMED("d MMM yyyy"),
    NAMED_LONG("d MMMM yyyy"),
    DAY_FIRST("dd/MM/yyyy"),
    MONTH_FIRST("MM/dd/yyyy"),
    DOTS("dd.MM.yyyy"),
    DATE_AND_TIME("yyyy-MM-dd HH:mm"),
    DATE_AND_SECONDS("yyyy-MM-dd HH:mm:ss"),
    DAY_FIRST_TIME("dd/MM/yyyy HH:mm"),
    MONTH_FIRST_TIME("MM/dd/yyyy HH:mm"),
    TIME("HH:mm"),
    TIME_SECONDS("HH:mm:ss"),
    /** Hours that go past 24, for how long something took. */
    LASTING("[H]:mm:ss");

    private static final long HOUR = 3_600_000;

    private final String pattern;
    private final DateTimeFormatter format;

    DateShape(String pattern) {
        this.pattern = pattern;
        this.format = pattern.startsWith("[") ? null : DateTimeFormatter.ofPattern(pattern, Locale.UK);
    }

    /** Its letters, as {@link DateTimeFormatter} has them. */
    String pattern() {
        return pattern;
    }

    public boolean hasDate() {
        return pattern.contains("yyyy");
    }

    public boolean hasTime() {
        return pattern.contains("mm");
    }

    String show(BigDecimal n) {
        if (this == LASTING) {
            long all = Dates.milliseconds(n.abs()).longValue();
            return String.format(Locale.ROOT, "%s%d:%02d:%02d", n.signum() < 0 ? "-" : "", all / HOUR, all / 60_000 % 60, all / 1000 % 60);
        }
        LocalDateTime when = Dates.when(n);
        return when.format(format);
    }

    /** What this looks like, for a list to choose from. */
    public String example() {
        return show(Dates.number(LocalDateTime.of(2026, 12, 30, 14, 5, 9)).subtract(this == LASTING ? BigDecimal.valueOf(46_385) : BigDecimal.ZERO));
    }
}
