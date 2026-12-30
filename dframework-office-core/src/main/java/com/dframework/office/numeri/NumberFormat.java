package com.dframework.office.numeri;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * How a number is shown. It never changes the number.
 *
 * @param decimals  how many digits after the point, for all but general, dates and text
 * @param thousands whether the thousands are set apart
 * @param symbol    the money, such as £, or null
 * @param after     whether the symbol goes after the number
 * @param date      how a date is shown, or null
 */
public record NumberFormat(Kind kind, int decimals, boolean thousands, String symbol, boolean after, DateShape date) {

    /** A kind of format. */
    public enum Kind {
        GENERAL, NUMBER, MONEY, PERCENT, DATE,
        /** What's typed is kept as it is, so 00123 stays 00123. */
        TEXT
    }

    public static final int MOST_DECIMALS = 20;
    public static final NumberFormat GENERAL = new NumberFormat(Kind.GENERAL, 0, false, null, false, null);
    public static final NumberFormat TEXT = new NumberFormat(Kind.TEXT, 0, false, null, false, null);

    public NumberFormat {
        if (decimals < 0 || decimals > MOST_DECIMALS) {
            throw new IllegalArgumentException("decimals: " + decimals);
        }
    }

    public static NumberFormat number(int decimals, boolean thousands) {
        return new NumberFormat(Kind.NUMBER, decimals, thousands, null, false, null);
    }

    public static NumberFormat money(String symbol, int decimals) {
        return new NumberFormat(Kind.MONEY, decimals, true, symbol, false, null);
    }

    public static NumberFormat percent(int decimals) {
        return new NumberFormat(Kind.PERCENT, decimals, false, null, false, null);
    }

    public static NumberFormat date(DateShape shape) {
        return new NumberFormat(Kind.DATE, 0, false, null, false, shape);
    }

    /** The same with more or fewer decimal places, for the buttons that do that. */
    public NumberFormat withDecimals(int places) {
        int many = Math.clamp(places, 0, MOST_DECIMALS);
        return switch (kind) {
            case NUMBER, MONEY, PERCENT -> new NumberFormat(kind, many, thousands, symbol, after, null);
            default -> number(many, false);
        };
    }

    /** What a cell with this format shows for a value. */
    public String show(Value value, Marks marks) {
        return switch (value) {
            case Value.Empty none -> "";
            case Value.Text text -> text.text();
            case Value.Truth truth -> truth.is() ? "TRUE" : "FALSE";
            case Value.Problem problem -> problem.kind().mark();
            case Value.Number number -> (this.equals(GENERAL) && number.looks() != null ? number.looks() : this).show(number.n(), marks);
        };
    }

    private String show(BigDecimal n, Marks marks) {
        return switch (kind) {
            case GENERAL -> marks.point(Numbers.general(n));
            case TEXT -> marks.point(Numbers.whole(n));
            case NUMBER -> fixed(n, marks);
            case PERCENT -> fixed(n.movePointRight(2), marks) + "%";
            case MONEY -> {
                String plain = fixed(n.abs(), marks);
                boolean below = n.signum() < 0 && plain.chars().anyMatch(c -> c >= '1' && c <= '9');
                yield (below ? "-" : "") + (after ? plain + " " + symbol : symbol + plain);
            }
            // A number that isn't a date, such as one that's below them all, is shown as it is.
            case DATE -> date == DateShape.LASTING || Dates.is(n) ? date.show(n) : marks.point(Numbers.general(n));
        };
    }

    private String fixed(BigDecimal n, Marks marks) {
        if ((long) n.precision() - n.scale() > Numbers.DIGITS + 6) {
            return marks.point(Numbers.general(n));   // hundreds of noughts help nobody
        }
        BigDecimal rounded = n.setScale(decimals, RoundingMode.HALF_UP);
        String all = rounded.abs().toPlainString();
        int point = all.indexOf('.');
        StringBuilder text = new StringBuilder(point < 0 ? all : all.substring(0, point));
        if (thousands) {
            for (int i = text.length() - 3; i > 0; i -= 3) {
                text.insert(i, marks.group());
            }
        }
        return (rounded.signum() < 0 ? "-" : "") + text + (point < 0 ? "" : marks.decimal() + all.substring(point + 1));
    }
}
