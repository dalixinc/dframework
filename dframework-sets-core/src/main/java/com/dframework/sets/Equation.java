package com.dframework.sets;

import com.dframework.learning.Fraction;
import java.util.List;

/** {@code ax² + bx + c = 0}, with whole numbers, and its exact solutions. */
record Equation(int a, int b, int c) {

    /**
     * A solution that's a real number.
     *
     * @param name     in its simplest form, so two that are equal have the same name
     * @param roughly  only for drawing
     * @param rational whether it's a fraction
     */
    record Solution(String name, double roughly, boolean rational) {
    }

    boolean always() {
        return a == 0 && b == 0 && c == 0;
    }

    private long inside() {
        return (long) b * b - 4L * a * c;
    }

    /** From the smallest. There are none if no real number solves it, or if every number does. */
    List<Solution> solutions() {
        if (a == 0) {
            return b == 0 ? List.of() : List.of(rational(Fraction.of(-c, b)));
        }
        long inside = inside();
        if (inside < 0) {
            return List.of();
        }
        // Take every square out of the root: √12 is 2√3.
        long out = 1;
        for (long i = 2; i * i <= inside; i++) {
            while (inside % (i * i) == 0) {
                inside /= i * i;
                out *= i;
            }
        }
        if (inside == 0) {
            return List.of(rational(Fraction.of(-b, 2L * a)));
        }
        Solution less = solution(-out, inside);
        Solution more = solution(out, inside);
        return less.roughly < more.roughly ? List.of(less, more) : List.of(more, less);
    }

    private static Solution rational(Fraction value) {
        return new Solution(value.toString(), value.roughly(), true);
    }

    /** (−b + times √root) / 2a. */
    private Solution solution(long times, long root) {
        long under = 2L * a;
        if (root == 1) {
            return rational(Fraction.of(-b + times, under));
        }
        long by = gcd(gcd(Math.abs((long) b), Math.abs(times)), Math.abs(under)) * (under < 0 ? -1 : 1);
        return new Solution(name(-b / by, times / by, root, under / by), (-b + times * Math.sqrt(root)) / under, false);
    }

    private static long gcd(long x, long y) {
        return y == 0 ? x : gcd(y, x % y);
    }

    /** (whole + times √root) / under, such as (1 + √5)/2. */
    static String name(long whole, long times, long root, long under) {
        String part = (Math.abs(times) == 1 ? "" : String.valueOf(Math.abs(times))) + "√" + root;
        String text = whole == 0 ? (times < 0 ? "−" : "") + part : Fraction.of(whole) + (times < 0 ? " − " : " + ") + part;
        return under == 1 ? text : (whole == 0 ? text : "(" + text + ")") + "/" + under;
    }

    /** What the left side comes to. */
    Fraction at(Fraction x) {
        return Fraction.of(a).times(x).plus(Fraction.of(b)).times(x).plus(Fraction.of(c));
    }

    double at(double x) {
        return (a * x + b) * x + c;
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder();
        term(text, a, "x²");
        term(text, b, "x");
        term(text, c, "");
        return (text.isEmpty() ? "0" : text) + " = 0";
    }

    private static void term(StringBuilder text, int many, String of) {
        if (many != 0) {
            text.append(text.isEmpty() ? many < 0 ? "−" : "" : many < 0 ? " − " : " + ");
            text.append(Math.abs(many) == 1 && !of.isEmpty() ? "" : String.valueOf(Math.abs(many))).append(of);
        }
    }
}
