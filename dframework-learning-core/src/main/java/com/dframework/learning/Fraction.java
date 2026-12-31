package com.dframework.learning;

import java.math.BigInteger;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** An exact number: one whole number over another, always in its lowest terms, with the bottom more than 0. */
public record Fraction(BigInteger top, BigInteger bottom) implements Comparable<Fraction> {

    public static final Fraction ZERO = of(0);

    private static final String WHOLE = "(\\d{1,200}|\\d{1,3}(?:,\\d{3}){1,60})";
    private static final Pattern RATIO = Pattern.compile("([+-]?)" + WHOLE + "(?: ?/ ?([+-]?)" + WHOLE + ")?");
    /** Such as 0.75, .75, 0.(18) for 18 repeating, or 0.1818… */
    private static final Pattern DECIMAL = Pattern.compile("([+-]?)(\\d{0,200})\\.(\\d{0,200})(?:\\((\\d{1,200})\\)|(\u2026|\\.\\.\\.))?");

    public Fraction {
        if (bottom.signum() == 0) {
            throw new ArithmeticException("The bottom of a fraction can't be 0");
        }
        BigInteger by = top.gcd(bottom);
        if (bottom.signum() < 0) {
            by = by.negate();
        }
        top = top.divide(by);
        bottom = bottom.divide(by);
    }

    public static Fraction of(long whole) {
        return of(whole, 1);
    }

    public static Fraction of(long top, long bottom) {
        return new Fraction(BigInteger.valueOf(top), BigInteger.valueOf(bottom));
    }

    /**
     * Reads what somebody typed: a whole number, a fraction, or a decimal. A decimal that goes on for ever, such as 0.1818…, must show its
     * repeating part at least twice, or have it in brackets, because otherwise nobody could say what comes next.
     */
    public static Optional<Fraction> read(String typed) {
        String text = typed.strip().replace('\u2212', '-');
        Matcher ratio = RATIO.matcher(text);
        if (ratio.matches()) {
            BigInteger top = whole(ratio.group(1), ratio.group(2));
            BigInteger bottom = ratio.group(4) == null ? BigInteger.ONE : whole(ratio.group(3), ratio.group(4));
            return bottom.signum() == 0 ? Optional.empty() : Optional.of(new Fraction(top, bottom));
        }
        Matcher decimal = DECIMAL.matcher(text);
        if (!decimal.matches() || decimal.group(2).isEmpty() && decimal.group(3).isEmpty() && decimal.group(4) == null) {
            return Optional.empty();
        }
        String digits = decimal.group(3);
        String block = decimal.group(4) == null ? "" : decimal.group(4);
        if (decimal.group(5) != null) {
            block = repeating(digits);
            if (block.isEmpty()) {
                return Optional.empty();
            }
        }
        Fraction value = new Fraction(new BigInteger("0" + decimal.group(2) + digits), BigInteger.TEN.pow(digits.length()));
        if (!block.isEmpty()) {
            // The block, over as many nines, moved along past the digits before it.
            BigInteger nines = BigInteger.TEN.pow(block.length()).subtract(BigInteger.ONE);
            value = value.plus(new Fraction(new BigInteger(block), nines.multiply(BigInteger.TEN.pow(digits.length()))));
        }
        return Optional.of(decimal.group(1).equals("-") ? value.negate() : value);
    }

    private static BigInteger whole(String sign, String digits) {
        BigInteger whole = new BigInteger(digits.replace(",", ""));
        return sign.equals("-") ? whole.negate() : whole;
    }

    /** The block that these digits end by repeating: the one that explains the most of them, and the shortest if two do. */
    private static String repeating(String digits) {
        String best = "";
        int most = 0;
        for (int size = 1; size * 2 <= digits.length(); size++) {
            String block = digits.substring(digits.length() - size);
            int times = 1;
            while (digits.length() >= size * (times + 1) && digits.startsWith(block, digits.length() - size * (times + 1))) {
                times++;
            }
            if (times > 1 && times * size > most) {
                most = times * size;
                best = block;
            }
        }
        return best;
    }

    public Fraction plus(Fraction other) {
        return new Fraction(top.multiply(other.bottom).add(other.top.multiply(bottom)), bottom.multiply(other.bottom));
    }

    public Fraction negate() {
        return new Fraction(top.negate(), bottom);
    }

    public Fraction minus(Fraction other) {
        return plus(other.negate());
    }

    public Fraction times(Fraction other) {
        return new Fraction(top.multiply(other.top), bottom.multiply(other.bottom));
    }

    public Fraction over(Fraction other) {
        return new Fraction(top.multiply(other.bottom), bottom.multiply(other.top));
    }

    public boolean isWhole() {
        return bottom.equals(BigInteger.ONE);
    }

    /** The biggest whole number that isn't more than this. */
    public BigInteger floor() {
        BigInteger[] parts = top.divideAndRemainder(bottom);
        return parts[1].signum() < 0 ? parts[0].subtract(BigInteger.ONE) : parts[0];
    }

    /** Only for drawing: never for deciding whether an answer is right. */
    public double roughly() {
        return new java.math.BigDecimal(top).divide(new java.math.BigDecimal(bottom), java.math.MathContext.DECIMAL64).doubleValue();
    }

    @Override
    public int compareTo(Fraction other) {
        return top.multiply(other.bottom).compareTo(other.top.multiply(bottom));
    }

    /** Such as 3/4, or −2, with a proper minus sign. */
    @Override
    public String toString() {
        return (isWhole() ? top.toString() : top + "/" + bottom).replace('-', '\u2212');
    }
}
