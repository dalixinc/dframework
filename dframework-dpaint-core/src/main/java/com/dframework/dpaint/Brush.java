package com.dframework.dpaint;

/**
 * What to draw with.
 *
 * @param colour    red, green and blue, as 0xRRGGBB
 * @param thickness of a line, in pixels, from 1 to {@link #THICKEST}
 * @param filled    whether a rectangle or an ellipse is filled in, rather than an outline
 */
public record Brush(Tool tool, int colour, int thickness, boolean filled) {

    /** The thickest line. */
    public static final int THICKEST = 100;
    /** What DPaint starts with. */
    public static final Brush FIRST = new Brush(Tool.PENCIL, 0x000000, 3, false);

    public Brush {
        colour &= 0xFFFFFF;
        thickness = Math.clamp(thickness, 1, THICKEST);
    }

    public Brush with(Tool chosen) {
        return new Brush(chosen, colour, thickness, filled);
    }

    public Brush withColour(int chosen) {
        return new Brush(tool, chosen, thickness, filled);
    }

    public Brush withThickness(int chosen) {
        return new Brush(tool, colour, chosen, filled);
    }

    public Brush withFilled(boolean chosen) {
        return new Brush(tool, colour, thickness, chosen);
    }
}
