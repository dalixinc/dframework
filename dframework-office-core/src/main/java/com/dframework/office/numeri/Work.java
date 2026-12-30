package com.dframework.office.numeri;

import com.dframework.office.numeri.NumberFormat.Kind;
import com.dframework.office.numeri.Value.Problem;
import java.math.BigDecimal;
import java.text.Collator;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** What the signs in a formula do, and how one kind of value is taken for another. */
final class Work {

    /** The longest text a formula can come to. */
    static final int LONGEST_TEXT = 32_767;

    private static final ThreadLocal<Collator> ORDER = ThreadLocal.withInitial(() -> {
        Collator order = Collator.getInstance(Locale.ROOT);
        order.setStrength(Collator.SECONDARY);   // capitals make no difference, and accents do
        return order;
    });

    private Work() {
    }

    /** A value as a number. Nothing is 0, true is 1, and a text is one only if it's plainly a number or a date. */
    static Value.Number number(Value value) {
        return switch (value) {
            case Value.Number number -> number;
            case Value.Empty none -> Value.Number.of(0);
            case Value.Truth truth -> Value.Number.of(truth.is() ? 1 : 0);
            case Problem problem -> throw new Stop(problem);
            case Value.Text text -> {
                String plain = text.text().strip();
                BigDecimal n = Numbers.read(plain);
                if (n == null && plain.length() == 10 && plain.charAt(4) == '-') {
                    try {
                        yield new Value.Number(Dates.number(LocalDate.parse(plain)), NumberFormat.date(DateShape.YEAR_FIRST));
                    } catch (DateTimeParseException e) {
                        n = null;
                    }
                }
                if (n == null) {
                    throw new Stop(Problem.Kind.WRONG_KIND, plain.isEmpty() ? "This needs a number, and it was given a text with nothing in it."
                            : "This needs a number, and \u201c" + brief(plain) + "\u201d is text.");
                }
                yield new Value.Number(n);
            }
        };
    }

    private static String brief(String text) {
        return text.length() <= 30 ? text : text.substring(0, text.offsetByCodePoints(0, Math.min(28, text.codePointCount(0, text.length())))) + "\u2026";
    }

    /** A value as text. A number is written with a point, and a date with its year first. */
    static String text(Value value) {
        return switch (value) {
            case Problem problem -> throw new Stop(problem);
            case Value.Number number when number.looks() != null && number.looks().kind() != Kind.DATE -> Numbers.general(number.n());
            default -> NumberFormat.GENERAL.show(value, Marks.POINT);
        };
    }

    static boolean truth(Value value) {
        return switch (value) {
            case Value.Truth truth -> truth.is();
            case Value.Text text when text.text().equalsIgnoreCase("TRUE") -> true;
            case Value.Text text when text.text().equalsIgnoreCase("FALSE") -> false;
            case Value.Text text -> throw new Stop(Problem.Kind.WRONG_KIND,
                    "This needs true or false, and \u201c" + brief(text.text()) + "\u201d is text.");
            default -> number(value).n().signum() != 0;
        };
    }

    static Value text(String text) {
        if (text.length() > LONGEST_TEXT) {
            throw new Stop(Problem.Kind.WRONG_KIND, "This comes to a text that's too long. The most is " + LONGEST_TEXT + " characters.");
        }
        return new Value.Text(text);
    }

    /** The order of two values: numbers, then texts, then false and true. Nothing is like 0, or like a text with nothing in it. */
    static int compare(Value a, Value b) {
        Value left = a == Value.EMPTY ? nothingLike(b) : a;
        Value right = b == Value.EMPTY ? nothingLike(a) : b;
        return switch (left) {
            case Value.Number n when right instanceof Value.Number m -> Numbers.compare(n.n(), m.n());
            case Value.Text t when right instanceof Value.Text u -> compare(t.text(), u.text());
            case Value.Truth t when right instanceof Value.Truth u -> Boolean.compare(t.is(), u.is());
            default -> Integer.compare(rank(left), rank(right));
        };
    }

