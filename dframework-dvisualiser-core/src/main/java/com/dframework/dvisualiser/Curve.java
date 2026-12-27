package com.dframework.dvisualiser;

import java.util.Arrays;
import java.util.List;

/**
 * One equation's curve, ready to draw.
 *
 * @param text the equation, for the legend, or empty if it isn't in the legend
 * @param colour its number in the {@link Palette}
 * @param width how thick to draw it
 * @param pieces the lines to draw. There's more than one where the curve breaks, as 1/x does at zero, and none where it
 *     has no value anywhere in the range
 */
public record Curve(String text, int colour, double width, List<Piece> pieces) {

    /** Whether any of it is in this range of y. */
    boolean reaches(Range y) {
        return pieces.stream().anyMatch(piece -> Arrays.stream(piece.ys()).min().orElseThrow() <= y.to()
                && Arrays.stream(piece.ys()).max().orElseThrow() >= y.from());
    }

    /** A line through these points, from left to right, in the graph's own units. */
    public record Piece(double[] xs, double[] ys) {
    }
}
