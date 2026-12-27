package com.dframework.dvisualiser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.DoubleUnaryOperator;

/**
 * An equation for y in terms of x, such as {@code y = a*x^2 + b*x + c}, read once and then worked out for any x.
 *
 * <p>It's written the usual ways: {@code x^2} or {@code x²}, and a missing multiply sign, so {@code 2x} is
 * {@code 2*x} and {@code ax} is {@code a*x}. It knows {@code + - * /}, brackets, {@code sin}, {@code cos}, {@code tan},
 * {@code sqrt}, {@code abs} and {@code pi}. Angles are in radians. Capital letters are the same as small ones.
 *
 * <p>A missing multiply sign binds as a written one, from left to right, so {@code 1/2x} is half of x.
 */
public final class Equation {

    private static final int LONGEST = 500;
    private static final String KNOWN = "sin, cos, tan, sqrt, abs and pi";
    private static final Map<String, DoubleUnaryOperator> FUNCTIONS = Map.of("sin", Math::sin, "cos", Math::cos,
            "tan", Math::tan, "sqrt", Math::sqrt, "abs", Math::abs);
    /** Read letter by letter these would be a product of letters, which nobody means. */
    private static final List<String> NOT_YET = List.of("sinh", "cosh", "tanh", "arcsin", "arccos", "arctan", "log", "ln",
            "exp");
    private static final String SUPERSCRIPTS = "\u2070\u00b9\u00b2\u00b3\u2074\u2075\u2076\u2077\u2078\u2079";

    /** A part of an equation that has a value. */
    @FunctionalInterface
    private interface Part {
        double at(double x, Map<String, Double> letters);
    }

    private enum Kind { NUMBER, X, LETTER, PI, FUNCTION, SIGN, END }

    private record Token(Kind kind, String text) {
        boolean is(String sign) {
            return kind == Kind.SIGN && text.equals(sign);
        }

        /** Whether a value can start here. */
        boolean starts() {
            return kind != Kind.SIGN && kind != Kind.END || is("(");
        }
    }

    private final String text;
    private final Part value;
    private final SortedSet<String> letters;

    private Equation(String text, Part value, SortedSet<String> letters) {
        this.text = text;
        this.value = value;
        this.letters = letters;
    }

    /**
     * Reads an equation. The {@code y =} may be left out.
     *
     * @throws EquationException if it can't be read, saying why
     */
    public static Equation read(String written) throws EquationException {
        String right = written.strip();
        if (right.length() > LONGEST) {
            throw new EquationException("This is too long to read. The longest is " + LONGEST + " characters.");
        }
        right = right.replaceFirst("^[yY]\\s*=", "").strip();
        if (right.indexOf('=') >= 0) {
            throw new EquationException("Write it as y = \u2026, with y on its own on the left.");
        }
        if (right.isEmpty()) {
            throw new EquationException("There's nothing after y = yet.");
        }
        Reader reader = new Reader(tokens(right));
        Part value = reader.all();
        return new Equation("y = " + right, value, java.util.Collections.unmodifiableSortedSet(reader.letters));
    }

    /**
     * Reads a number, or something that comes to one, such as {@code 1/2} or {@code 2pi}.
     *
     * @throws EquationException if it isn't one, saying why
     */
    public static double number(String written) throws EquationException {
        if (written.isBlank()) {
            throw new EquationException("Type a number.");
        }
        Equation read = written.indexOf('=') >= 0 ? null : read(written);
        if (read == null || !read.letters.isEmpty() || read.usesX()) {
            throw new EquationException("This has to be a number, such as 2, -0.5 or pi/2.");
        }
        double value = read.at(0, Map.of());
        if (!Double.isFinite(value)) {
            throw new EquationException("This has no value.");
        }
        return value;
    }

    private boolean usesX() {
        return value instanceof UsingX;
    }

    /** The equation as it was typed, starting {@code y =}. */
    public String text() {
        return text;
    }

    /** The letters in it other than x and y, whose values have to be given. */
    public SortedSet<String> letters() {
        return letters;
    }

    /** The value of y at this x, or NaN where it has none. A letter that isn't given counts as 1. */
    public double at(double x, Map<String, Double> given) {
        double y = value.at(x, given);
        return Double.isFinite(y) ? y : Double.NaN;
    }

