package com.dframework.dvisualiser;

import java.util.List;

/**
 * One equation's curve, ready to draw.
 *
 * @param text the equation, for the legend
 * @param colour its number in the {@link Palette}
 * @param pieces the lines to draw. There's more than one where the curve breaks, as 1/x does at zero, and none where it
 *     has no value anywhere in the range
 */
public record Curve(String text, int colour, List<Piece> pieces) {

    /** A line through these points, from left to right, in the graph's own units. */
    public record Piece(double[] xs, double[] ys) {
    }
}