    static int compare(String a, String b) {
        return a.equalsIgnoreCase(b) ? 0 : ORDER.get().compare(a, b);
    }

    private static Value nothingLike(Value other) {
        return switch (other) {
            case Value.Text t -> new Value.Text("");
            case Value.Truth t -> Value.FALSE;
            default -> Value.Number.of(0);
        };
    }

    static int rank(Value value) {
        return switch (value) {
            case Value.Number n -> 0;
            case Value.Text t -> 1;
            case Value.Truth t -> 2;
            case Problem p -> 3;
            case Value.Empty none -> 4;
        };
    }

    static Value two(String sign, Value left, Value right) {
        if (left instanceof Problem) {
            return left;
        }
        if (right instanceof Problem) {
            return right;
        }
        return switch (sign) {
            case "+", "-", "*", "/", "^" -> sum(sign.charAt(0), number(left), number(right));
            case "&" -> text(text(left) + text(right));
            case "=" -> Value.Truth.of(same(left, right));
            case "<>" -> Value.Truth.of(!same(left, right));
            case "<" -> Value.Truth.of(compare(left, right) < 0);
            case ">" -> Value.Truth.of(compare(left, right) > 0);
            case "<=" -> Value.Truth.of(compare(left, right) <= 0);
            case ">=" -> Value.Truth.of(compare(left, right) >= 0);
            default -> throw new IllegalArgumentException(sign);
        };
    }

    /** Capitals make no difference. */
    static boolean same(Value left, Value right) {
        return left instanceof Value.Text t && right instanceof Value.Text u ? t.text().equalsIgnoreCase(u.text()) : compare(left, right) == 0;
    }

    private static Value sum(char sign, Value.Number a, Value.Number b) {
        BigDecimal n = switch (sign) {
            case '+' -> Numbers.add(a.n(), b.n());
            case '-' -> Numbers.add(a.n(), b.n().negate());
            case '*' -> Numbers.times(a.n(), b.n());
            case '/' -> Numbers.over(a.n(), b.n());
            default -> Numbers.power(a.n(), b.n());
        };
        return new Value.Number(n, looks(sign, a.looks(), b.looks()));
    }

    private static boolean is(NumberFormat looks, Kind kind) {
        return looks != null && looks.kind() == kind;
    }

    /** How an answer is best shown: a price times a number is a price, a date and a number is a date, and two dates are days. */
    private static NumberFormat looks(char sign, NumberFormat a, NumberFormat b) {
        if (sign == '^') {
            return null;
        }
        if (is(a, Kind.DATE) || is(b, Kind.DATE)) {
            boolean dates = is(a, Kind.DATE) && is(b, Kind.DATE);
            if (sign == '*' || sign == '/') {
                return null;
            }
            if (dates) {
                boolean times = !a.date().hasDate() && !b.date().hasDate();
                return times ? NumberFormat.date(DateShape.LASTING) : a.date().hasDate() && b.date().hasDate() ? null
                        : NumberFormat.date(sign == '+' || !b.date().hasDate() ? DateShape.DATE_AND_TIME : DateShape.LASTING);
            }
            return sign == '-' && is(b, Kind.DATE) ? null : is(a, Kind.DATE) ? a : b;
        }
        if (is(a, Kind.MONEY) || is(b, Kind.MONEY)) {
            boolean both = is(a, Kind.MONEY) && is(b, Kind.MONEY);
            return switch (sign) {
                case '/' -> is(b, Kind.MONEY) ? null : a;
                case '*' -> both ? null : is(a, Kind.MONEY) ? a : b;
                default -> both && !a.symbol().equals(b.symbol()) ? null : is(a, Kind.MONEY) ? a : b;
            };
        }
        return (sign == '+' || sign == '-') && is(a, Kind.PERCENT) && is(b, Kind.PERCENT) ? a : null;
    }
}