    /** Marks the whole of an equation that has x in it. */
    private record UsingX(Part part) implements Part {
        @Override
        public double at(double x, Map<String, Double> letters) {
            return part.at(x, letters);
        }
    }

    private static List<Token> tokens(String written) throws EquationException {
        List<Token> tokens = new ArrayList<>();
        String s = written.toLowerCase(Locale.ROOT);
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c) || c == '\u00a0') {
                i++;
            } else if (c >= '0' && c <= '9' || c == '.') {
                int end = i;
                while (end < s.length() && (s.charAt(end) >= '0' && s.charAt(end) <= '9' || s.charAt(end) == '.')) {
                    end++;
                }
                String number = s.substring(i, end);
                if (!number.matches("\\d+\\.?\\d*|\\.\\d+")) {
                    throw new EquationException("\u201c" + number + "\u201d isn't a number.");
                }
                tokens.add(new Token(Kind.NUMBER, number));
                i = end;
            } else if (c >= 'a' && c <= 'z') {
                String word = word(s.substring(i));
                tokens.add(new Token(word.equals("pi") ? Kind.PI : FUNCTIONS.containsKey(word) ? Kind.FUNCTION
                        : word.equals("x") ? Kind.X : Kind.LETTER, word));
                i += word.length();
            } else if (SUPERSCRIPTS.indexOf(c) >= 0 || c == '\u207b') {
                tokens.add(new Token(Kind.SIGN, "^"));
                if (c == '\u207b') {
                    tokens.add(new Token(Kind.SIGN, "-"));
                    i++;
                }
                StringBuilder power = new StringBuilder();
                while (i < s.length() && SUPERSCRIPTS.indexOf(s.charAt(i)) >= 0) {
                    power.append(SUPERSCRIPTS.indexOf(s.charAt(i++)));
                }
                if (!power.isEmpty()) {
                    tokens.add(new Token(Kind.NUMBER, power.toString()));
                }
            } else {
                String sign = switch (c) {
                    case '+', '-', '*', '/', '^', '(', ')' -> String.valueOf(c);
                    case '[', '{' -> "(";
                    case ']', '}' -> ")";
                    case '\u2212', '\u2013' -> "-";
                    case '\u00d7', '\u00b7', '\u22c5' -> "*";
                    case '\u00f7' -> "/";
                    case '\u221a' -> "sqrt";
                    case '\u03c0' -> "pi";
                    case ',' -> throw new EquationException("Use a point in a number, such as 0.5, not a comma.");
                    default -> throw new EquationException("\u201c" + new String(Character.toChars(s.codePointAt(i)))
                            + "\u201d can't go in an equation.");
                };
                tokens.add(new Token(sign.equals("sqrt") ? Kind.FUNCTION : sign.equals("pi") ? Kind.PI : Kind.SIGN, sign));
                i++;
            }
        }
        tokens.add(new Token(Kind.END, ""));
        return tokens;
    }

    /** The name this starts with, or else its first letter. */
    private static String word(String rest) throws EquationException {
        for (String name : NOT_YET) {
            if (rest.startsWith(name)) {
                throw new EquationException("It doesn't know " + name + ". It knows " + KNOWN + ".");
            }
        }
        if (rest.startsWith("pi")) {
            return "pi";
        }
        return FUNCTIONS.keySet().stream().filter(rest::startsWith).findFirst().orElse(rest.substring(0, 1));
    }

    /** Reads the tokens, each kind of part in its own method, the ones that bind least first. */
    private static final class Reader {

        private final List<Token> tokens;
        private final SortedSet<String> letters = new TreeSet<>();
        private boolean x;
        private int next;

        Reader(List<Token> tokens) {
            this.tokens = tokens;
        }

        private Token peek() {
            return tokens.get(next);
        }

        private boolean take(String sign) {
            if (peek().is(sign)) {
                next++;
                return true;
            }
            return false;
        }

        Part all() throws EquationException {
            Part all = sum();
            if (peek().is(")")) {
                throw new EquationException("There's a closing bracket with no opening one.");
            }
            return x ? new UsingX(all) : all;
        }

        private Part sum() throws EquationException {
            Part left = product();
            while (true) {
                Part a = left;
                if (take("+")) {
                    Part b = product();
                    left = (at, l) -> a.at(at, l) + b.at(at, l);
                } else if (take("-")) {
                    Part b = product();
                    left = (at, l) -> a.at(at, l) - b.at(at, l);
                } else {
                    return left;
                }
            }
        }

        private Part product() throws EquationException {
            Part left = signed();
            while (true) {
                Part a = left;
                if (take("/")) {
                    Part b = signed();
                    left = (at, l) -> a.at(at, l) / b.at(at, l);
                } else if (take("*")) {
                    left = times(a, signed());
                } else if (peek().starts()) {
                    left = times(a, following());
                } else {
                    return left;
                }
            }
        }

        private static Part times(Part a, Part b) {
            return (at, l) -> a.at(at, l) * b.at(at, l);
        }

        /** What's multiplied by the part before it with no sign between them. A number can only follow a bracket. */
        private Part following() throws EquationException {
            Token before = tokens.get(next - 1);
            if (peek().kind() == Kind.NUMBER && !before.is(")")) {
                String a = before.text();
                String b = peek().text();
                throw new EquationException("Put a sign between " + a + " and " + b + ": " + a + "^" + b + " for a power, or "
                        + a + "*" + b + " to multiply.");
            }
            return power();
        }

        private Part signed() throws EquationException {
            if (take("-")) {
                Part of = signed();
                return (at, l) -> -of.at(at, l);
            }
            return take("+") ? signed() : power();
        }

        private Part power() throws EquationException {
            Part base = single();
            if (!take("^")) {
                return base;
            }
            Part to = exponent();
            return (at, l) -> Math.pow(base.at(at, l), to.at(at, l));
        }

        /** 2^3^2 is 2^(3^2), and 2^-x is allowed. */
        private Part exponent() throws EquationException {
            if (take("-")) {
                Part of = exponent();
                return (at, l) -> -of.at(at, l);
            }
            return take("+") ? exponent() : power();
        }

        private Part single() throws EquationException {
            Token token = peek();
            switch (token.kind()) {
                case NUMBER -> {
                    next++;
                    double number = Double.parseDouble(token.text());
                    return (at, l) -> number;
                }
                case PI -> {
                    next++;
                    return (at, l) -> Math.PI;
                }
                case X -> {
                    next++;
                    x = true;
                    return (at, l) -> at;
                }
                case LETTER -> {
                    if (token.text().equals("y")) {
                        throw new EquationException("Write it as y = \u2026, with y on its own on the left.");
                    }
                    next++;
                    String letter = token.text();
                    letters.add(letter);
                    return (at, l) -> l.getOrDefault(letter, 1.0);
                }
                case FUNCTION -> {
                    next++;
                    return function(token.text());
                }
                default -> {
                    if (take("(")) {
                        return bracketed();
                    }
                    throw missing();
                }
            }
        }

        private Part bracketed() throws EquationException {
            Part inside = sum();
            if (!take(")")) {
                throw new EquationException("There's an opening bracket with no closing one.");
            }
            return inside;
        }

        /** sin(x), sin x, sin 2x, which is sin(2x), and sin^2 x, which is (sin x)^2. */
        private Part function(String name) throws EquationException {
            DoubleUnaryOperator does = FUNCTIONS.get(name);
            double power = 1;
            if (take("^")) {
                if (peek().kind() != Kind.NUMBER) {
                    throw new EquationException("After " + name + "^ comes a number, such as " + name + "^2 x.");
                }
                power = Double.parseDouble(tokens.get(next++).text());
            }
            Part of;
            if (take("(")) {
                of = bracketed();
            } else if (peek().starts() || peek().is("-")) {
                boolean minus = take("-");
                Part run = power();
                while (peek().kind() == Kind.X || peek().kind() == Kind.LETTER || peek().kind() == Kind.PI) {
                    run = times(run, power());
                }
                Part bare = run;
                of = minus ? (at, l) -> -bare.at(at, l) : bare;
            } else {
                throw new EquationException("After " + name + " comes what it's of, such as " + name + "(x).");
            }
            double to = power;
            return to == 1 ? (at, l) -> does.applyAsDouble(of.at(at, l))
                    : (at, l) -> Math.pow(does.applyAsDouble(of.at(at, l)), to);
        }

        private EquationException missing() {
            String before = next == 0 ? "" : tokens.get(next - 1).text();
            if (peek().kind() == Kind.END) {
                return new EquationException("Something is missing after " + before + " at the end.");
            }
            return new EquationException("Something is missing " + (next == 0 ? "" : "between " + before + " and ")
                    + (next == 0 ? "before " : "") + peek().text() + ".");
        }
    }
}
