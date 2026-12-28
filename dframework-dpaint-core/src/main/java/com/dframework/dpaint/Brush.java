package com.dframework.dpaint;

/**
 * What to draw with.
 *
 * @param colour    red, green and blue, as 0xRRGGBB
 * @param thickness of a line, in pixels, from 1 to {@link #THICKEST}
 * @param filled    whether a rectangle or an ellipse is filled in, rather than an outline
 * @param matching  whether {@link Tool#RECOLOUR} changes only colours like the one where it starts
 * @param strength  how solid the soft brush's and the spray's paint is, from {@link #FAINTEST} to 100
 * @param tolerance how different a colour can be and still be selected by {@link Tool#WAND}, from 0 to 100
 */
public record Brush(Tool tool, int colour, int thickness, boolean filled, boolean matching, int strength, int tolerance) {

    /** The thickest line. */
    public static final int THICKEST = 100;
    /** The most see-through paint, as a percentage. */
    public static final int FAINTEST = 5;
    /** What DPaint starts with. */
    public static final Brush FIRST = new Brush(Tool.PENCIL, 0x000000, 3, false, true, 100, 15);

    public Brush {
        colour &= 0xFFFFFF;
        thickness = Math.clamp(thickness, 1, THICKEST);
        strength = Math.clamp(strength, FAINTEST, 100);
        tolerance = Math.clamp(tolerance, 0, 100);
    }

    /** With solid paint, and the usual tolerance. */
    public Brush(Tool tool, int colour, int thickness, boolean filled, boolean matching) {
        this(tool, colour, thickness, filled, matching, 100, 15);
    }

    public Brush with(Tool chosen) {
        return new Brush(chosen, colour, thickness, filled, matching, strength, tolerance);
    }

    public Brush withColour(int chosen) {
        return new Brush(tool, chosen, thickness, filled, matching, strength, tolerance);
    }

    public Brush withThickness(int chosen) {
        return new Brush(tool, colour, chosen, filled, matching, strength, tolerance);
    }

    public Brush withFilled(boolean chosen) {
        return new Brush(tool, colour, thickness, chosen, matching, strength, tolerance);
    }

    public Brush withMatching(boolean chosen) {
        return new Brush(tool, colour, thickness, filled, chosen, strength, tolerance);
    }

    public Brush withStrength(int chosen) {
        return new Brush(tool, colour, thickness, filled, matching, chosen, tolerance);
    }

    public Brush withTolerance(int chosen) {
        return new Brush(tool, colour, thickness, filled, matching, strength, chosen);
    }
}
