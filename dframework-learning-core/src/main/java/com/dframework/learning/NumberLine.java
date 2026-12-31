package com.dframework.learning;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * Where numbers go on a line across a picture.
 *
 * @param from  the number at the left end
 * @param to    the number at the right end
 * @param left  where the left end is
 * @param right where the right end is
 */
public record NumberLine(Fraction from, Fraction to, double left, double right) {

    public double x(Fraction number) {
        return left + (right - left) * number.minus(from).over(to.minus(from)).roughly();
    }

    /** The multiple of {@code step} that's nearest to a place on the line, kept between its ends. */
    public Fraction nearest(double x, Fraction step) {
        // Counted from the first multiple on the line, which is exact, because far along or zoomed in there are too many digits to count from 0.
        double along = Math.max(0, Math.min(1, (x - left) / (right - left)));
        Fraction first = first(step);
        double steps = to.minus(from).over(step).roughly() * along - first.minus(from).over(step).roughly();
        Fraction near = first.plus(Fraction.of(Math.round(steps)).times(step));
        while (near.compareTo(from) < 0) {
            near = near.plus(step);
        }
        while (near.compareTo(to) > 0) {
            near = near.minus(step);
        }
        return near;
    }

    /** Every multiple of {@code step} on the line. */
    public List<Fraction> ticks(Fraction step) {
        List<Fraction> ticks = new ArrayList<>();
        for (Fraction at = first(step); at.compareTo(to) <= 0; at = at.plus(step)) {
            ticks.add(at);
        }
        return ticks;
    }

    private Fraction first(Fraction step) {
        return new Fraction(from.over(step).negate().floor().negate(), BigInteger.ONE).times(step);
    }
}
