package com.dframework.office.numeri;

import java.math.BigDecimal;

/**
 * What SUMIF and COUNTIF look for: a value, or a text such as ">5" or "<>paid". In a text, * is any letters and ? is any
 * one, and ~ before either means just that.
 */
final class Criterion {

    private final String sign;
    private final Value wanted;

    Criterion(Value from) {
        if (from instanceof Value.Text text) {
            String all = text.text();
            sign = all.startsWith("<=") || all.startsWith(">=") || all.startsWith("<>") ? all.substring(0, 2)
                    : all.startsWith("=") || all.startsWith("<") || all.startsWith(">") ? all.substring(0, 1) : "";
            String rest = all.substring(sign.length());
            BigDecimal n = Numbers.read(rest.strip());
            wanted = n != null ? new Value.Number(n) : rest.equalsIgnoreCase("TRUE") ? Value.TRUE : rest.equalsIgnoreCase("FALSE") ? Value.FALSE
                    : date(rest) != null ? date(rest) : new Value.Text(rest);
        } else {
            sign = "";
            wanted = from == Value.EMPTY ? Value.Number.of(0) : from;
        }
    }

    private static Value date(String text) {
        try {
            return text.length() == 10 && text.charAt(4) == '-' ? Work.number(new Value.Text(text)) : null;
        } catch (Stop e) {
            return null;
        }
    }

    boolean fits(Value value) {
        return switch (sign) {
            case "", "=" -> same(value);
            case "<>" -> !same(value);
            // More and less are only between values of one kind.
            case "<" -> Work.rank(value) == Work.rank(wanted) && Work.compare(value, wanted) < 0;
            case ">" -> Work.rank(value) == Work.rank(wanted) && Work.compare(value, wanted) > 0;
            case "<=" -> Work.rank(value) == Work.rank(wanted) && Work.compare(value, wanted) <= 0;
            default -> Work.rank(value) == Work.rank(wanted) && Work.compare(value, wanted) >= 0;
        };
    }

    private boolean same(Value value) {
        if (wanted instanceof Value.Text text) {
            if (text.text().isEmpty()) {
                return value == Value.EMPTY || sign.isEmpty() && value instanceof Value.Text other && other.text().isEmpty();
            }
            return value instanceof Value.Text other && like(text.text(), other.text());
        }
        if (wanted instanceof Value.Number number && value instanceof Value.Text text) {
            BigDecimal n = Numbers.read(text.text().strip());   // a number that's kept as text is found too
            return n != null && Numbers.compare(n, number.n()) == 0;
        }
        return Work.rank(value) == Work.rank(wanted) && Work.compare(value, wanted) == 0;
    }

    static boolean wild(String pattern) {
        return pattern.indexOf('*') >= 0 || pattern.indexOf('?') >= 0 || pattern.indexOf('~') >= 0;
    }

    /** Whether a whole text is like a pattern. It takes no longer for a difficult one: it only ever goes back to the last star. */
    static boolean like(String pattern, String text) {
        if (!wild(pattern)) {
            return pattern.equalsIgnoreCase(text);
        }
        int p = 0;
        int t = 0;
        int star = -1;
        int from = 0;
        while (t < text.length()) {
            char wanted = p < pattern.length() ? pattern.charAt(p) : 0;
            boolean just = wanted == '~' && p + 1 < pattern.length() && "*?~".indexOf(pattern.charAt(p + 1)) >= 0;
            if (!just && wanted == '*' && p < pattern.length()) {
                star = p++;
                from = t;
            } else if (p < pattern.length() && (just ? alike(pattern.charAt(p + 1), text.charAt(t)) : wanted == '?' || alike(wanted, text.charAt(t)))) {
                p += just ? 2 : 1;
                t++;
            } else if (star >= 0) {
                p = star + 1;
                t = ++from;
            } else {
                return false;
            }
        }
        while (p < pattern.length() && pattern.charAt(p) == '*') {
            p++;
        }
        return p == pattern.length();
    }

    private static boolean alike(char a, char b) {
        return a == b || Character.toLowerCase(Character.toUpperCase(a)) == Character.toLowerCase(Character.toUpperCase(b));
    }
}
