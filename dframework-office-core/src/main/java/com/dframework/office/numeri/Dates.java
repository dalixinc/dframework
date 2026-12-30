package com.dframework.office.numeri;

import com.dframework.office.numeri.Value.Problem;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

/**
 * Dates. A date is a number: the days since 30 December 1899, with the time as a part of a day. So a week later is + 7, and
 * one date less another is the days between. LibreOffice counts the same way, and so does Microsoft Excel from 1 March 1900.
 * Only how a cell is shown says that its number is a date. A date has no time zone.
 */
public final class Dates {

    private static final LocalDate FIRST = LocalDate.of(1899, 12, 30);
    private static final MathContext EXACT = new MathContext(Numbers.DIGITS, RoundingMode.HALF_EVEN);
    private static final BigDecimal DAY = BigDecimal.valueOf(86_400_000);
    private static final BigDecimal EARLIEST = number(LocalDate.of(1, 1, 1));
    private static final BigDecimal LATEST = number(LocalDate.of(9999, 12, 31)).add(BigDecimal.ONE);

    private Dates() {
    }

    public static BigDecimal number(LocalDate date) {
        return BigDecimal.valueOf(ChronoUnit.DAYS.between(FIRST, date));
    }

    /** To a thousandth of a second. */
    public static BigDecimal number(LocalTime time) {
        return Numbers.held(BigDecimal.valueOf(time.toNanoOfDay() / 1_000_000).divide(DAY, EXACT));
    }

    public static BigDecimal number(LocalDateTime when) {
        return Numbers.held(number(when.toLocalDate()).add(number(when.toLocalTime())));
    }

    /** Whether there's a date for this number: from the year 1 to 9999. */
    public static boolean is(BigDecimal n) {
        return n.compareTo(EARLIEST) >= 0 && n.compareTo(LATEST) < 0;
    }

    static BigDecimal milliseconds(BigDecimal days) {
        return days.multiply(DAY).setScale(0, RoundingMode.HALF_UP);
    }

    /** The date and time that a number is. */
    public static LocalDateTime when(BigDecimal n) {
        if (!is(n)) {
            throw new Stop(Problem.Kind.NUMBER, "There's no date for the number " + Numbers.general(n) + ".");
        }
        return FIRST.atStartOfDay().plus(milliseconds(n).longValueExact(), ChronoUnit.MILLIS);
    }
}
