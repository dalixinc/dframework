package com.dframework.dvisualiser;

import java.math.BigDecimal;
import java.math.MathContext;

/**
 * The range of one axis as it's typed: from and to. With both empty, the graph chooses a range that shows the curves,
 * and it goes on choosing until both ends are right. Every version of DVisualiser has the same rule for x and for y.
 */
public final class Bounds {

    /** About how many presses of an arrow cross the graph. */
    private static final int PRESSES = 20;

    private final double furthest;
    private String from = "";
    private String to = "";
    private Range range;
    private String problem = "";

    /** @param furthest how far from zero an end can be */
    Bounds(double furthest) {
        this.furthest = furthest;
    }

    /** What's typed for the low end. */
    public String from() {
        return from;
    }

    /** What's typed for the high end. */
    public String to() {
        return to;
    }

    /** What's wrong with what's typed, or empty. */
    public String problem() {
        return problem;
    }

    /** The range that's typed, or {@code null} to choose one. */
    Range range() {
        return range;
    }

    /** Sets both ends as they're typed. */
    public void set(String fromTyped, String toTyped) {
        from = fromTyped;
        to = toTyped;
        range = null;
        problem = "";
        if (from.isBlank() && to.isBlank()) {
            return;
        }
        if (from.isBlank() || to.isBlank()) {
            problem = "Type both ends, or neither to have the range chosen.";
            return;
        }
        try {
            double low = Equation.number(from);
            double high = Equation.number(to);
            if (low >= high) {
                problem = "The first number has to be less than the second.";
            } else if (Math.abs(low) > furthest || Math.abs(high) > furthest) {
                problem = "That's too far from zero to draw.";
            } else if (high - low < 1e-9 * Math.max(1, Math.max(Math.abs(low), Math.abs(high)))) {
                problem = "Those are too close together to draw.";
            } else {
                range = new Range(low, high);
            }
        } catch (EquationException e) {
            problem = e.getMessage();
        }
    }

    /** How far one press of an arrow moves an end, when this is the range on the graph: a round number. */
    public static double step(Range shown) {
        return Ticks.step(shown.span(), PRESSES);
    }

    /**
     * Moves one end to the next multiple of {@link #step}, as an arrow beside its box does. An empty end starts from
     * the range on the graph, and so does the other one if it's empty too, so that the first press gives a whole range.
     *
     * @param low whether it's the low end that moves
     * @param up whether it moves up
     * @param shown the range on the graph now
     */
    public void press(boolean low, boolean up, Range shown) {
        double step = step(shown);
        double start = number(low ? from : to, low ? shown.from() : shown.to());
        double places = start / step;
        String moved = text((up ? Math.floor(places + 1e-9) + 1 : Math.ceil(places - 1e-9) - 1) * step);
        if (low) {
            set(moved, to.isBlank() ? text(Math.ceil(shown.to() / step - 1e-9) * step) : to);
        } else {
            set(from.isBlank() ? text(Math.floor(shown.from() / step + 1e-9) * step) : from, moved);
        }
    }

    private static double number(String typed, double otherwise) {
        try {
            return Equation.number(typed);
        } catch (EquationException e) {
            return otherwise;
        }
    }

    /** A number in full, without the stray digits of binary fractions. */
    private static String text(double number) {
        return new BigDecimal(number).round(new MathContext(12)).stripTrailingZeros().toPlainString();
    }
}
