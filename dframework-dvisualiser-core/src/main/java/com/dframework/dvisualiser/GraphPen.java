package com.dframework.dvisualiser;

/**
 * What {@link Graph} draws with: each toolkit's own drawing surface, with the theme's text colour and font. So Swing and
 * JavaFX draw the same graph, and so can a browser's canvas.
 */
public interface GraphPen {

    /** The colours of the graph itself, from the theme. */
    enum Ink {
        /** The axes and the legend's words. */
        TEXT,
        /** The numbers on the axes. */
        MUTED,
        /** The lines behind the curves. */
        GRID
    }

    void ink(Ink ink);

    /** One of the equations' colours, as {@code 0xRRGGBB}. */
    void colour(int rgb);

    /** Whether the theme is dark, so the colours that show up on it are used. */
    boolean dark();

    void line(double x1, double y1, double x2, double y2, double width);

    void polyline(double[] xs, double[] ys, double width);

    /** Draws only inside this rectangle until {@link #unclip}. */
    void clip(double x, double y, double width, double height);

    void unclip();

    /** Text with its baseline at {@code y}. */
    void text(String text, double x, double y);

    double textWidth(String text);

    /** The height of a line of text, from one baseline to the next. */
    double lineHeight();

    /** How far text rises above its baseline. */
    double ascent();
}
