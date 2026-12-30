package com.dframework.office.numeri;

import com.dframework.office.numeri.Value.Problem;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * Arithmetic. A number is a decimal, as people write it, with up to 34 digits. So 0.1 + 0.2 is exactly 0.3, and a column of
 * pounds and pence comes to what it does on paper. Only what has no end, such as a third, is rounded, at the 34th digit.
 */
final class Numbers {

    /** The most digits a number has. */
    static final int DIGITS = 34;
    private static final MathContext HELD = new MathContext(DIGITS, RoundingMode.HALF_EVEN);
    /** Two that are the same this far are the same: a third, three times over, is 1. */
    private static final int COMPARED = 30;
    private static final MathContext TO_COMPARE = new MathContext(COMPARED, RoundingMode.HALF_EVEN);
    /** How many digits of a fraction are shown when nobody has said. */
    private static final MathContext SHOWN = new MathContext(15, RoundingMode.HALF_UP);
    /** The largest is just under 1 with this many noughts, as in other spreadsheets, so that a file can go between them. */
    private static final int LARGEST = 308;
    private static final int LONGEST_SHOWN = 21;
    private static final int PLAIN = 40;
    private static final Pattern PLAINLY = Pattern.compile("[+-]?(\\d{1,400}(\\.\\d{0,400})?|\\.\\d{1,400})([eE][+-]?\\d{1,4})?");

    private Numbers() {
    }

    /** How many digits it has before the point. Below nought for a small one. */
    private static long size(BigDecimal n) {
        return (long) n.precision() - n.scale();
    }

    /** The number as it's held: rounded if it's too long, and written in one way only, so that equal ones are equal. */
    static BigDecimal held(BigDecimal n) {
        BigDecimal rounded = n.precision() > DIGITS ? n.round(HELD) : n;
        if (rounded.signum() == 0 || size(rounded) < -LARGEST) {
            return BigDecimal.ZERO;
        }
        if (size(rounded) > LARGEST) {
            throw new Stop(Problem.Kind.NUMBER, "This comes to a number that's too large.");
        }
        BigDecimal plain = rounded.scale() == 0 ? rounded : rounded.stripTrailingZeros();
        return plain.scale() < 0 ? plain.setScale(0) : plain;
    }

    private static boolean rounded(BigDecimal n) {
        return n.precision() > COMPARED;
    }

    static BigDecimal add(BigDecimal a, BigDecimal b) {
        BigDecimal sum = a.add(b);
        // What's left when a rounded number is taken from what it should have been is only the rounding.
        if (sum.signum() != 0 && (rounded(a) || rounded(b)) && size(sum) < Math.max(size(a), size(b)) - COMPARED) {
            return BigDecimal.ZERO;
        }
        return held(sum);
    }

    static BigDecimal times(BigDecimal a, BigDecimal b) {
        return held(a.multiply(b));
    }

    static BigDecimal over(BigDecimal a, BigDecimal b) {
        if (b.signum() == 0) {
            throw new Stop(Problem.of(Problem.Kind.DIVIDED_BY_ZERO));
        }
        return held(a.divide(b, HELD));
    }

    static BigDecimal power(BigDecimal a, BigDecimal b) {
        if (a.signum() == 0 && b.signum() < 0) {
            throw new Stop(Problem.of(Problem.Kind.DIVIDED_BY_ZERO));
        }
        if (b.scale() <= 0 && b.abs().compareTo(BigDecimal.valueOf(999_999)) <= 0) {
            try {
                BigDecimal up = a.pow(Math.abs(b.intValueExact()), HELD);
                return b.signum() < 0 ? up.signum() == 0 ? BigDecimal.ZERO : held(BigDecimal.ONE.divide(up, HELD)) : held(up);
            } catch (ArithmeticException e) {   // more noughts than can be counted
                throw new Stop(Problem.Kind.NUMBER, "This comes to a number that's too large.");
            }
        }
        double about = Math.pow(a.doubleValue(), b.doubleValue());
        if (Double.isNaN(about)) {
            throw new Stop(Problem.Kind.NUMBER, "There's no such power of a number below zero.");
        }
        if (Double.isInfinite(about)) {
            throw new Stop(Problem.Kind.NUMBER, "This comes to a number that's too large.");
        }
        return held(BigDecimal.valueOf(about).round(SHOWN));   // it's only right this far, so 4 ^ 0.5 is 2
    }

    static BigDecimal round(BigDecimal n, int places) {
        BigDecimal sure = rounded(n) ? n.round(TO_COMPARE) : n;
        return sure.scale() <= places ? held(sure) : held(sure.setScale(places, RoundingMode.HALF_UP));
    }

    static int compare(BigDecimal a, BigDecimal b) {
        return rounded(a) || rounded(b) ? a.round(TO_COMPARE).compareTo(b.round(TO_COMPARE)) : a.compareTo(b);
    }

    /** A form in which equal numbers are equal, for looking them up. */
    static BigDecimal key(BigDecimal n) {
        return rounded(n) ? held(n.round(TO_COMPARE)) : n;
    }

    /** The number that this is, written with a point and nothing else, or null if it isn't one, or if it's too long to keep whole. */
    static BigDecimal read(String text) {
        if (text.isEmpty() || !PLAINLY.matcher(text).matches()) {
            return null;
        }
        BigDecimal n = new BigDecimal(text);
        if (n.signum() != 0 && (n.stripTrailingZeros().precision() > DIGITS || size(n) > LARGEST || size(n) < -LARGEST)) {
            return null;
        }
        return held(n);
    }

    /** All of it, for typing over and for files. */
    static String whole(BigDecimal n) {
        return Math.abs(size(n)) <= PLAIN ? n.toPlainString() : small(n.unscaledValue().toString(), size(n) - 1, n.signum() < 0);
    }

    /** As a cell shows it when nobody has said how: whole if it has no fraction, and to 15 digits if it has. */
    static String general(BigDecimal n) {
        if (n.scale() <= 0 && n.precision() <= LONGEST_SHOWN) {
            return n.toPlainString();
        }
        BigDecimal shown = n.round(SHOWN).stripTrailingZeros();
        long size = size(shown);
        return size > LONGEST_SHOWN || size < -5 ? small(shown.unscaledValue().toString(), size - 1, n.signum() < 0) : shown.toPlainString();
    }

    /** Such as 1.5E+30. */
    private static String small(String digits, long power, boolean below) {
        String plain = below ? digits.substring(1) : digits;
        int end = plain.length();
        while (end > 1 && plain.charAt(end - 1) == '0') {
            end--;
        }
        return (below ? "-" : "") + plain.charAt(0) + (end > 1 ? "." + plain.substring(1, end) : "") + "E" + (power < 0 ? "-" : "+") + Math.abs(power);
    }
}
